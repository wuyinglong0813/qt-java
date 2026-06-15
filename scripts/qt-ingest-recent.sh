#!/bin/bash
# 拉取最近 N 个交易日的行情数据（默认 2），不清算历史，不触发 backfill。
#
# 前置条件:
#   1. data-adapter 已启动（Tushare）: cd data-adapter && TUSHARE_TOKEN=xxx python3 main.py
#   2. market-data-service 已启动: mvn -pl qt-market-data-service,qt-infra-common spring-boot:run
#   3. ClickHouse 已启动
#
# 用法:
#   ./scripts/qt-ingest-recent.sh            # 拉最近 2 个交易日
#   ./scripts/qt-ingest-recent.sh 5          # 拉最近 5 个交易日
#   ./scripts/qt-ingest-recent.sh 2026-06-11 2026-06-12  # 指定日期范围

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

MARKET_URL="${MARKET_URL:-http://localhost:3081}"
ADAPTER_URL="${ADAPTER_URL:-http://localhost:4081}"
DAYS="${1:-2}"

# ---- 预检 ----
echo "=== 预检 ==="

# data-adapter
if curl -sSf "${ADAPTER_URL}/health" > /dev/null 2>&1; then
    echo "  data-adapter (4081): OK"
else
    echo "  data-adapter (4081): 未运行！请先启动:"
    echo "    cd ${PROJECT_DIR}/data-adapter"
    echo "    pip3 install -r requirements.txt"
    echo "    TUSHARE_TOKEN=你的token python3 main.py"
    exit 1
fi

# market-data-service
if curl -sSf "${MARKET_URL}/actuator/health" > /dev/null 2>&1; then
    echo "  market-data-service (3081): OK"
else
    echo "  market-data-service (3081): 未运行"
    exit 1
fi

# ---- 计算交易日 ----
find_trading_days() {
    local n="$1"
    python3 -c "
import datetime
n = $n
today = datetime.date.today()
days = []
d = today
while len(days) < n:
    if d.weekday() < 5:
        days.append(d.isoformat())
    d -= datetime.timedelta(days=1)
for d in reversed(days):
    print(d)
"
}

if [[ "$DAYS" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]]; then
    FROM="$1"
    TO="${2:-$1}"
    mapfile -t DATES < <(python3 -c "
import datetime
start = datetime.date.fromisoformat('$FROM')
end   = datetime.date.fromisoformat('$TO')
d = start
while d <= end:
    if d.weekday() < 5:
        print(d.isoformat())
    d += datetime.timedelta(days=1)
")
else
    mapfile -t DATES < <(find_trading_days "$DAYS")
fi

echo ""
echo "=== 目标交易日: ${DATES[*]} ==="

# ---- 先刷新 data-adapter 名称缓存 ----
echo ""
echo "=== 刷新 data-adapter 名称缓存 ==="
curl -sS -X POST "${ADAPTER_URL}/admin/refresh-name-cache" || echo "(刷新失败，继续使用已有缓存)"

# ---- 接入 ----
ingest_day() {
    local trade_date="$1"
    echo ""
    echo "=== [ingest] ${trade_date} ==="
    local resp http_code body
    resp=$(curl -sS -w "\n%{http_code}" -X POST "${MARKET_URL}/market/ingest?date=${trade_date}")
    http_code=$(echo "$resp" | tail -1)
    body=$(echo "$resp" | sed '$d')

    if [[ "$http_code" == "200" ]]; then
        echo "  OK"
        echo "$body" | python3 -c "
import json, sys
d = json.load(sys.stdin)
data = d.get('data', d)
print(f\"  fetched={data.get('fetched')}, matched={data.get('matched')}, inserted={data.get('inserted')}, elapsedMs={data.get('elapsedMs')}\")
" 2>/dev/null || echo "$body"
    else
        echo "  FAIL (HTTP $http_code)"
        echo "  $body"
        return 1
    fi
}

FAIL_COUNT=0
for d in "${DATES[@]}"; do
    if ! ingest_day "$d"; then
        ((FAIL_COUNT++))
    fi
done

# ---- 验证 ----
echo ""
echo "=== 验证名称（抽查） ==="
for d in "${DATES[@]}"; do
    echo "--- ${d} ---"
    curl -sS "${MARKET_URL}/market/bars?date=${d}" | python3 -c "
import json, sys
data = json.load(sys.stdin)
if data.get('code') != 0:
    print(f'  查询失败: {data.get(\"message\", data)}')
    sys.exit(0)
items = data.get('data', [])
total = len(items)
bad = [it for it in items if it.get('name') == it.get('symbol')]
good = total - len(bad)
print(f'  总计 {total} 条, 有名称 {good} 条, name==symbol {len(bad)} 条')
if bad:
    print('  异常样例:')
    for b in bad[:3]:
        print(f\"    {b['symbol']} name={b['name']}\")
if good:
    print('  正常样例:')
    for b in items[:3]:
        if b.get('name') != b.get('symbol'):
            print(f\"    {b['symbol']} name={b['name']}\")
" 2>&1
done

echo ""
echo "=== 完成: 成功 $(( ${#DATES[@]} - FAIL_COUNT ))/${#DATES[@]}, 失败 ${FAIL_COUNT} ==="
