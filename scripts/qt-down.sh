#!/usr/bin/env bash
# QuantumTrade 一键关闭
# 用法: scripts/qt-down.sh [all|infra|java|python|web]

set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
source "$SCRIPT_DIR/lib/common.sh"

usage() {
  cat <<EOF
$(basename "$0") - QuantumTrade 一键关闭

用法:
  $(basename "$0") [scope]

scope:
  all       (默认) 全部: web + python + java + infra (按依赖反向关闭)
  infra     Docker 基础设施
  java      5 个 Java 服务
  python    Python ai-inference
  web       前端 Vite

可选环境变量:
  QT_DOWN_VOLUMES  =1 关闭基础设施时同时删除 volumes (慎用，会丢数据)
EOF
}

# 优雅停一个 pid 文件指向的进程，TERM → 15s 等待 → SIGKILL 兜底
stop_by_pid_file() {
  local name="$1"
  local pid_file="$QT_PID_DIR/$name.pid"

  if [[ ! -f "$pid_file" ]]; then
    log_info "$name 未运行 (无 pid 文件)"
    return 0
  fi

  local pid
  pid=$(cat "$pid_file" 2>/dev/null)
  if [[ -z "$pid" ]] || ! kill -0 "$pid" 2>/dev/null; then
    log_info "$name 已不在 (pid=$pid 无效)，清理 pid 文件"
    rm -f "$pid_file"
    return 0
  fi

  log_info "停止 $name (pid=$pid) ..."
  kill -TERM "$pid" 2>/dev/null || true

  local i=0
  while (( i < 15 )); do
    if ! kill -0 "$pid" 2>/dev/null; then
      rm -f "$pid_file"
      log_ok "$name 已优雅退出"
      return 0
    fi
    sleep 1
    ((i++))
  done

  log_warn "$name TERM 15s 未退出，发 SIGKILL"
  kill -KILL "$pid" 2>/dev/null || true
  sleep 1
  rm -f "$pid_file"
  log_ok "$name 已强制终止"
}

stop_java() {
  log_step "停止 Java 服务"
  for entry in "${QT_JAVA_SERVICES[@]}"; do
    local name="${entry%%|*}"
    stop_by_pid_file "$name"
  done
}

stop_python() {
  log_step "停止 Python 服务"
  for entry in "${QT_PY_SERVICES[@]}"; do
    local name="${entry%%|*}"
    stop_by_pid_file "$name"
  done
}

stop_web() {
  log_step "停止前端 $QT_WEB_NAME"
  stop_by_pid_file "$QT_WEB_NAME"
  # Vite 会派生 esbuild 子进程，pid 文件指向 npm，子进程通常会随之退出
  # 兜底：如果 5173 还在监听，提示用户手工排查
  if is_port_open "$QT_WEB_PORT"; then
    log_warn "端口 :$QT_WEB_PORT 仍被监听，可能有遗留子进程"
    log_warn "排查: lsof -iTCP:$QT_WEB_PORT -sTCP:LISTEN"
  fi
}

stop_infra() {
  log_step "停止 Docker 基础设施"
  if ! command -v docker >/dev/null 2>&1; then
    log_warn "docker 未安装，跳过"
    return 0
  fi
  if ! docker info >/dev/null 2>&1; then
    log_warn "Docker daemon 未运行，跳过"
    return 0
  fi
  if [[ ! -f "$QT_COMPOSE_FILE" ]]; then
    log_warn "compose 文件不存在: $QT_COMPOSE_FILE"
    return 0
  fi

  local extra=()
  if [[ "${QT_DOWN_VOLUMES:-0}" == "1" ]]; then
    log_warn "QT_DOWN_VOLUMES=1, 将同时删除数据 volumes"
    extra+=(--volumes)
  fi

  local env_file="$QT_JAVA_DIR/deploy/env/.env"
  local env_args=()
  [[ -f "$env_file" ]] && env_args=(--env-file "$env_file")
  docker compose "${env_args[@]}" -f "$QT_COMPOSE_FILE" -p "$QT_COMPOSE_PROJECT" down "${extra[@]}"
  log_ok "Docker compose 已关闭"
}

main() {
  local scope="${1:-all}"
  case "$scope" in
    -h|--help|help) usage; exit 0 ;;
    all)
      # 反向：先关本机进程再关 Docker，避免 Java 写 MySQL 时被 MySQL 先关
      stop_web
      stop_python
      stop_java
      stop_infra
      ;;
    infra)  stop_infra ;;
    java)   stop_java ;;
    python) stop_python ;;
    web)    stop_web ;;
    *) log_err "未知 scope: $scope"; usage; exit 2 ;;
  esac

  printf "\n"
  log_step "✅ 关闭完毕"
}

main "$@"
