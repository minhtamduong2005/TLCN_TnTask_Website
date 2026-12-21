# Minh chứng 7.4: giám sát sau triển khai (đo ngày 2026-12-15)

| Nguồn tín hiệu | Ngưỡng | Kênh báo | Ảnh |
|---|---|---|---|
| Kênh nhận email SNS `tntask-alerts` | email đã Confirmed | email | `anh/01-sns-confirmed.png` |
| CloudWatch `tntask-status-check-failed`, `tntask-cpu-high` | StatusCheckFailed ≥ 1; CPU > 80% trong 15 phút | SNS → email | `anh/02-alarms.png` |
| AWS Budget `tntask-monthly` | 30 USD/tháng (đã dùng 13,32; dự báo 29,71) | email | `anh/03-budget.png` |
| UptimeRobot `tntask-health` | gọi actuator/health mỗi 5 phút | email | `anh/04-uptime-monitor.png` |
| Diễn tập: dừng backend | xuất hiện lỗi HTTP 502 lúc 08:32:19 | email "down" | `anh/05-email-down.png` |
| Diễn tập: bật lại backend | hồi phục lúc 08:37:24, sự cố 5 phút 5 giây | email "up" | `anh/06-email-up.png` |
| Diễn tập: reboot VM | cả 5 container tự lên, 4 healthy | `docker ps` | `anh/07-docker-ps-sau-reboot.png` |

Cũng có: Docker healthcheck, smoke test và tự rollback trong `deploy.yml`, healthchecks.io cho backup. Hạn chế: gói UptimeRobot miễn phí kiểm tra 5 phút/lần; CloudWatch chưa thu log ứng dụng (xem log bằng `docker compose logs`).
