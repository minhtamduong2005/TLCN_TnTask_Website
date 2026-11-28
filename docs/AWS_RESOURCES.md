# Tài nguyên AWS của TnTask

Ghi lại để dọn dẹp sau bảo vệ. Thứ tự dọn: tải backup cuối về máy → Terminate instance → **Release Elastic IP** → xóa EBS volume/snapshot còn sót → xóa S3 bucket (cả các phiên bản) → xóa CloudWatch alarm/SNS → xóa DNS. Lọc theo tag `Project=tntask`. **Không ghi secret** (mật khẩu, khóa, mã MFA) vào file này.

| Tài nguyên | Giá trị | Ngày tạo |
|---|---|---|
| Region | `ap-southeast-1` (Singapore) | 2026-11-17 |
| IAM user dùng hằng ngày | `tntask-admin` (AdministratorAccess, có MFA) | 2026-11-17 |
| Key pair | `tntask-key` (ED25519). File `.pem` ở `C:\Users\duong\.ssh\tntask-key.pem` trên máy người dùng, **ngoài repo** | 2026-11-17 |
| Security group | `tntask-sg`: 22, 80 và 443 từ Internet. Cổng 22 mở `0.0.0.0/0` (sửa 2026-11-25) vì IP nhà đổi theo wifi và runner GitHub Actions không có IP cố định; SSH chỉ nhận key | 2026-11-17 |
| Key SSH cho CI | `tntask-ci` (ED25519). Private key chỉ ở `C:\Users\duong\.ssh\tntask-ci` trên laptop và secret `DEPLOY_SSH_KEY`; trên VM nằm trong `authorized_keys` với tiền tố `restrict` | 2026-11-25 |
| IAM role | `tntask-ec2-role` (`AmazonSSMManagedInstanceCore` + policy inline `tntask-backup-s3`) | 2026-11-17 |
| EC2 | `tntask-server`, `i-00403b4d820286c6e`, t3.small, Ubuntu 24.04, AZ `ap-southeast-1a`, gp3 30GB mã hóa, CPU Standard, IMDSv2 | 2026-11-17 |
| Elastic IP | `13.213.102.2` (gắn với `tntask-server`) | 2026-11-17 |
| S3 bucket backup | `tntask-backup-323884514989` (ap-southeast-1, versioning bật, chặn public, SSE-S3, lifecycle 30 ngày); role `tntask-ec2-role` có policy inline `tntask-backup-s3` (Put/Get/List, không Delete). Tag `Project=tntask` | 2026-11-28 |
| VPC | Mặc định `vpc-059072e81475efa60` | có sẵn |

## Trạng thái máy chủ (cuối 2026-11-17)

Đã làm: cập nhật hệ thống, múi giờ `Asia/Ho_Chi_Minh`, swap 2GB (tự bật sau reboot), Docker 29.1.3 + Compose 2.40.3 (chạy không cần sudo, log giới hạn 10MB×3), `unattended-upgrades`, `fail2ban`, thư mục `~/tntask/{backups,deploy}`. Đã thử reboot: swap và Docker tự lên.

Chưa làm: tên miền + HTTPS (E4), S3/snapshot/cảnh báo CloudWatch (E5), triển khai ứng dụng (Deploy D1–D3). Chưa có Budget cảnh báo chi phí (đã bỏ qua E1.4).

## Chi phí

Máy chạy 24/7 khoảng 25–27 USD/tháng. Nếu chưa dùng, **Stop** instance (vẫn tốn EBS + Elastic IP khoảng 7 USD/tháng); credit hết hạn **tháng 7/2027**, còn ~195 USD tính đến 2026-11-17.
