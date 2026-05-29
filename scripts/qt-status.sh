#!/usr/bin/env bash
# QuantumTrade 状态总览
# 用法: scripts/qt-status.sh

set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib/common.sh
source "$SCRIPT_DIR/lib/common.sh"

# 打印单行：name / 状态 / 端口 / pid / 日志相对路径
print_row() {
  local name="$1" status="$2" color="$3" port="$4" pid="$5"
  local log_path="$QT_LOG_DIR/$name.log"
  local log_disp="-"
  if [[ -f "$log_path" ]]; then
    log_disp="$(du -h "$log_path" 2>/dev/null | awk '{print $1}') ${log_path/$HOME/~}"
  fi
  printf "  %-28s %s%-13s%s :%-5s pid=%-7s %s\n" \
    "$name" "$color" "$status" "$C_NC" "$port" "$pid" "$log_disp"
}

check_local_service() {
  local name="$1" port="$2"
  local pid_file="$QT_PID_DIR/$name.pid"
  local pid="-"
  local status="DOWN"
  local color="$C_RED"

  if is_pid_alive "$pid_file"; then
    pid=$(cat "$pid_file")
    if is_port_open "$port"; then
      status="UP"
      color="$C_GREEN"
    else
      status="STARTING"
      color="$C_YELLOW"
    fi
  elif is_port_open "$port"; then
    pid="?"
    status="UP(外部)"
    color="$C_YELLOW"
  fi

  print_row "$name" "$status" "$color" "$port" "$pid"
}

# ----------------------------------------------------------------------
# 1. Docker 基础设施
# ----------------------------------------------------------------------
print_docker_section() {
  log_step "Docker 基础设施 (project=$QT_COMPOSE_PROJECT)"
  if ! command -v docker >/dev/null 2>&1; then
    log_warn "docker 未安装"
    return
  fi
  if ! docker info >/dev/null 2>&1; then
    log_warn "Docker daemon 未运行"
    return
  fi

  local env_file="$QT_JAVA_DIR/deploy/env/.env"
  local env_args=()
  [[ -f "$env_file" ]] && env_args=(--env-file "$env_file")
  local out
  out=$(docker compose "${env_args[@]}" -f "$QT_COMPOSE_FILE" -p "$QT_COMPOSE_PROJECT" ps --format "table {{.Name}}\t{{.Service}}\t{{.State}}\t{{.Status}}\t{{.Ports}}" 2>/dev/null)
  if [[ -z "$out" ]] || ! grep -q '\S' <<<"$out"; then
    log_warn "compose project 未启动 (运行 scripts/qt-up.sh infra 启动)"
    return
  fi
  echo "$out" | sed 's/^/  /'

  # 关键基础设施端口快速 ping
  printf "\n  %s端口探测:%s\n" "$C_DIM" "$C_NC"
  for entry in "${QT_INFRA_PORTS[@]}"; do
    local name="${entry%|*}" port="${entry#*|}"
    if is_port_open "$port"; then
      printf "    %s✓%s %s :%s\n" "$C_GREEN" "$C_NC" "$name" "$port"
    else
      printf "    %s✗%s %s :%s\n" "$C_RED" "$C_NC" "$name" "$port"
    fi
  done
}

# ----------------------------------------------------------------------
# 2. 本机服务 (Java / Python / 前端)
# ----------------------------------------------------------------------
print_local_section() {
  log_step "Java 服务 (本机进程, JDK=$QT_JAVA_HOME)"
  for entry in "${QT_JAVA_SERVICES[@]}"; do
    IFS='|' read -r name port _ <<< "$entry"
    check_local_service "$name" "$port"
  done

  log_step "Python 服务"
  for entry in "${QT_PY_SERVICES[@]}"; do
    IFS='|' read -r name port _ <<< "$entry"
    check_local_service "$name" "$port"
  done

  log_step "前端"
  check_local_service "$QT_WEB_NAME" "$QT_WEB_PORT"
}

# ----------------------------------------------------------------------
# 3. 资源用量 (可选, lsof 较慢, 仅展示 Java 进程聚合)
# ----------------------------------------------------------------------
print_summary_section() {
  log_step "资源摘要"

  local java_count=0 java_rss=0
  for entry in "${QT_JAVA_SERVICES[@]}"; do
    local name="${entry%%|*}"
    local pid_file="$QT_PID_DIR/$name.pid"
    if is_pid_alive "$pid_file"; then
      local pid; pid=$(cat "$pid_file")
      local rss; rss=$(ps -o rss= -p "$pid" 2>/dev/null | tr -d ' ')
      [[ -n "$rss" ]] && java_rss=$(( java_rss + rss ))
      java_count=$(( java_count + 1 ))
    fi
  done
  printf "  Java 进程: %d 个，RSS 合计 %d MB\n" "$java_count" "$(( java_rss / 1024 ))"

  printf "  运行时目录: %s\n" "${QT_RUNTIME_DIR/$HOME/~}"
  printf "  日志总大小: %s\n" "$(du -sh "$QT_LOG_DIR" 2>/dev/null | awk '{print $1}' || echo '0')"

  # 常用查看命令
  printf "\n  %s常用命令:%s\n" "$C_DIM" "$C_NC"
  printf "    %s日志%s        tail -f %s/<name>.log\n" "$C_BOLD" "$C_NC" "${QT_LOG_DIR/$HOME/~}"
  printf "    %s端点%s        http://localhost:3080 (gateway) · http://localhost:5173 (web)\n" "$C_BOLD" "$C_NC"
  printf "    %s观测%s        http://localhost:3001 (grafana, admin/admin) · http://localhost:9090 (prom)\n" "$C_BOLD" "$C_NC"
}

main() {
  print_docker_section
  print_local_section
  print_summary_section
  printf "\n"
}

main "$@"
