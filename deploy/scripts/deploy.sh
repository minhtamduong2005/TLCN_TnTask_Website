#!/usr/bin/env bash
# Deploy trên VM (phiên C3). Dùng: ./deploy.sh <IMAGE_TAG>
# Chạy trong ~/tntask (nơi có .env và docker-compose.prod.yml). Không `down`, chỉ pull + up -d.
set -euo pipefail

TAG="${1:?Cần truyền IMAGE_TAG}"
[[ "$TAG" =~ ^[A-Za-z0-9._-]+$ ]] || { echo "IMAGE_TAG không hợp lệ" >&2; exit 2; }

cd "$(dirname "$0")/../.."
COMPOSE="docker compose -f docker-compose.prod.yml --env-file .env"

# Tag đang chạy -> .last_good_tag (chỉ ghi khi khác tag mới, để chạy lại không mất bản tốt)
CURRENT="$(grep -E '^IMAGE_TAG=' .env | tail -1 | cut -d= -f2- || true)"
if [[ -n "$CURRENT" && "$CURRENT" != "$TAG" ]]; then
  echo "$CURRENT" > .last_good_tag
  echo "Lưu tag hiện tại để rollback: $CURRENT"
fi

# Hook backup trước deploy (giai đoạn Backup sẽ tạo deploy/scripts/backup.sh)
if [[ -x deploy/scripts/backup.sh ]]; then
  deploy/scripts/backup.sh || { echo "Backup lỗi, dừng deploy" >&2; exit 3; }
else
  echo "CẢNH BÁO: chưa có deploy/scripts/backup.sh, bỏ qua backup trước deploy"
fi

# Đặt IMAGE_TAG trong .env
if grep -qE '^IMAGE_TAG=' .env; then
  sed -i "s|^IMAGE_TAG=.*|IMAGE_TAG=$TAG|" .env
else
  echo "IMAGE_TAG=$TAG" >> .env
fi

$COMPOSE pull backend nginx
$COMPOSE up -d --remove-orphans

# Chờ backend healthy (tối đa 180s)
for i in $(seq 1 36); do
  cid="$($COMPOSE ps -q backend)"
  status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$cid" 2>/dev/null || echo none)"
  [[ "$status" == "healthy" ]] && { echo "Backend healthy sau ~$((i*5))s (tag $TAG)"; exit 0; }
  sleep 5
done
echo "Backend không healthy sau 180s" >&2
$COMPOSE logs --tail=50 backend >&2 || true
exit 1
