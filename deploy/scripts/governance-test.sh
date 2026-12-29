#!/usr/bin/env bash
# ============================================================
# 服务治理自动化检查脚本
#
# 检查项：
#   1. Nacos 注册中心：5 个服务均已注册且有健康实例
#   2. Sentinel Dashboard 可达
#   3. 网关鉴权：无 token 返回 401，有 token 正常
#   4. 网关路由：/api/user、/api/event、/api/order、/api/pay 四组前缀均可达
#
# 用法：bash deploy/scripts/governance-test.sh [GATEWAY_URL] [NACOS_URL] [SENTINEL_URL]
#   默认：http://localhost:9000  http://localhost:8848  http://localhost:8858
# 依赖：curl、python3
# ============================================================
set -uo pipefail

GATEWAY_URL="${1:-http://localhost:9000}"
NACOS_URL="${2:-http://localhost:8848}"
SENTINEL_URL="${3:-http://localhost:8858}"
GATEWAY_URL="${GATEWAY_URL%/}"
NACOS_URL="${NACOS_URL%/}"
SENTINEL_URL="${SENTINEL_URL%/}"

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

do_req() {  # do_req METHOD URL [TOKEN] [BODY]
  local method=$1 url=$2 token="${3:-}" body="${4:-}" out body_file=""
  local args=(-sS -X "$method" "$url" -H "Content-Type: application/json; charset=utf-8" -w $'\n%{http_code}' --max-time 15)
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$body" ]; then
    body_file="./.gov-body-$$.tmp"
    printf '%s' "$body" > "$body_file"
    args+=(--data-binary "@${body_file}")
  fi
  if ! out=$(curl "${args[@]}" 2>&1); then
    [ -n "$body_file" ] && rm -f "$body_file"
    RESP=""
    HTTP="000"
    return 0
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
  [ -n "${2:-}" ] && echo "         响应: ${2:0:300}"
}

echo "=============================================="
echo " 服务治理检查"
echo " GATEWAY=${GATEWAY_URL}  NACOS=${NACOS_URL}  SENTINEL=${SENTINEL_URL}"
echo "=============================================="

# ---------- 1. Nacos 服务注册 ----------
echo "[1] Nacos 注册中心"
do_req GET "${NACOS_URL}/nacos/v1/ns/service/list?pageNo=1&pageSize=50"
if [ "$HTTP" != "200" ]; then
  fail "Nacos API 不可达 (HTTP=${HTTP})，若开启了鉴权需关闭或手动加 token" "$RESP"
else
  DOMS=$(printf '%s' "$RESP" | "$PYTHON" -c 'import json,sys; print(" ".join(json.load(sys.stdin).get("doms",[])))' 2>/dev/null)
  echo "       已注册服务: ${DOMS:-无}"
  for svc in gateway service-user service-event service-order service-pay; do
    case " ${DOMS} " in
      *" ${svc} "*) pass "服务 ${svc} 已注册" ;;
      *) fail "服务 ${svc} 未注册" ;;
    esac
  done
  if [ -n "$DOMS" ]; then
    for svc in gateway service-user service-event service-order service-pay; do
      do_req GET "${NACOS_URL}/nacos/v1/ns/instance/list?serviceName=${svc}"
      HEALTHY=$(printf '%s' "$RESP" | "$PYTHON" -c '
import json, sys
d = json.load(sys.stdin)
print(sum(1 for h in d.get("hosts", []) if h.get("healthy")))
' 2>/dev/null)
      if [ "${HEALTHY:-0}" -ge 1 ] 2>/dev/null; then
        pass "服务 ${svc} 健康实例数=${HEALTHY}"
      else
        fail "服务 ${svc} 无健康实例（healthy=${HEALTHY:-0}）" "$RESP"
      fi
    done
  fi
fi

# ---------- 2. Sentinel Dashboard ----------
echo "[2] Sentinel Dashboard"
SENTINEL_CODE=$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "${SENTINEL_URL}/" 2>/dev/null || echo "000")
case "$SENTINEL_CODE" in
  200|301|302) pass "Sentinel Dashboard 可达 (HTTP=${SENTINEL_CODE})，浏览器打开 ${SENTINEL_URL}（sentinel/sentinel）" ;;
  *) fail "Sentinel Dashboard 不可达 (HTTP=${SENTINEL_CODE})" ;;
esac

# ---------- 3. 网关鉴权 ----------
echo "[3] 网关鉴权（/api/order/** 需要登录）"
do_req GET "${GATEWAY_URL}/api/order/list"
if [ "$HTTP" = "401" ]; then
  pass "无 token 访问 /api/order/list 返回 401"
else
  fail "无 token 访问 /api/order/list 期望 401，实际 HTTP=${HTTP}" "$RESP"
fi

PHONE="1$(date +%s)"
do_req POST "${GATEWAY_URL}/api/user/register" "" "{\"phone\":\"${PHONE}\",\"password\":\"Test@1234\"}"
do_req POST "${GATEWAY_URL}/api/user/login" "" "{\"phone\":\"${PHONE}\",\"password\":\"Test@1234\"}"
TOKEN=$(printf '%s' "$RESP" | json_get data.token)
if [ -n "$TOKEN" ]; then
  pass "注册+登录拿到 token（走 /api/user/** 路由）"
else
  fail "注册/登录失败，无法继续鉴权测试" "$RESP"
fi

# ---------- 4. 网关路由 ----------
echo "[4] 网关路由转发"
if [ -n "${TOKEN:-}" ]; then
  do_req GET "${GATEWAY_URL}/api/user/info" "$TOKEN"
  [ "$HTTP" = "200" ] && [ "$(printf '%s' "$RESP" | json_get code)" = "200" ] && pass "/api/user/** -> service-user" || fail "/api/user/** 路由异常 (HTTP=$HTTP)" "$RESP"

  do_req GET "${GATEWAY_URL}/api/event/off-shelf-ids" "$TOKEN"
  [ "$HTTP" = "200" ] && [ "$(printf '%s' "$RESP" | json_get code)" = "200" ] && pass "/api/event/** -> service-event" || fail "/api/event/** 路由异常 (HTTP=$HTTP)" "$RESP"

  do_req GET "${GATEWAY_URL}/api/order/list" "$TOKEN"
  [ "$HTTP" = "200" ] && [ "$(printf '%s' "$RESP" | json_get code)" = "200" ] && pass "/api/order/** -> service-order" || fail "/api/order/** 路由异常 (HTTP=$HTTP)" "$RESP"

  # 不存在的订单号：能走到 service-pay 并返回业务错误「支付记录不存在」即说明路由正常
  do_req GET "${GATEWAY_URL}/api/pay/record?orderNo=NOT_EXIST" "$TOKEN"
  PAY_MSG=$(printf '%s' "$RESP" | json_get message)
  if [ "$HTTP" = "200" ] && [ "$PAY_MSG" = "支付记录不存在" ]; then
    pass "/api/pay/** -> service-pay（返回业务错误：${PAY_MSG}）"
  else
    fail "/api/pay/** 路由异常 (HTTP=$HTTP, message=${PAY_MSG:-空})" "$RESP"
  fi
fi

# ---------- 手工演示提示 ----------
cat <<'EOF'

==============================================
 以下治理能力需手工演示（详见 deploy/README.md）：
 1. Sentinel 限流：控制台给 createOrder / listEvents 加 QPS 流控规则，
    再用 for 循环压接口，观察返回「系统繁忙，请稍后重试」
 2. Feign 降级：docker compose stop service-event
    再调用下单接口，观察返回「座位锁定服务暂时不可用，请稍后重试」
 3. 负载均衡：docker compose up -d --scale service-event=2
    在 Nacos 控制台看到 2 个实例
==============================================
EOF

echo "=============================================="
echo " 结果：PASS=${PASS}  FAIL=${FAIL}"
echo "=============================================="
[ "$FAIL" -eq 0 ]
