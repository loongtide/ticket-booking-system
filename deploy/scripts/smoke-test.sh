#!/usr/bin/env bash
# ============================================================
# 全链路冒烟测试脚本（经网关调用真实接口）
#
# 流程：注册 -> 登录 -> 建活动/场次/票档 -> 上架 -> 查座 -> 下单
#       -> 幂等校验 -> 支付 -> 等 MQ 回调 -> 查座位已售 -> 退票 -> 等 MQ 释放座位+退款
#
# 用法：bash deploy/scripts/smoke-test.sh [BASE_URL]
#   BASE_URL 默认 http://localhost:9000（网关）
# 依赖：curl、python3
# ============================================================
set -uo pipefail

BASE_URL="${1:-http://localhost:9000}"
BASE_URL="${BASE_URL%/}"

PASS=0
FAIL=0
RESP=""
HTTP=""

command -v curl >/dev/null || { echo "缺少 curl"; exit 1; }
PYTHON="${PYTHON:-python3}"
command -v "$PYTHON" >/dev/null || { echo "缺少 python3（可用 PYTHON 环境变量指定解释器路径）"; exit 1; }

json_get() {
  "$PYTHON" -c '
import json, sys
data = json.load(sys.stdin)
for key in sys.argv[1].split("."):
    if data is None:
        break
    if isinstance(data, list):
        data = data[int(key)]
    else:
        data = data.get(key)
print("" if data is None else data)
' "$1" 2>/dev/null
}

do_req() {  # do_req METHOD PATH [TOKEN] [JSON_BODY]
  local method=$1 path=$2 token="${3:-}" body="${4:-}" out body_file=""
  local args=(-sS -X "$method" "${BASE_URL}${path}" -H "Content-Type: application/json; charset=utf-8" -w $'\n%{http_code}' --max-time 20)
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$body" ]; then
    # 请求体走临时文件传递：Windows/Git Bash 命令行参数里的中文会被转成 GBK，导致后端 JSON 解析失败
    body_file="./.smoke-body-$$.tmp"
    printf '%s' "$body" > "$body_file"
    args+=(--data-binary "@${body_file}")
  fi
  if ! out=$(curl "${args[@]}" 2>&1); then
    [ -n "$body_file" ] && rm -f "$body_file"
    RESP=""
    HTTP="000"
    return 1
  fi
  [ -n "$body_file" ] && rm -f "$body_file"
  HTTP="${out##*$'\n'}"
  RESP="${out%$'\n'*}"
  return 0
}

pass() { PASS=$((PASS + 1)); echo "  [PASS] $1"; }
fail() {
  FAIL=$((FAIL + 1))
  echo "  [FAIL] $1"
  [ -n "${2:-}" ] && echo "         响应: ${2:0:400}"
}

ok_resp() {  # ok_resp <描述>：要求 HTTP 200 且业务 code=200
  local desc=$1 code
  code=$(printf '%s' "$RESP" | json_get code)
  if [ "$HTTP" = "200" ] && [ "$code" = "200" ]; then
    pass "$desc"
  else
    fail "$desc (HTTP=$HTTP, code=${code:-无}, message=$(printf '%s' "$RESP" | json_get message))" "$RESP"
    return 1
  fi
}

iso() {  # iso <相对现在的秒数>：输出 ISO 本地时间，如 2027-01-01T10:00:00
  "$PYTHON" -c 'import datetime, sys; print((datetime.datetime.now() + datetime.timedelta(seconds=float(sys.argv[1]))).strftime("%Y-%m-%dT%H:%M:%S"))' "$1"
}

echo "=============================================="
echo " 购票系统冒烟测试   BASE_URL=${BASE_URL}"
echo "=============================================="

# ---------- 0. 网关与公开接口 ----------
echo "[0] 网关与公开接口"
do_req GET "/api/event/list?page=1&size=1"
if ! ok_resp "GET /api/event/list 公开接口可用"; then
  echo "  网关不可达或服务未就绪，终止测试"
  exit 1
fi

# ---------- 1. 注册 ----------
PHONE="1$(date +%s)"
echo "[1] 注册新用户 PHONE=${PHONE}"
do_req POST "/api/user/register" "" "{\"phone\":\"${PHONE}\",\"password\":\"Test@1234\",\"nickname\":\"冒烟测试\"}"
ok_resp "POST /api/user/register 注册成功" || exit 1

# ---------- 2. 登录 ----------
echo "[2] 登录获取 JWT"
do_req POST "/api/user/login" "" "{\"phone\":\"${PHONE}\",\"password\":\"Test@1234\"}"
ok_resp "POST /api/user/login 登录成功" || exit 1
TOKEN=$(printf '%s' "$RESP" | json_get data.token)
if [ -n "$TOKEN" ]; then
  pass "拿到 JWT token"
else
  fail "token 为空"
  exit 1
fi

# ---------- 3. 建活动 -> 场次 -> 票档 -> 上架 ----------
echo "[3] 创建活动 / 场次 / 票档并上架"
T_SALE_START=$(iso -3600)
T_SALE_END=$(iso 86400)
T_SHOW=$(iso 172800)
T_SHOW_END=$(iso 180000)

do_req POST "/api/event/create" "$TOKEN" \
  "{\"title\":\"冒烟测试活动-${PHONE}\",\"description\":\"自动化冒烟测试创建\",\"category\":1,\"venueName\":\"测试场馆\",\"city\":\"北京\",\"address\":\"测试地址\",\"saleStartTime\":\"${T_SALE_START}\",\"saleEndTime\":\"${T_SALE_END}\"}"
ok_resp "POST /api/event/create 创建活动" || exit 1
EVENT_ID=$(printf '%s' "$RESP" | json_get data)

do_req POST "/api/event/session" "$TOKEN" \
  "{\"eventId\":${EVENT_ID},\"sessionName\":\"冒烟测试场\",\"showTime\":\"${T_SHOW}\",\"showEndTime\":\"${T_SHOW_END}\"}"
ok_resp "POST /api/event/session 添加场次" || exit 1
SESSION_ID=$(printf '%s' "$RESP" | json_get data)

do_req POST "/api/event/ticket-level" "$TOKEN" \
  "{\"sessionId\":${SESSION_ID},\"area\":\"大厅一区\",\"levelName\":\"冒烟票档\",\"price\":88.00,\"seatCount\":4}"
ok_resp "POST /api/event/ticket-level 添加票档（自动生成座位）" || exit 1
LEVEL_ID=$(printf '%s' "$RESP" | json_get data)

do_req PUT "/api/event/${EVENT_ID}/on-shelf" "$TOKEN"
ok_resp "PUT /api/event/{id}/on-shelf 上架活动" || exit 1

# ---------- 4. 查座位 ----------
echo "[4] 查询自动生成的座位"
do_req GET "/api/event/seats/${LEVEL_ID}"
ok_resp "GET /api/event/seats/{ticketLevelId} 查询座位" || exit 1
SEAT_COUNT=$(printf '%s' "$RESP" | "$PYTHON" -c 'import json,sys; print(len(json.load(sys.stdin).get("data") or []))' 2>/dev/null)
if [ "$SEAT_COUNT" = "4" ]; then
  pass "自动生成 4 个座位"
else
  fail "座位数=${SEAT_COUNT:-未知}（期望 4）"
  exit 1
fi
SEAT1=$(printf '%s' "$RESP" | json_get data.0.id)
SEAT2=$(printf '%s' "$RESP" | json_get data.1.id)

# ---------- 5. 下单 ----------
echo "[5] 创建订单（锁座 + 幂等键 requestId）"
REQUEST_ID="smoke-${PHONE}"
ORDER_BODY=$(printf '{"eventId":%s,"sessionId":%s,"requestId":"%s","items":[{"ticketLevelId":%s,"seatId":%s,"viewerName":"测试观众","viewerIdNumber":"110101199001011234"}]}' \
  "$EVENT_ID" "$SESSION_ID" "$REQUEST_ID" "$LEVEL_ID" "$SEAT1")
do_req POST "/api/order/create" "$TOKEN" "$ORDER_BODY"
ok_resp "POST /api/order/create 创建订单" || exit 1
ORDER_ID=$(printf '%s' "$RESP" | json_get data)

# ---------- 6. 幂等校验 ----------
echo "[6] 幂等校验：相同 requestId 重复下单应被拒绝"
ORDER_BODY2=$(printf '{"eventId":%s,"sessionId":%s,"requestId":"%s","items":[{"ticketLevelId":%s,"seatId":%s,"viewerName":"测试观众","viewerIdNumber":"110101199001011234"}]}' \
  "$EVENT_ID" "$SESSION_ID" "$REQUEST_ID" "$LEVEL_ID" "$SEAT2")
do_req POST "/api/order/create" "$TOKEN" "$ORDER_BODY2"
CODE2=$(printf '%s' "$RESP" | json_get code)
MSG2=$(printf '%s' "$RESP" | json_get message)
if [ "$CODE2" != "200" ]; then
  pass "重复 requestId 被拒绝（${MSG2:-无 message}）"
else
  fail "重复 requestId 未被拒绝" "$RESP"
fi

# ---------- 7. 订单详情 ----------
echo "[7] 查询订单详情"
do_req GET "/api/order/${ORDER_ID}" "$TOKEN"
ok_resp "GET /api/order/{id} 订单详情" || exit 1
ORDER_NO=$(printf '%s' "$RESP" | json_get data.orderNo)
AMOUNT=$(printf '%s' "$RESP" | json_get data.totalAmount)
ORDER_STATUS=$(printf '%s' "$RESP" | json_get data.status)
if [ -n "$ORDER_NO" ] && [ "$ORDER_STATUS" = "0" ]; then
  pass "订单号=${ORDER_NO}，金额=${AMOUNT}，状态=0(待支付)"
else
  fail "订单详情异常（orderNo=${ORDER_NO:-空}, status=${ORDER_STATUS:-空}）" "$RESP"
fi

# ---------- 8. 支付 ----------
echo "[8] 创建支付记录并模拟支付"
do_req POST "/api/pay/create" "$TOKEN" "{\"orderNo\":\"${ORDER_NO}\",\"amount\":${AMOUNT},\"payChannel\":1}"
ok_resp "POST /api/pay/create 创建支付记录" || exit 1

do_req POST "/api/pay/simulate" "$TOKEN" "{\"orderNo\":\"${ORDER_NO}\"}"
ok_resp "POST /api/pay/simulate 模拟支付成功" || exit 1

# ---------- 9. 等 MQ 支付回调 ----------
echo "[9] 等待 MQ PAY_CALLBACK 异步回调（最多 30 秒）"
PAID=0
for _ in $(seq 1 15); do
  sleep 2
  do_req GET "/api/order/${ORDER_ID}" "$TOKEN"
  ORDER_STATUS=$(printf '%s' "$RESP" | json_get data.status)
  [ "$ORDER_STATUS" = "1" ] && { PAID=1; break; }
done
if [ "$PAID" = "1" ]; then
  pass "订单状态 0 -> 1（已支付，说明 PAY_CALLBACK 已被消费）"
else
  fail "30 秒内订单未变为已支付（当前 status=${ORDER_STATUS:-未知}）"
fi

do_req GET "/api/pay/record?orderNo=${ORDER_NO}" "$TOKEN"
ok_resp "GET /api/pay/record 支付记录已支付" || true
PAY_STATUS=$(printf '%s' "$RESP" | json_get data.status)
if [ "$PAY_STATUS" = "1" ]; then
  pass "支付记录状态=1(已支付)"
else
  fail "支付记录状态=${PAY_STATUS:-空}（期望 1）" "$RESP"
fi

do_req GET "/api/event/seat/${SEAT1}" "$TOKEN"
SEAT_STATUS=$(printf '%s' "$RESP" | json_get data.status)
if [ "$SEAT_STATUS" = "2" ]; then
  pass "支付后座位状态=2(已售)"
else
  fail "支付后座位状态=${SEAT_STATUS:-空}（期望 2）" "$RESP"
fi

# ---------- 10. 退票 + MQ 异步释放座位/退款 ----------
echo "[10] 申请退票并等待 MQ ORDER_REFUND_PROCESS 处理（最多 60 秒）"
do_req POST "/api/order/${ORDER_ID}/refund?reason=smoke-test" "$TOKEN"
ok_resp "POST /api/order/{id}/refund 申请退票" || exit 1
do_req GET "/api/order/${ORDER_ID}" "$TOKEN"
ORDER_STATUS=$(printf '%s' "$RESP" | json_get data.status)
if [ "$ORDER_STATUS" = "3" ]; then
  pass "订单状态=3(已退票)"
else
  fail "订单状态=${ORDER_STATUS:-空}（期望 3）" "$RESP"
fi

REFUND_DONE=0
for _ in $(seq 1 30); do
  sleep 2
  do_req GET "/api/pay/record?orderNo=${ORDER_NO}" "$TOKEN"
  PAY_STATUS=$(printf '%s' "$RESP" | json_get data.status)
  do_req GET "/api/event/seat/${SEAT1}" "$TOKEN"
  SEAT_STATUS=$(printf '%s' "$RESP" | json_get data.status)
  if [ "$PAY_STATUS" = "2" ] && [ "$SEAT_STATUS" = "0" ]; then
    REFUND_DONE=1
    break
  fi
done
if [ "$REFUND_DONE" = "1" ]; then
  pass "退票完成：支付记录状态=2(已退款) 且 座位状态=0(可选)"
else
  fail "60 秒内退票未完成（支付状态=${PAY_STATUS:-?}, 座位状态=${SEAT_STATUS:-?}）"
fi

# ---------- 汇总 ----------
echo "=============================================="
echo " 结果：PASS=${PASS}  FAIL=${FAIL}"
echo "=============================================="
[ "$FAIL" -eq 0 ]
