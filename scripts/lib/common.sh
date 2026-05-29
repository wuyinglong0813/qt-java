#!/usr/bin/env bash
# QuantumTrade 通用变量与工具函数
# 被 qt-up.sh / qt-down.sh / qt-status.sh 共享 source。

# ----------------- 路径配置 -----------------
QT_JAVA_DIR="${QT_JAVA_DIR:-/Users/wuyinglong/IdeaProjects/wutest/QuantumTrade}"
QT_PY_DIR="${QT_PY_DIR:-/Users/wuyinglong/PycharmProjects/QuantumTrade}"
QT_WEB_DIR="${QT_WEB_DIR:-/Users/wuyinglong/WebstormProjects/QuantumTrade}"

QT_RUNTIME_DIR="$QT_JAVA_DIR/.runtime"
QT_LOG_DIR="$QT_RUNTIME_DIR/logs"
QT_PID_DIR="$QT_RUNTIME_DIR/pids"

# ----------------- JDK 选择 -----------------
# 主仓 pom.xml 强制 java.version=21；这里固定指向 zulu-21，避免被 shell 默认 JAVA_HOME 干扰。
QT_JAVA_HOME="${QT_JAVA_HOME:-/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home}"

# ----------------- 资产清单 -----------------
# 格式：name|port|module_dir
QT_JAVA_SERVICES=(
  "qt-platform-gateway|3080|qt-platform-gateway"
  "qt-market-data-service|3081|qt-market-data-service"
  "qt-factor-service|3082|qt-factor-service"
  "qt-risk-service|3083|qt-risk-service"
  "qt-strategy-service|3084|qt-strategy-service"
)

# Python 服务清单：name|port|uv_package
# uv_package 即 pyproject.toml 里的 project.scripts 入口名 (uv run --package X X)
QT_PY_SERVICES=(
  "qt-ai-inference|4080|qt-ai-inference"
  "qt-data-adapter|4081|qt-data-adapter"
)

QT_WEB_NAME="qt-web"
QT_WEB_PORT="${QT_WEB_PORT:-5173}"

QT_COMPOSE_FILE="$QT_JAVA_DIR/deploy/docker-compose.dev.yml"
QT_COMPOSE_PROJECT="${QT_COMPOSE_PROJECT:-qt-dev}"

# 基础设施关键端口 (启动后等待)
QT_INFRA_PORTS=(
  "MySQL|3307"
  "Redis|6379"
  "Kafka|9092"
  "ClickHouse|8123"
  "Prometheus|9090"
  "Grafana|3001"
  "Loki|3100"
)

# ----------------- 颜色 -----------------
if [[ -t 1 ]]; then
  C_RED=$'\033[0;31m'
  C_GREEN=$'\033[0;32m'
  C_YELLOW=$'\033[0;33m'
  C_BLUE=$'\033[0;34m'
  C_BOLD=$'\033[1m'
  C_DIM=$'\033[2m'
  C_NC=$'\033[0m'
else
  C_RED=""; C_GREEN=""; C_YELLOW=""; C_BLUE=""; C_BOLD=""; C_DIM=""; C_NC=""
fi

# ----------------- 日志输出 -----------------
log_step() { printf "\n%s==>%s %s%s%s\n" "$C_BLUE" "$C_NC" "$C_BOLD" "$*" "$C_NC"; }
log_info() { printf "  %s[INFO]%s  %s\n" "$C_BLUE"   "$C_NC" "$*"; }
log_ok()   { printf "  %s[OK]%s    %s\n" "$C_GREEN"  "$C_NC" "$*"; }
log_warn() { printf "  %s[WARN]%s  %s\n" "$C_YELLOW" "$C_NC" "$*"; }
log_err()  { printf "  %s[FAIL]%s  %s\n" "$C_RED"    "$C_NC" "$*"; }

# ----------------- 工具函数 -----------------

# 检查端口是否被监听
is_port_open() {
  # macOS / Linux 都支持 nc -z; 超时 1s
  nc -z -w 1 127.0.0.1 "$1" >/dev/null 2>&1
}

# 等待端口在 max 秒内就绪
wait_for_port() {
  local port="$1" max="${2:-60}"
  local i=0
  while (( i < max )); do
    if is_port_open "$port"; then
      return 0
    fi
    sleep 1
    ((i++))
  done
  return 1
}

# 检查 pid 文件指向的进程是否还活着
is_pid_alive() {
  local pid_file="$1"
  [[ -f "$pid_file" ]] || return 1
  local pid
  pid=$(cat "$pid_file" 2>/dev/null)
  [[ -n "$pid" ]] || return 1
  kill -0 "$pid" 2>/dev/null
}

# 确保运行时目录存在
ensure_dirs() {
  mkdir -p "$QT_LOG_DIR" "$QT_PID_DIR"
}

# 检查 Docker daemon 是否就绪
ensure_docker() {
  if ! command -v docker >/dev/null 2>&1; then
    log_err "docker 命令未找到，请先安装 Docker Desktop"
    return 1
  fi
  if ! docker info >/dev/null 2>&1; then
    log_err "Docker daemon 未运行，请先启动 Docker Desktop"
    return 1
  fi
  return 0
}

# 锁定 JDK 21
ensure_jdk21() {
  if [[ ! -x "$QT_JAVA_HOME/bin/java" ]]; then
    log_err "JDK 21 未找到: $QT_JAVA_HOME"
    log_err "若装在别处，请 export QT_JAVA_HOME=/path/to/zulu-21/Contents/Home"
    return 1
  fi
  export JAVA_HOME="$QT_JAVA_HOME"
  export PATH="$JAVA_HOME/bin:$PATH"
  return 0
}

# 查找服务对应的 spring-boot 可执行 jar (排除 .original)
find_boot_jar() {
  local module="$1" name="$2"
  ls "$QT_JAVA_DIR/$module/target/$name"-*.jar 2>/dev/null \
    | grep -v '\.original$' \
    | head -1
}
