#!/usr/bin/env bash
# Khôi phục từ backup (phiên B3). Mặc định an toàn: khôi phục vào DB MỚI, không đụng DB đang chạy.
# Dùng:
#   deploy/scripts/restore.sh backups/db-daily-<ts>.dump                      # vào DB mới tntask_restore_<ts>
#   deploy/scripts/restore.sh db-daily-<ts>.dump.age --s3 --identity ~/tntask-backup.key
#   deploy/scripts/restore.sh <dump> --uploads <uploads.tar.gz> --uploads-volume <tên volume>
#   deploy/scripts/restore.sh <dump> --target-db <tên> [--replace]            # DB đích tự chọn
#   deploy/scripts/restore.sh <dump> --live --yes-overwrite-live              # ĐÈ DB đang chạy (dừng backend trước)
# Nguồn <dump>: đường dẫn cục bộ, hoặc với --s3 là tên/khoá object trong bucket
#   (BACKUP_S3_BUCKET/BACKUP_S3_PREFIX lấy từ môi trường hoặc .env). Tệp .age cần --identity <khoá riêng>.
# Biến: ENV_FILE (mặc định .env), COMPOSE_PROJECT (mặc định tntask), BACKUP_S3_ENDPOINT (chỉ test MinIO).
# Thoát khác 0 khi lỗi. Khoá riêng age KHÔNG nằm trên VM: chép lên tạm thời rồi xoá (xem docs/RUNBOOK.md).
set -euo pipefail

SRC=""; FROM_S3=0; IDENTITY=""; TARGET_DB=""; REPLACE=0; LIVE=0; YES_LIVE=0
UPLOADS=""; UPLOADS_VOLUME=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --s3) FROM_S3=1; shift ;;
    --identity) IDENTITY="${2:?Thiếu giá trị cho --identity}"; shift 2 ;;
    --target-db) TARGET_DB="${2:?Thiếu giá trị cho --target-db}"; shift 2 ;;
    --replace) REPLACE=1; shift ;;
    --live) LIVE=1; shift ;;
    --yes-overwrite-live) YES_LIVE=1; shift ;;
    --uploads) UPLOADS="${2:?Thiếu giá trị cho --uploads}"; shift 2 ;;
    --uploads-volume) UPLOADS_VOLUME="${2:?Thiếu giá trị cho --uploads-volume}"; shift 2 ;;
    -*) echo "Tham số không hợp lệ: $1" >&2; exit 2 ;;
    *) [[ -z "$SRC" ]] || { echo "Chỉ nhận một nguồn backup" >&2; exit 2; }; SRC="$1"; shift ;;
  esac
done
[[ -n "$SRC" ]] || { sed -n '2,13p' "$0" >&2; exit 2; }

cd "$(dirname "$0")/../.."
ENV_FILE="${ENV_FILE:-.env}"
PROJECT="${COMPOSE_PROJECT:-tntask}"
COMPOSE="docker compose -p $PROJECT -f docker-compose.prod.yml --env-file $ENV_FILE"

log() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*"; }
die() { log "LỖI: $*" >&2; exit 1; }

envval() {
  local k="$1" v="${!1:-}"
  if [[ -z "$v" && -f "$ENV_FILE" ]]; then
    v="$(grep -E "^$k=" "$ENV_FILE" | tail -1 | cut -d= -f2- | sed -E "s/^[\"']|[\"']$//g" || true)"
  fi
  printf '%s' "$v"
}

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

PG_CID="$($COMPOSE ps -q postgres)"
[[ -n "$PG_CID" ]] || die "Container postgres chưa chạy (project $PROJECT)"
LIVE_DB="$($COMPOSE exec -T postgres sh -c 'printf %s "$POSTGRES_DB"')"
psql_sys() { $COMPOSE exec -T postgres sh -c "psql -U \"\$POSTGRES_USER\" -d postgres -v ON_ERROR_STOP=1 -tA $*"; }

# 1) Lấy tệp nguồn (tải từ S3 nếu cần)
FILE="$SRC"
if [[ "$FROM_S3" -eq 1 ]]; then
  BUCKET="$(envval BACKUP_S3_BUCKET)"; PREFIX="$(envval BACKUP_S3_PREFIX)"; PREFIX="${PREFIX:-tntask}"
  ENDPOINT="$(envval BACKUP_S3_ENDPOINT)"
  [[ -n "$BUCKET" ]] || die "Thiếu BACKUP_S3_BUCKET"
  command -v aws >/dev/null 2>&1 || die "Chưa cài AWS CLI v2"
  key="$SRC"; [[ "$key" == */* ]] || key="$PREFIX/$key"
  aws_args=(); [[ -n "$ENDPOINT" ]] && aws_args+=(--endpoint-url "$ENDPOINT")
  FILE="$WORK/$(basename "$key")"
  log "Tải s3://$BUCKET/$key ..."
  aws "${aws_args[@]}" s3 cp --only-show-errors "s3://$BUCKET/$key" "$FILE" || die "Tải từ S3 thất bại"
fi
[[ -s "$FILE" ]] || die "Không thấy tệp backup: $FILE"

# 2) Giải mã nếu là .age
if [[ "$FILE" == *.age ]]; then
  [[ -n "$IDENTITY" && -f "$IDENTITY" ]] || die "Bản mã hoá cần --identity <khoá riêng age>"
  command -v age >/dev/null 2>&1 || die "Chưa cài age"
  DEC="$WORK/$(basename "${FILE%.age}")"
  age -d -i "$IDENTITY" -o "$DEC" "$FILE" || die "Giải mã thất bại (sai khoá?)"
  FILE="$DEC"
fi

# 3) Kiểm tra dump đọc được trước khi đụng tới bất kỳ DB nào
$COMPOSE exec -T postgres pg_restore --list < "$FILE" >/dev/null || die "pg_restore --list không đọc được: $FILE"

# 4) Chọn DB đích và các cờ bảo vệ
if [[ "$LIVE" -eq 1 ]]; then
  [[ -z "$TARGET_DB" ]] || die "--live và --target-db loại trừ nhau"
  [[ "$YES_LIVE" -eq 1 ]] || die "Đè DB đang chạy ($LIVE_DB) cần thêm --yes-overwrite-live"
  TARGET_DB="$LIVE_DB"
else
  TARGET_DB="${TARGET_DB:-tntask_restore_$(date -u +%Y%m%dT%H%M%SZ)}"
  [[ "$TARGET_DB" =~ ^[A-Za-z0-9_]+$ ]] || die "Tên DB không hợp lệ: $TARGET_DB"
  [[ "$TARGET_DB" != "$LIVE_DB" ]] || die "Đích trùng DB đang chạy ($LIVE_DB): dùng --live --yes-overwrite-live nếu thật sự muốn đè"
fi

# 5) Chuẩn bị DB đích
exists="$(psql_sys "-c \"SELECT 1 FROM pg_database WHERE datname='$TARGET_DB'\"")"
if [[ "$LIVE" -eq 1 ]]; then
  log "Dừng backend để đè DB $TARGET_DB ..."
  $COMPOSE stop backend
fi
if [[ -n "$exists" ]]; then
  [[ "$LIVE" -eq 1 || "$REPLACE" -eq 1 ]] || die "DB $TARGET_DB đã tồn tại: thêm --replace để xoá và tạo lại"
  log "Xoá DB $TARGET_DB cũ ..."
  psql_sys "-c \"SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='$TARGET_DB' AND pid<>pg_backend_pid()\"" >/dev/null
  psql_sys "-c \"DROP DATABASE \\\"$TARGET_DB\\\"\"" >/dev/null
fi
psql_sys "-c \"CREATE DATABASE \\\"$TARGET_DB\\\"\"" >/dev/null

# 6) Khôi phục (DB vừa tạo nên --clean --if-exists vô hại, giữ đúng thiết kế)
log "pg_restore vào $TARGET_DB ..."
START=$SECONDS
$COMPOSE exec -T postgres sh -c "pg_restore -U \"\$POSTGRES_USER\" -d \"$TARGET_DB\" --clean --if-exists --no-owner --exit-on-error" < "$FILE" \
  || die "pg_restore thất bại (DB $TARGET_DB còn dở, kiểm tra rồi xoá)"
log "pg_restore xong sau $((SECONDS - START))s"

# 7) uploads/
if [[ -n "$UPLOADS" ]]; then
  [[ -s "$UPLOADS" ]] || die "Không thấy tệp uploads: $UPLOADS"
  [[ -n "$UPLOADS_VOLUME" ]] || die "Có --uploads thì cần --uploads-volume <tên volume>"
  [[ "$UPLOADS_VOLUME" != "${PROJECT}_uploads" || "$LIVE" -eq 1 ]] || die "Volume uploads đang chạy: dùng --live --yes-overwrite-live"
  tar -tzf "$UPLOADS" >/dev/null || die "Tệp uploads không đọc được"
  docker volume create "$UPLOADS_VOLUME" >/dev/null
  IMG="$(docker inspect -f '{{.Config.Image}}' "$PG_CID")"
  log "Giải nén uploads vào volume $UPLOADS_VOLUME ..."
  MSYS_NO_PATHCONV=1 docker run --rm -i -v "$UPLOADS_VOLUME:/data" --entrypoint tar "$IMG" -xzf - -C /data < "$UPLOADS" \
    || die "Giải nén uploads thất bại"
fi

# 8) Tóm tắt số dòng các bảng chính để đối chiếu
log "Số dòng trong $TARGET_DB:"
for t in \"user\" workspace project sprint task ai_trace_link; do
  n="$($COMPOSE exec -T postgres sh -c "psql -U \"\$POSTGRES_USER\" -d \"$TARGET_DB\" -tA -c 'SELECT count(*) FROM $t'" 2>/dev/null || echo '?')"
  echo "  $t: $n"
done

if [[ "$LIVE" -eq 1 ]]; then
  log "Đã đè DB đang chạy. Khởi động lại backend: $COMPOSE up -d backend"
else
  log "Xong. DB mới: $TARGET_DB. Để app dùng DB này: đặt POSTGRES_DB=$TARGET_DB trong .env rồi '$COMPOSE up -d' (hoặc dùng --live)."
fi
