#!/usr/bin/env bash
# Kiểm rate limit Nginx (phiên L1). Dùng: bash scripts/ratelimit-smoke.sh <base-url>
#   ví dụ local:  bash scripts/ratelimit-smoke.sh http://localhost
#   production:   bash scripts/ratelimit-smoke.sh https://tntask.duckdns.org
# XFF_TEST=1: gửi X-Forwarded-For giả để kiểm "mỗi IP đếm riêng"; chỉ có nghĩa khi gọi thẳng
# vào Nginx trong mạng nội bộ (qua Caddy thì header bị Caddy đặt lại).
# Thoát 0 nếu đạt, 1 nếu không. Sẽ gửi ~30 lần đăng nhập SAI: không chạy khi đang demo.
set -euo pipefail

BASE="${1:?Cần base URL, ví dụ http://localhost}"
BASE="${BASE%/}"
BODY='{"email":"ratelimit-smoke@example.invalid","password":"khong-dung-mat-khau"}'

# Gửi N lần đăng nhập sai từ "IP" tuỳ chọn, in mã trạng thái từng lần
login_codes() {
  local n="$1" ip="${2:-}" i
  local hdr=()
  [[ -n "$ip" ]] && hdr=(-H "X-Forwarded-For: $ip")
  for ((i = 0; i < n; i++)); do
    curl -s -o /dev/null -w '%{http_code}\n' -X POST "$BASE/api/v1/auth/login" \
      -H 'Content-Type: application/json' "${hdr[@]}" -d "$BODY"
  done
}

fail=0
ip_a=""; ip_b=""
if [[ "${XFF_TEST:-0}" == "1" ]]; then ip_a="203.0.113.10"; ip_b="203.0.113.20"; fi

codes="$(login_codes 30 "$ip_a")"
n429="$(grep -c '^429$' <<<"$codes" || true)"
echo "30 lần login sai: $n429 lần bị 429 (mong đợi >= 15)"
[[ "$n429" -ge 15 ]] || { echo "FAIL: không thấy 429 đủ nhiều ở /auth/login"; fail=1; }

# Phản hồi 429 phải là JSON có message và header Retry-After
resp="$(curl -s -i -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  ${ip_a:+-H "X-Forwarded-For: $ip_a"} -d "$BODY" | tr -d '\r')"
if grep -q '^HTTP/.* 429' <<<"$resp"; then
  grep -qi '^retry-after:' <<<"$resp" || { echo "FAIL: 429 thiếu Retry-After"; fail=1; }
  grep -q '"success":false' <<<"$resp" || { echo "FAIL: thân 429 không phải JSON BaseResponse"; fail=1; }
else
  echo "FAIL: lần gửi kiểm thân không nhận 429"; fail=1
fi

# API thường (không thuộc nhóm auth) không bị ảnh hưởng: GET /workspaces không token => 401, không phải 429
# (không dùng /auth/me: lỗi #102 làm nó trả 500 khi không có token)
me="$(curl -s -o /dev/null -w '%{http_code}' ${ip_a:+-H "X-Forwarded-For: $ip_a"} "$BASE/api/v1/workspaces")"
echo "GET /workspaces sau khi bị chặn login: $me (mong đợi 401)"
[[ "$me" == "401" ]] || { echo "FAIL: API thường bị ảnh hưởng bởi giới hạn auth"; fail=1; }

if [[ -n "$ip_b" ]]; then
  other="$(login_codes 1 "$ip_b")"
  echo "IP khác ($ip_b) đăng nhập sai 1 lần: $other (mong đợi 401, không phải 429)"
  [[ "$other" == "401" ]] || { echo "FAIL: IP khác bị đếm chung"; fail=1; }
fi

[[ "$fail" -eq 0 ]] && echo "ratelimit-smoke: DAT" || echo "ratelimit-smoke: KHONG DAT"
exit "$fail"
