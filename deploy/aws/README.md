# Backup lên S3 (phiên B2)

Thay `BUCKET_NAME` bằng tên duy nhất toàn cầu, ví dụ `tntask-backup-<12 số account id>`. Vùng: `ap-southeast-1`.
Các lệnh `aws` dưới đây chạy trên **laptop** (đã `aws configure` bằng user quản trị) hoặc dùng AWS CloudShell.

## 1. Tạo bucket (NGƯỜI LÀM, một lần)

```bash
B=BUCKET_NAME; R=ap-southeast-1
aws s3api create-bucket --bucket $B --region $R --create-bucket-configuration LocationConstraint=$R
aws s3api put-public-access-block --bucket $B --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
aws s3api put-bucket-versioning --bucket $B --versioning-configuration Status=Enabled
aws s3api put-bucket-encryption --bucket $B --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}'
aws s3api put-bucket-tagging --bucket $B --tagging 'TagSet=[{Key=Project,Value=tntask}]'
sed "s/BUCKET_NAME/$B/" deploy/aws/backup-s3-policy.json > /tmp/policy.json
aws iam put-role-policy --role-name tntask-ec2-role --policy-name tntask-backup-s3 --policy-document file:///tmp/policy.json
aws s3api put-bucket-lifecycle-configuration --bucket $B --lifecycle-configuration file://deploy/aws/backup-s3-lifecycle.json
```

Role EC2 **không có `DeleteObject`**: kẻ chiếm được VM không xoá được backup; bản cũ tự hết hạn nhờ lifecycle (30 ngày, bản cũ của object bị ghi đè 7 ngày).

## 2. Khoá mã hoá age (NGƯỜI LÀM, trên laptop, một lần)

```bash
age-keygen -o tntask-backup.key     # in ra "Public key: age1..."
```
- **Khoá riêng** (`tntask-backup.key`): cất vào trình quản lý mật khẩu + USB. **Không đưa lên VM, không commit.** Mất khoá = mất khả năng đọc backup.
- **Khoá công khai** (`age1...`): đặt vào `.env` trên VM.

## 3. Cài công cụ trên VM (NGƯỜI LÀM, một lần)

```bash
sudo apt install -y age unzip
curl -fsSL "https://awscli.amazonaws.com/awscli-exe-linux-x86_64.zip" -o /tmp/awscliv2.zip
unzip -q /tmp/awscliv2.zip -d /tmp && sudo /tmp/aws/install
aws sts get-caller-identity          # phải thấy role tntask-ec2-role (không cần khoá)
```
Nếu `aws` báo lỗi IMDS/credentials: kiểm tra instance profile đã gắn `tntask-ec2-role`.

## 4. Cấu hình `.env` trên VM

```
BACKUP_S3_BUCKET=BUCKET_NAME
BACKUP_AGE_RECIPIENT=age1...
BACKUP_HEALTHCHECK_URL=https://hc-ping.com/<uuid>     # tuỳ chọn
```
Healthchecks.io (gói free): tạo check, period 1 ngày, grace 2 giờ, rồi dán URL ping. Check sẽ báo cả khi cron không chạy.
Chạy thử: `deploy/scripts/backup.sh --tag manual`, rồi `aws s3 ls s3://BUCKET_NAME/tntask/`.

## 5. Giải mã một bản (kiểm chứng, trên laptop)

```bash
aws s3 cp s3://BUCKET_NAME/tntask/db-manual-<timestamp>.dump.age .
age -d -i tntask-backup.key -o db.dump db-manual-<timestamp>.dump.age
pg_restore --list db.dump | head
```

## 6. Bản sao `.env` (không tự động)

`.env` chứa secret nên **không** đẩy lên bucket. Tự cất một bản mã hoá: `age -r <khoá công khai> -o env.age .env`, rồi lưu `env.age` vào trình quản lý mật khẩu. Làm lại mỗi khi đổi secret.
