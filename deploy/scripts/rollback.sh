#!/usr/bin/env bash
# Rollback trên VM: đưa IMAGE_TAG về tag trong .last_good_tag rồi up -d.
# Chỉ đổi image, KHÔNG hoàn tác Flyway (xem quy tắc migration trong CLAUDE.md).
set -euo pipefail

cd "$(dirname "$0")/../.."
[[ -s .last_good_tag ]] || { echo "Không có .last_good_tag, không rollback được" >&2; exit 1; }
TAG="$(cat .last_good_tag)"
[[ "$TAG" =~ ^[A-Za-z0-9._-]+$ ]] || { echo ".last_good_tag không hợp lệ" >&2; exit 2; }

echo "Rollback về tag $TAG"
sed -i "s|^IMAGE_TAG=.*|IMAGE_TAG=$TAG|" .env
COMPOSE="docker compose -f docker-compose.prod.yml --env-file .env"
$COMPOSE pull backend nginx
$COMPOSE up -d --remove-orphans

for i in $(seq 1 36); do
  cid="$($COMPOSE ps -q backend)"
  status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$cid" 2>/dev/null || echo none)"
  [[ "$status" == "healthy" ]] && { echo "Rollback xong, backend healthy (tag $TAG)"; exit 0; }
  sleep 5
done
echo "Sau rollback backend vẫn không healthy" >&2
exit 1
