#!/usr/bin/env bash
# ============================================================
# QuantumTrade E2E Pipeline Test
# 测试端到端链路：行情采集 → 因子计算 → 信号生成 → 前端查询
#
# 前置条件：
#   1. Docker 基础设施已启动（Kafka/MySQL/ClickHouse）
#   2. factor-service (3082) 和 strategy-service (3084) 已启动
#   3. market-data-service (3081) 已启动
#
# 用法：
#   bash scripts/qt-e2e.sh                   # 使用默认 asOf（今天）
#   bash scripts/qt-e2e.sh 2026-05-25        # 指定交易日
# ============================================================
set -euo pipefail

GATEWAY="${QT_GATEWAY:-http://localhost:3080}"
ASOF="${1:-$(date +%Y-%m-%d)}"
TIMEOUT_SECONDS=120
POLL_INTERVAL=5

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

info()  { echo -e "${GREEN}[INFO]${NC}  $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC}  $*"; }
error() { echo -e "${RED}[FAIL]${NC}  $*"; }

# ---- 1. 检查基础设施 ----
info "=== Step 1: 检查基础设施 ==="

check_port() {
    local host_port="$1"
    local desc="$2"
    if nc -z -w2 ${host_port/:/ } 2>/dev/null; then
        info "$desc ($host_port) UP"
        return 0
    else
        warn "$desc ($host_port) DOWN — 请先启动 docker compose up -d"
        return 1
    fi
}

INFRA_OK=true
check_port localhost:9092 "Kafka"       || INFRA_OK=false
check_port localhost:3307 "MySQL"       || INFRA_OK=false
check_port localhost:8123 "ClickHouse"  || INFRA_OK=false
check_port localhost:3080 "Gateway"     || INFRA_OK=false
check_port localhost:3081 "MarketData"  || INFRA_OK=false
check_port localhost:3082 "Factor"      || INFRA_OK=false
check_port localhost:3084 "Strategy"    || INFRA_OK=false

if [ "$INFRA_OK" = false ]; then
    error "部分服务未就绪，请检查后重试"
    exit 1
fi

# ---- 2. 采集行情数据 ----
info ""
info "=== Step 2: 采集行情数据 (asOf=$ASOF) ==="

HTTP_CODE=$(curl -s -o /tmp/qt_e2e_ingest.json -w "%{http_code}" \
    -X POST "$GATEWAY/api/market/ingest?date=$ASOF" \
    -H "Content-Type: application/json" 2>/dev/null || echo "000")

if [ "$HTTP_CODE" = "200" ] || [ "$HTTP_CODE" = "201" ]; then
    info "行情采集请求成功 (HTTP $HTTP_CODE)"
    cat /tmp/qt_e2e_ingest.json | python3 -m json.tool 2>/dev/null || cat /tmp/qt_e2e_ingest.json
else
    warn "行情采集返回 HTTP $HTTP_CODE（可能已采集或市场休市）"
fi

# ---- 3. 触发因子计算 ----
info ""
info "=== Step 3: 触发因子计算 ==="

COMPUTE_BODY="{\"asOf\": \"$ASOF\"}"
HTTP_CODE=$(curl -s -o /tmp/qt_e2e_compute.json -w "%{http_code}" \
    -X POST "$GATEWAY/api/factor/factors/compute" \
    -H "Content-Type: application/json" \
    -d "$COMPUTE_BODY" 2>/dev/null || echo "000")

if [ "$HTTP_CODE" = "200" ]; then
    COMPUTED=$(python3 -c "import json; d=json.load(open('/tmp/qt_e2e_compute.json')); print(d.get('computed',0))" 2>/dev/null || echo "?")
    info "因子计算完成: $COMPUTED 个值已落库"
elif [ "$HTTP_CODE" = "000" ]; then
    warn "因子计算请求失败（factor-service 不可达）"
else
    warn "因子计算返回 HTTP $HTTP_CODE: $(head -1 /tmp/qt_e2e_compute.json)"
fi

# ---- 4. 触发信号生成 ----
info ""
info "=== Step 4: 触发信号生成 ==="

HTTP_CODE=$(curl -s -o /tmp/qt_e2e_generate.json -w "%{http_code}" \
    -X POST "$GATEWAY/api/signal/signals/generate?asOf=$ASOF" \
    -H "Content-Type: application/json" 2>/dev/null || echo "000")

if [ "$HTTP_CODE" = "200" ]; then
    info "信号生成请求成功 (HTTP $HTTP_CODE)"
else
    warn "信号生成返回 HTTP $HTTP_CODE"
fi

# ---- 5. 轮询查询信号 ----
info ""
info "=== Step 5: 轮询信号列表 (超时=${TIMEOUT_SECONDS}s) ==="

START_TS=$(date +%s)
FOUND=false

while true; do
    NOW_TS=$(date +%s)
    ELAPSED=$((NOW_TS - START_TS))

    HTTP_CODE=$(curl -s -o /tmp/qt_e2e_signals.json -w "%{http_code}" \
        "$GATEWAY/api/signal/signals?asOfDate=$ASOF&pageNo=1&pageSize=20" \
        -H "Content-Type: application/json" 2>/dev/null || echo "000")

    if [ "$HTTP_CODE" = "200" ]; then
        TOTAL=$(python3 -c "
import json
d=json.load(open('/tmp/qt_e2e_signals.json'))
meta = d.get('data',{}).get('meta',{})
print(meta.get('total',0))
" 2>/dev/null || echo "0")

        if [ "$TOTAL" -gt 0 ]; then
            info "发现 $TOTAL 条信号！(耗时 ${ELAPSED}s)"
            FOUND=true

            # 打印前 3 条信号摘要
            python3 -c "
import json
d=json.load(open('/tmp/qt_e2e_signals.json'))
items = d.get('data',{}).get('items',[])
for i, s in enumerate(items[:3]):
    print(f\"  [{i+1}] {s.get('symbol','?')} {s.get('market','?')} "
          f\"prob={s.get('probability',0):.4f} risk={s.get('riskLevel','?')} "
          f\"strategy={s.get('strategyId','?')}\")
" 2>/dev/null
            break
        else
            info "等待中... (${ELAPSED}s) 暂无信号"
        fi
    else
        info "等待中... (${ELAPSED}s) API 返回 HTTP $HTTP_CODE"
    fi

    if [ "$ELAPSED" -ge "$TIMEOUT_SECONDS" ]; then
        break
    fi
    sleep "$POLL_INTERVAL"
done

# ---- 6. 结果 ----
info ""
if [ "$FOUND" = true ]; then
    info "============================================"
    info "  E2E Pipeline 测试通过！"
    info "  行情采集 → 因子计算 → 信号生成 → 前端查询"
    info "============================================"
    exit 0
else
    error "============================================"
    error "  E2E Pipeline 超时 (${TIMEOUT_SECONDS}s)"
    error "  未检测到信号，请检查服务日志"
    error "============================================"
    exit 1
fi
