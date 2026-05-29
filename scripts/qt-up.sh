#!/usr/bin/env bash
# QuantumTrade 一键启动
# 用法: scripts/qt-up.sh [all|infra|java|python|web]

set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
source "$SCRIPT_DIR/lib/common.sh"

usage() {
  cat <<EOF
$(basename "$0") - QuantumTrade 一键启动

用法:
  $(basename "$0") [scope]

scope:
  all       (默认) 全部: infra + java + python + web
  infra     Docker 基础设施 (Kafka/Redis/MySQL/Prometheus/Grafana/Loki/Promtail)
  java      5 个 Java 服务 (依赖 infra; 自动 mvn package 若 jar 缺失)
  python    Python ai-inference (4080)
  web       前端 Vite dev server (5173)

可选环境变量:
  QT_JAVA_HOME    指定 JDK 21 路径 (默认 /Library/Java/.../zulu-21.jdk/.../Home)
  QT_BUILD_FIRST  =1 启动 Java 前强制重新 mvn package (默认按需)
  QT_SKIP_INFRA_WAIT  =1 跳过等待基础设施端口就绪 (CI 场景)

示例:
  scripts/qt-up.sh              # 全部启动
  scripts/qt-up.sh infra        # 只起 Docker
  scripts/qt-up.sh java         # 只起 Java 5 个
  QT_BUILD_FIRST=1 scripts/qt-up.sh java   # 强制重编再启
EOF
}

# ----------------------------------------------------------------------
# infra: Docker 基础设施
# ----------------------------------------------------------------------
start_infra() {
  log_step "启动 Docker 基础设施 (compose project=$QT_COMPOSE_PROJECT)"
  ensure_docker || return 1
  ensure_dirs

  if [[ ! -f "$QT_COMPOSE_FILE" ]]; then
    log_err "compose 文件不存在: $QT_COMPOSE_FILE"
    return 1
  fi

  local env_file="$QT_JAVA_DIR/deploy/env/.env"
  if [[ ! -f "$env_file" ]]; then
    log_info "env/.env 不存在，自动从 .env.example 拷贝"
    cp "$QT_JAVA_DIR/deploy/env/.env.example" "$env_file"
  fi

  # 用 --wait 让 compose 自己等 healthcheck 通过；
  # 端口探测对 docker 不可靠：docker proxy 即使容器在 restart 也会 LISTEN，
  # 会误判 MySQL 等 crash 的服务为 ready。
  if [[ "${QT_SKIP_INFRA_WAIT:-0}" == "1" ]]; then
    if ! docker compose --env-file "$env_file" -f "$QT_COMPOSE_FILE" -p "$QT_COMPOSE_PROJECT" up -d; then
      log_err "docker compose up 失败"
      return 1
    fi
    log_info "QT_SKIP_INFRA_WAIT=1, 跳过 healthcheck 等待"
    return 0
  fi

  log_info "等待容器 healthcheck 通过 (最长 180s, MySQL 首次初始化约 60-90s)..."
  if ! docker compose --env-file "$env_file" -f "$QT_COMPOSE_FILE" -p "$QT_COMPOSE_PROJECT" \
        up -d --wait --wait-timeout 180; then
    log_err "docker compose up --wait 失败 / 超时"
    log_err "查看具体容器状态: docker compose -p $QT_COMPOSE_PROJECT ps"
    log_err "查看 crash 日志:   docker logs qt-dev-mysql-1   (替换为目标容器名)"
    return 1
  fi

  # 二次确认基础设施端口在宿主机可达
  log_info "二次确认端口可达..."
  local all_ok=0
  for entry in "${QT_INFRA_PORTS[@]}"; do
    local name="${entry%|*}" port="${entry#*|}"
    if is_port_open "$port"; then
      log_ok "$name (:$port) reachable"
    else
      log_warn "$name (:$port) 容器健康但宿主机端口不可达 (检查端口映射)"
      all_ok=1
    fi
  done
  return 0
}

# ----------------------------------------------------------------------
# java: 5 个 Java 服务 (jar 模式)
# ----------------------------------------------------------------------
need_java_build() {
  if [[ "${QT_BUILD_FIRST:-0}" == "1" ]]; then
    return 0
  fi
  for entry in "${QT_JAVA_SERVICES[@]}"; do
    local name="${entry%%|*}" module="${entry##*|}"
    if [[ -z "$(find_boot_jar "$module" "$name")" ]]; then
      return 0
    fi
  done
  return 1
}

build_java() {
  log_info "执行 mvn -T 1C package -DskipTests (首次/缺 jar 触发)"
  cd "$QT_JAVA_DIR" || return 1
  if mvn -q -T 1C -DskipTests package; then
    log_ok "Maven build 完成"
    return 0
  fi
  log_err "Maven build 失败，请直接执行: cd $QT_JAVA_DIR && mvn package -DskipTests 查看完整输出"
  return 1
}

start_one_java() {
  local name="$1" port="$2" module="$3"
  local pid_file="$QT_PID_DIR/$name.pid"
  local log_file="$QT_LOG_DIR/$name.log"

  if is_pid_alive "$pid_file"; then
    log_info "$name 已运行 (pid=$(cat "$pid_file"))，跳过"
    return 0
  fi
  if is_port_open "$port"; then
    log_warn "$name 端口 :$port 被其他进程占用，跳过 (用 lsof -iTCP:$port 排查)"
    return 0
  fi

  local jar
  jar=$(find_boot_jar "$module" "$name")
  if [[ -z "$jar" ]]; then
    log_err "$name: 未找到可执行 jar (期望 $module/target/$name-*.jar)"
    return 1
  fi

  log_info "启动 $name → $(basename "$jar")"
  # JVM 参数：开发期省内存
  nohup "$JAVA_HOME/bin/java" \
    -Xms256m -Xmx512m \
    -Dfile.encoding=UTF-8 \
    -Duser.timezone=Asia/Shanghai \
    -jar "$jar" \
    > "$log_file" 2>&1 &
  echo "$!" > "$pid_file"
}

start_java() {
  log_step "启动 5 个 Java 服务"
  ensure_jdk21 || return 1
  ensure_dirs
  cd "$QT_JAVA_DIR" || return 1

  if need_java_build; then
    build_java || return 1
  else
    log_info "全部 jar 已存在，跳过编译 (QT_BUILD_FIRST=1 可强制重编)"
  fi

  for entry in "${QT_JAVA_SERVICES[@]}"; do
    IFS='|' read -r name port module <<< "$entry"
    start_one_java "$name" "$port" "$module"
  done

  log_info "等待 Java 端口就绪 (最长 120s/服务)..."
  local any_fail=0
  for entry in "${QT_JAVA_SERVICES[@]}"; do
    IFS='|' read -r name port _ <<< "$entry"
    if wait_for_port "$port" 120; then
      log_ok "$name (:$port) ready"
    else
      log_err "$name (:$port) 120s 内未就绪，看 $QT_LOG_DIR/$name.log"
      any_fail=1
    fi
  done
  return $any_fail
}

# ----------------------------------------------------------------------
# python: 所有 Python 服务 (uv workspace)
# ----------------------------------------------------------------------
start_one_python() {
  local name="$1" port="$2" uv_pkg="$3"
  local pid_file="$QT_PID_DIR/$name.pid"
  local log_file="$QT_LOG_DIR/$name.log"

  if is_pid_alive "$pid_file"; then
    log_info "$name 已运行 (pid=$(cat "$pid_file"))，跳过"
    return 0
  fi
  if is_port_open "$port"; then
    log_warn "$name 端口 :$port 被占用，跳过 (用 lsof -iTCP:$port 排查)"
    return 0
  fi

  log_info "启动 $name → uv run --package $uv_pkg $uv_pkg"
  nohup uv run --package "$uv_pkg" "$uv_pkg" > "$log_file" 2>&1 &
  echo "$!" > "$pid_file"
}

start_python() {
  log_step "启动 Python 服务 (uv workspace)"
  ensure_dirs

  if ! command -v uv >/dev/null 2>&1; then
    log_err "uv 不在 PATH，请先 brew install uv 或 curl 安装"
    return 1
  fi
  if [[ ! -d "$QT_PY_DIR" ]]; then
    log_err "Python 仓不存在: $QT_PY_DIR"
    return 1
  fi

  cd "$QT_PY_DIR" || return 1
  if [[ -f "$QT_PY_DIR/.env" ]]; then
    set -a
    # shellcheck disable=SC1091
    source "$QT_PY_DIR/.env"
    set +a
    log_info "已加载 Python 仓 .env"
  fi
  log_info "uv sync --all-packages (首次拉依赖会较慢)"
  if ! uv sync --all-packages >>"$QT_LOG_DIR/uv-sync.log" 2>&1; then
    log_warn "uv sync 报错，看 $QT_LOG_DIR/uv-sync.log；继续尝试启动"
  fi

  for entry in "${QT_PY_SERVICES[@]}"; do
    IFS='|' read -r name port uv_pkg <<< "$entry"
    start_one_python "$name" "$port" "$uv_pkg"
  done

  log_info "等待 Python 端口就绪 (最长 45s/服务)..."
  local any_fail=0
  for entry in "${QT_PY_SERVICES[@]}"; do
    IFS='|' read -r name port _ <<< "$entry"
    if wait_for_port "$port" 45; then
      log_ok "$name (:$port) ready"
    else
      log_err "$name (:$port) 45s 内未就绪，看 $QT_LOG_DIR/$name.log"
      any_fail=1
    fi
  done
  return $any_fail
}

# ----------------------------------------------------------------------
# web: Vite dev server
# ----------------------------------------------------------------------
start_web() {
  log_step "启动前端 Vite dev (:$QT_WEB_PORT)"
  ensure_dirs

  if [[ ! -d "$QT_WEB_DIR" ]]; then
    log_err "前端仓不存在: $QT_WEB_DIR"
    return 1
  fi

  local pid_file="$QT_PID_DIR/$QT_WEB_NAME.pid"
  local log_file="$QT_LOG_DIR/$QT_WEB_NAME.log"

  if is_pid_alive "$pid_file"; then
    log_info "$QT_WEB_NAME 已运行 (pid=$(cat "$pid_file"))，跳过"
    return 0
  fi
  if is_port_open "$QT_WEB_PORT"; then
    log_warn "端口 :$QT_WEB_PORT 被占用，跳过 (用 lsof -iTCP:$QT_WEB_PORT 排查)"
    return 0
  fi

  cd "$QT_WEB_DIR" || return 1
  if [[ ! -d node_modules ]]; then
    log_info "node_modules 不存在，执行 npm ci (首次会较慢)"
    if ! npm ci >>"$log_file" 2>&1; then
      log_warn "npm ci 失败，回退到 npm install"
      npm install >>"$log_file" 2>&1 || true
    fi
  fi

  log_info "启动 npm run dev"
  nohup npm run dev > "$log_file" 2>&1 &
  echo "$!" > "$pid_file"

  if wait_for_port "$QT_WEB_PORT" 30; then
    log_ok "$QT_WEB_NAME (:$QT_WEB_PORT) ready"
  else
    log_err "$QT_WEB_NAME 30s 内未就绪，看 $log_file"
    return 1
  fi
}

# ----------------------------------------------------------------------
# main
# ----------------------------------------------------------------------
main() {
  local scope="${1:-all}"
  local rc=0
  case "$scope" in
    -h|--help|help) usage; exit 0 ;;
    all)
      start_infra  || rc=1
      start_java   || rc=1
      start_python || rc=1
      start_web    || rc=1
      ;;
    infra)  start_infra  || rc=1 ;;
    java)   start_java   || rc=1 ;;
    python) start_python || rc=1 ;;
    web)    start_web    || rc=1 ;;
    *) log_err "未知 scope: $scope"; usage; exit 2 ;;
  esac

  printf "\n"
  if [[ $rc -eq 0 ]]; then
    log_step "✅ 启动完成，运行 ${C_BOLD}scripts/qt-status.sh${C_NC} 查看状态"
  else
    log_step "⚠️  有服务未起来，运行 ${C_BOLD}scripts/qt-status.sh${C_NC} 看详情"
  fi
  exit $rc
}

main "$@"
