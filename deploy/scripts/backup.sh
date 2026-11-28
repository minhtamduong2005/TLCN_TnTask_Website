#!/usr/bin/env bash
# Backup trên VM (phiên B1): pg_dump (định dạng custom) + tar uploads/ vào ./backups.
# Dùng:
#   deploy/scripts/backup.sh                    # tag mặc định "daily" (cron hằng đêm)
#   deploy/scripts/backup.sh --tag pre-deploy   # trước deploy / thay đổi lớn
# Biến môi trường (tuỳ chọn): BACKUP_DIR, ENV_FILE, COMPOSE_PROJECT (mặc định tntask),
#   KEEP_DAILY=7, KEEP_WEEKLY=4, KEEP_OTHER=5, MIN_FREE_MB=500.
# Offsite (phiên B2): đặt BACKUP_S3_BUCKET + BACKUP_AGE_RECIPIENT (biến môi trường hoặc trong .env)
#   để mã hoá bằng age rồi đẩy lên S3. Tuỳ chọn: BACKUP_S3_PREFIX (mặc định tntask),
#   BACKUP_S3_ENDPOINT (chỉ để test với MinIO), BACKUP_HEALTHCHECK_URL (ping khi xong/lỗi).
# Thoát khác 0 khi lỗi; chỉ xoá bản cũ sau khi bản mới đã tạo và kiểm tra xong.
set -euo pipefail

TAG="daily"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --tag) TAG="${2:?Thiếu giá trị cho --tag}"; shift 2 ;;
    *) echo "Tham số không hợp lệ: $1" >&2; exit 2 ;;
  esac
done
[[ "$TAG" =~ ^[A-Za-z0-9_-]+$ ]] || { echo "Tag không hợp lệ: $TAG" >&2; exit 2; }

cd "$(dirname "$0")/../.."
BACKUP_DIR="${BACKUP_DIR:-backups}"
ENV_FILE="${ENV_FILE:-.env}"
PROJECT="${COMPOSE_PROJECT:-tntask}"
KEEP_DAILY="${KEEP_DAILY:-7}"
KEEP_WEEKLY="${KEEP_WEEKLY:-4}"
KEEP_OTHER="${KEEP_OTHER:-5}"
MIN_FREE_MB="${MIN_FREE_MB:-500}"
COMPOSE="docker compose -p $PROJECT -f docker-compose.prod.yml --env-file $ENV_FILE"

log() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*"; }
die() { log "LỖI: $*" >&2; exit 1; }

# Đọc BACKUP_* từ biến môi trường, nếu không có thì từ ENV_FILE (không `source` để tránh chạy mã lạ)
envval() {
  local k="$1" v="${!1:-}"
  if [[ -z "$v" && -f "$ENV_FILE" ]]; then
    v="$(grep -E "^$k=" "$ENV_FILE" | tail -1 | cut -d= -f2- | sed -E "s/^[\"']|[\"']$//g" || true)"
  fi
  printf '%s' "$v"
}
S3_BUCKET="$(envval BACKUP_S3_BUCKET)"
S3_PREFIX="$(envval BACKUP_S3_PREFIX)"; S3_PREFIX="${S3_PREFIX:-tntask}"
S3_ENDPOINT="$(envval BACKUP_S3_ENDPOINT)"
AGE_RECIPIENT="$(envval BACKUP_AGE_RECIPIENT)"
HC_URL="$(envval BACKUP_HEALTHCHECK_URL)"

TMP_DB=""; TMP_UP=""
# Dọn tệp tạm; báo healthchecks khi thành công hoặc lỗi (cả khi chết giữa chừng)
on_exit() {
  local rc=$?
  rm -f ${TMP_DB:+"$TMP_DB"} ${TMP_UP:+"$TMP_UP"} 2>/dev/null || true
  if [[ -n "$HC_URL" ]] && command -v curl >/dev/null 2>&1; then
    if [[ $rc -eq 0 ]]; then curl -fsS -m 10 --retry 3 -o /dev/null "$HC_URL" || true
    else curl -fsS -m 10 --retry 3 -o /dev/null "$HC_URL/fail" || true; fi
  fi
}
trap on_exit EXIT

mkdir -p "$BACKUP_DIR"

# Chỉ cho một tiến trình backup chạy tại một thời điểm
exec 9>"$BACKUP_DIR/.lock"
if command -v flock >/dev/null 2>&1; then
  flock -n 9 || die "Đang có một backup khác chạy"
fi

# Đĩa còn đủ chỗ không (df -Pm: cột 4 = MB còn trống)
free_mb="$(df -Pm "$BACKUP_DIR" | awk 'NR==2 {print $4}')"
[[ "$free_mb" -ge "$MIN_FREE_MB" ]] || die "Đĩa chỉ còn ${free_mb}MB (< ${MIN_FREE_MB}MB)"

PG_CID="$($COMPOSE ps -q postgres)"
[[ -n "$PG_CID" ]] || die "Container postgres chưa chạy"

TS="$(date -u +%Y%m%dT%H%M%SZ)"
DB_FILE="$BACKUP_DIR/db-$TAG-$TS.dump"
UP_FILE="$BACKUP_DIR/uploads-$TAG-$TS.tar.gz"
TMP_DB="$DB_FILE.part"
TMP_UP="$UP_FILE.part"

# 1) Database. pg_dump dùng snapshot nên không cần dừng app. Biến lấy từ môi trường container.
log "Dump database ($TAG)..."
$COMPOSE exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$TMP_DB" \
  || die "pg_dump thất bại"
[[ -s "$TMP_DB" ]] || die "File dump rỗng"

# Kiểm tra dump đọc được và có các bảng chính
LIST="$($COMPOSE exec -T postgres pg_restore --list < "$TMP_DB")" || die "pg_restore --list không đọc được dump"
for t in task sprint project ai_trace_link; do
  grep -qE "TABLE DATA public $t " <<<"$LIST" || die "Dump thiếu dữ liệu bảng $t"
done

# 2) uploads/: đọc volume ở chế độ chỉ đọc bằng image postgres đã có sẵn (có busybox tar)
UP_VOLUME="${PROJECT}_uploads"
log "Nén uploads ($UP_VOLUME)..."
if docker volume inspect "$UP_VOLUME" >/dev/null 2>&1; then
  IMG="$(docker inspect -f '{{.Config.Image}}' "$PG_CID")"
  MSYS_NO_PATHCONV=1 docker run --rm -v "$UP_VOLUME:/data:ro" --entrypoint tar "$IMG" -czf - -C /data . > "$TMP_UP" \
    || die "Nén uploads thất bại"
  [[ -s "$TMP_UP" ]] || die "File uploads rỗng"
  tar -tzf "$TMP_UP" >/dev/null || die "File uploads không đọc được"
else
  log "Không có volume $UP_VOLUME, bỏ qua uploads"
  rm -f "$TMP_UP"
fi

# Đổi tên cuối cùng: không bao giờ để lại bản dở dang
mv "$TMP_DB" "$DB_FILE"
[[ -f "$TMP_UP" ]] && mv "$TMP_UP" "$UP_FILE"
log "Xong: $DB_FILE ($(du -h "$DB_FILE" | cut -f1))"

# 3) Offsite: mã hoá bằng age rồi đẩy lên S3. Lỗi ở đây KHÔNG chặn xoay vòng nhưng làm script thoát 1.
UPLOAD_FAILED=0
upload_offsite() {
  [[ -n "$AGE_RECIPIENT" ]] || { log "LỖI: có BACKUP_S3_BUCKET nhưng thiếu BACKUP_AGE_RECIPIENT, không đẩy tệp chưa mã hoá" >&2; return 1; }
  command -v age >/dev/null 2>&1 || { log "LỖI: chưa cài age (sudo apt install -y age)" >&2; return 1; }
  command -v aws >/dev/null 2>&1 || { log "LỖI: chưa cài AWS CLI v2" >&2; return 1; }
  local aws_args=(); [[ -n "$S3_ENDPOINT" ]] && aws_args+=(--endpoint-url "$S3_ENDPOINT")
  local f enc key size remote
  for f in "$DB_FILE" "$UP_FILE"; do
    [[ -f "$f" ]] || continue
    enc="$f.age"; key="$S3_PREFIX/$(basename "$f").age"
    age -r "$AGE_RECIPIENT" -o "$enc" "$f" || { rm -f "$enc"; return 1; }
    size="$(wc -c < "$enc" | tr -d ' ')"
    aws "${aws_args[@]}" s3 cp --only-show-errors "$enc" "s3://$S3_BUCKET/$key" || { rm -f "$enc"; return 1; }
    remote="$(aws "${aws_args[@]}" s3api head-object --bucket "$S3_BUCKET" --key "$key" --query ContentLength --output text)"       || { rm -f "$enc"; return 1; }
    rm -f "$enc"
    [[ "$remote" == "$size" ]] || { log "LỖI: kích thước trên S3 ($remote) khác bản mã hoá ($size): $key" >&2; return 1; }
    log "Đã đẩy s3://$S3_BUCKET/$key ($size byte)"
  done
}
if [[ -n "$S3_BUCKET" ]]; then
  upload_offsite || UPLOAD_FAILED=1
else
  log "CẢNH BÁO: chưa cấu hình BACKUP_S3_BUCKET, backup chỉ nằm trên VM"
fi

# 4) Bản tuần: bản daily chạy vào Chủ nhật được sao thêm sang tag "weekly"
if [[ "$TAG" == "daily" && "$(date -u +%u)" == "7" ]]; then
  cp "$DB_FILE" "$BACKUP_DIR/db-weekly-$TS.dump"
  [[ -f "$UP_FILE" ]] && cp "$UP_FILE" "$BACKUP_DIR/uploads-weekly-$TS.tar.gz"
  log "Đã tạo bản weekly"
fi

# 5) Xoay vòng (chỉ chạy tới đây khi bản mới đã thành công)
prune() { # prune <tag> <số bản giữ>
  local tag="$1" keep="$2" f
  for prefix in db uploads; do
    { ls -1t "$BACKUP_DIR/$prefix-$tag-"* 2>/dev/null || true; } | tail -n +$((keep + 1)) | while read -r f; do
      rm -f -- "$f"
    done
  done
}
prune daily "$KEEP_DAILY"
prune weekly "$KEEP_WEEKLY"
for f in "$BACKUP_DIR"/db-*; do
  [[ -e "$f" ]] || continue
  t="$(basename "$f" | sed -E 's/^db-(.*)-[0-9]{8}T[0-9]{6}Z\.dump$/\1/')"
  [[ "$t" == daily || "$t" == weekly ]] || echo "$t"
done | sort -u | while read -r t; do prune "$t" "$KEEP_OTHER"; done

if [[ "$UPLOAD_FAILED" -ne 0 ]]; then
  die "Backup cục bộ xong nhưng đẩy lên S3 thất bại"
fi
log "Hoàn tất backup. Đang giữ $(ls -1 "$BACKUP_DIR"/db-* | wc -l) bản DB."
