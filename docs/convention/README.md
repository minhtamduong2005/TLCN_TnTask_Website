# Ghi chú quan sát cho quy ước (K1–K12)

Thư mục này chứa dữ liệu thô để K13 viết `docs/CODING_CONVENTION.md`. Kế hoạch: `docs/TnTask_Convention_Plan.md`.

## Mỗi file `K<n>.md` có các mục

- **Đã đọc:** danh sách tệp (hoặc thư mục + số tệp) và tổng dòng. Tệp không đọc phải nêu lý do.
- **Quan sát:** bảng `Mẫu | Ví dụ (tệp:dòng) | Số chỗ theo mẫu / số chỗ áp dụng | Lệnh đếm`. Chỉ ghi mẫu lặp lại, kèm mẫu ngược nếu có.
- **Sai lệch:** từng chỗ lệch mẫu đa số, kèm `tệp:dòng` và loại (**an toàn** → `docs/KNOWN_BUGS.md`; **phong cách** → chỉ ghi ở đây).
- **Quy tắc ứng viên:** câu tiếng Việt, mã tạm `C-<mục>-<số>`.
- **Câu hỏi cho người dùng:** mẫu chia đôi (60–90%).

## Quy ước chung

- Mã quy tắc: `C-<mục>-<số>`; mục viết tắt theo khu vực: `TOOL` (công cụ), `BE` (backend), `FE` (frontend), `TEST`, `MIG` (migration), `GIT`, `CI`, `SEC` (bảo mật), `DOC`.
- Ngưỡng: mẫu tuân thủ ≥ 90% số chỗ áp dụng thành quy tắc; 60–90% hỏi người dùng; dưới 60% bỏ.
- Bằng chứng luôn kèm lệnh đếm chạy lại được (`rg`, `find`, `git`), ghi cả thư mục chạy. Số trong ghi chú là số của **lát**; K13 đếm lại trên toàn repo.
- Tiếng Việt cho nội dung; tên tệp/lớp/lệnh giữ nguyên.
