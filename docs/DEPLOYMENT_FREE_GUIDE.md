# Hướng Dẫn Triển Khai TnTask Trên AWS — Phương Án Miễn Phí (0 VNĐ)

Tài liệu này được biên soạn dành riêng cho nhóm đồ án **TnTask**, hướng dẫn chi tiết cách đưa toàn bộ hệ thống lên **Amazon Web Services (AWS)** bằng gói **AWS Free Tier (12 tháng 0 đồng)**, vừa thỏa mãn mong muốn dùng AWS chuyên nghiệp để ghi điểm trong hồ sơ đồ án, vừa đảm bảo **an toàn tuyệt đối không bị trừ tiền thẻ Visa**.

---

## 1. Bản Đồ Dịch Vụ AWS Miễn Phí 100%

Hệ thống được quy hoạch hoàn toàn nằm trong các hạn mức miễn phí (Free Tier) của AWS:

| Thành phần TnTask | Dịch vụ AWS sử dụng | Hạn mức Free Tier của AWS | Chi phí thực tế |
| :--- | :--- | :--- | :---: |
| **Backend (Spring Boot)** | **AWS EC2 (`t2.micro` hoặc `t3.micro`)** | **750 giờ/tháng** (chạy 24/7 liên tục cả tháng) | **0 VNĐ** |
| **Ổ cứng máy chủ** | **EBS General Purpose SSD** | **30 GB dung lượng miễn phí** | **0 VNĐ** |
| **Cơ sở dữ liệu & Caching** | **PostgreSQL 16 & Redis 7** (chạy Docker trong EC2) | Sử dụng tài nguyên máy ảo và ổ cứng 30GB EBS | **0 VNĐ** |
| **Frontend Web** | **Amazon S3 + CloudFront CDN** | S3: 5GB miễn phí; CloudFront: **1 TB băng thông/tháng vĩnh viễn** | **0 VNĐ** |
| **Chứng chỉ bảo mật HTTPS** | **Let's Encrypt Certbot / AWS ACM** | Miễn phí trọn đời | **0 VNĐ** |
| **Tự động hóa CI/CD** | **GitHub Actions** | **2,000 phút chạy kiểm thử/tháng** | **0 VNĐ** |

```mermaid
flowchart TD
    User([Người dùng / Giảng viên]) -->|HTTPS| CloudFront[AWS CloudFront CDN]
    CloudFront -->|Tải giao diện SPA| S3[(Amazon S3 Static Bucket)]
    User -->|REST API & WebSocket WSS| EC2[AWS EC2 Ubuntu 24.04 t2.micro]

    subgraph EC2Server["Bên Trong Máy Ảo AWS EC2 (Docker Network)"]
        direction TB
        NginxProxy[Nginx Reverse Proxy & SSL]
        BackendContainer[tntask-backend: Spring Boot Java 21]
        PostgresContainer[(PostgreSQL 16 Volume)]
        RedisContainer[(Redis 7)]
        
        NginxProxy -->|Proxy Pass :8080| BackendContainer
        BackendContainer --> PostgresContainer
        BackendContainer --> RedisContainer
    end

    BackendContainer -->|Outbound HTTPS| GeminiAPI[Google Gemini API]
    BackendContainer -->|WebRTC| JaaS[Jitsi Meeting JaaS]
```

---

## 2. Bí Quyết Số 1: "Cứu Tinh" 4GB Swap RAM Cho EC2 `t2.micro`

> [!WARNING]
> Máy ảo `t2.micro` miễn phí của AWS chỉ có **1GB RAM vật lý**. Spring Boot 3 + PostgreSQL + Redis khi khởi động sẽ cần khoảng 1.5GB – 2GB RAM. Nếu không có bước này, máy ảo sẽ bị treo (**Out of Memory Crash**).
> 
> **Giải pháp kỹ thuật chuẩn:** Tận dụng 30GB ổ cứng SSD miễn phí của AWS để tạo **4GB Swap RAM (RAM ảo)**. Sau khi bật, máy ảo sẽ hoạt động mượt mà tương đương gói 5GB RAM mà không mất thêm 1 xu!

---

## 3. Quy Trình Cài Đặt Từng Bước Lên AWS (Khoảng 20 Phút)

---

### BƯỚC 1: Khởi Tạo Máy Ảo AWS EC2 (Free Tier)
1. Đăng nhập vào **[AWS Management Console](https://console.aws.amazon.com/)**.
2. Chọn Region gần Việt Nam nhất: **Singapore (`ap-southeast-1`)**.
3. Vào dịch vụ **EC2** $\rightarrow$ Bấm nút màu cam **Launch Instance**:
   - **Name:** `tntask-server`
   - **OS Image:** `Ubuntu Server 24.04 LTS (HVM)` (có nhãn *Free tier eligible*).
   - **Instance type:** `t2.micro` (hoặc `t3.micro` tùy khu vực, chọn loại có nhãn *Free tier eligible*).
   - **Key pair (login):** Chọn *Create new key pair* $\rightarrow$ Đặt tên `tntask-key` $\rightarrow$ Tải file `.pem` về máy (giữ cẩn thận để SSH).
   - **Network settings (Firewall / Security Group):**
     - Tích chọn: `Allow SSH traffic from Anywhere (0.0.0.0/0)`
     - Tích chọn: `Allow HTTPS traffic from the internet`
     - Tích chọn: `Allow HTTP traffic from the internet`
     - Bấm *Edit* $\rightarrow$ Thêm 1 rule: Custom TCP Port `8080` (để test Backend trực tiếp).
   - **Configure storage:** Sửa từ `8 GiB` thành **`25 GiB`** (Hạn mức Free Tier cho phép tối đa 30 GiB).
4. Bấm **Launch Instance**. Đợi 1 phút máy ảo sẽ ở trạng thái `Running`.
5. Sao chép địa chỉ **Public IPv4 address** của máy ảo (ví dụ: `13.250.xx.xx`).

---

### BƯỚC 2: Cài Đặt Môi Trường & Bật 4GB Swap RAM Trên EC2

Mở Terminal trên máy tính của bạn (PowerShell hoặc Git Bash), di chuyển đến thư mục chứa file `tntask-key.pem` và gõ lệnh kết nối SSH:

```bash
# Phân quyền cho file key (nếu dùng Linux/macOS hoặc Git Bash)
chmod 400 tntask-key.pem

# Kết nối vào máy ảo AWS
ssh -i tntask-key.pem ubuntu@<IP-PUBLIC-AWS>
```

Khi đã vào bên trong máy ảo AWS, hãy chạy lần lượt các cụm lệnh sau:

#### 1. Kích hoạt 4GB Swap RAM (Bắt buộc):
```bash
sudo fallocate -l 4G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab

# Kiểm tra lại dung lượng:
free -h
# Bạn sẽ thấy Swap: 4.0Gi đã sẵn sàng!
```

#### 2. Cài đặt Docker & Docker Compose:
```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y docker.io docker-compose git
sudo usermod -aG docker ubuntu

# Khởi động lại session docker:
newgrp docker
```

---

### BƯỚC 3: Triển Khai Backend, Database & Redis Bằng Docker Compose

1. Clone mã nguồn dự án vào máy ảo EC2:
   ```bash
   cd ~
   git clone https://github.com/<tai-khoan-cua-ban>/tntask.git
   cd tntask
   ```

2. Tạo file biến môi trường production `tntask-backend/.env`:
   ```bash
   nano tntask-backend/.env
   ```
   Dán nội dung cấu hình vào:
   ```ini
   SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/tntask_db
   SPRING_DATASOURCE_USERNAME=postgres
   SPRING_DATASOURCE_PASSWORD=Password123!
   SPRING_REDIS_HOST=redis
   SPRING_REDIS_PORT=6379
   JWT_SECRET_KEY=9a4f2c8d7e1b5a3f6c8e0d2b4a6f8c1e3d5b7a9c2e4f6a8b0d2e4f6a8b0c2e4f
   GEMINI_API_KEY=<gemini-api-key-cua-ban>
   SERVER_PORT=8080
   ```
   *(Bấm `Ctrl + O` $\rightarrow$ `Enter` để lưu, `Ctrl + X` để thoát).*

3. Khởi chạy toàn bộ hệ thống bằng Docker Compose:
   ```bash
   docker compose up -d --build
   ```
4. Kiểm tra các container đang chạy:
   ```bash
   docker ps
   ```
   *Bạn sẽ thấy cả 3 container: `tntask-backend`, `tntask-postgres`, và `tntask-redis` đều đang chạy ở trạng thái Healthy!*

---

### BƯỚC 4: Triển Khai Frontend (2 Lựa Chọn Miễn Phí 0đ)

#### Lựa chọn A (Đúng chuẩn AWS 100%): Dùng Amazon S3 + CloudFront
1. Tạo 1 **S3 Bucket** tên `tntask-frontend-bucket` $\rightarrow$ Bật chế độ *Static website hosting*.
2. Tại máy local, chạy `npm run build` $\rightarrow$ Thư mục `dist` được tạo ra.
3. Đẩy toàn bộ file trong `dist` lên S3 Bucket.
4. Tạo một **CloudFront Distribution** trỏ về S3 Bucket $\rightarrow$ CloudFront sẽ tự sinh cho bạn đường link HTTPS tốc độ cao toàn cầu miễn phí vĩnh viễn (1 TB băng thông/tháng).

#### Lựa chọn B (Dễ nhất - Đưa vào Docker Compose EC2 luôn):
Trong file `docker-compose.yml`, thêm một service `frontend` chạy Nginx cổng `80` phục vụ trực tiếp file build của React, kết nối ngược về Backend cổng `8080`. Khi đó chỉ cần gõ đúng IP máy ảo AWS là web chạy ngay lập tức!

---

### BƯỚC 5: Thiết Lập CI/CD Tự Động Bằng GitHub Actions

Tạo file `.github/workflows/aws-deploy.yml` để mỗi khi bạn merge code vào `main`, GitHub Actions sẽ tự động SSH vào AWS EC2 kéo code mới và khởi động lại:

```yaml
name: Deploy to AWS EC2

on:
  push:
    branches: [ main ]

jobs:
  test-and-deploy:
    name: Run Tests & Deploy to AWS
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Code
        uses: actions/checkout@v4

      - name: Setup Java 21 & Maven Cache
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
          cache: maven

      - name: Run Backend Tests
        working-directory: tntask-backend
        run: mvn test

      - name: Deploy to AWS EC2 via SSH
        uses: appleboy/ssh-action@v1.0.3
        with:
          host: ${{ secrets.AWS_EC2_HOST }}
          username: ubuntu
          key: ${{ secrets.AWS_EC2_SSH_KEY }}
          script: |
            cd ~/tntask
            git pull origin main
            docker compose down
            docker compose up -d --build
            docker image prune -f
```

---

## 4. Bí Quyết Chống Bị Trừ Tiền Thẻ Visa (AWS Budget Alert 0$)

Để đảm bảo không bao giờ bị trừ tiền ngoài ý muốn:

1. Vào thanh tìm kiếm của AWS Console $\rightarrow$ Gõ **AWS Budgets**.
2. Bấm **Create budget**:
   - Chọn template: **Zero spend budget** (Hạn mức 0 USD).
   - Nhập email của bạn vào ô nhận cảnh báo.
3. Bấm **Create**.
$\rightarrow$ *Ngay khi tài khoản phát sinh bất kỳ khoản phí nào dù chỉ $0.01 (1 xu), AWS sẽ ngay lập tức gửi email cảnh báo về điện thoại cho bạn để bạn kiểm tra và tắt dịch vụ kịp thời!*

---

## 5. Tổng Kết Đánh Giá

* **Tên tuổi thương hiệu:** Sử dụng AWS mang lại uy tín chuyên nghiệp hàng đầu cho buổi bảo vệ đồ án.
* **Chi phí:** **0 VNĐ / 0 USD** nhờ gói Free Tier 12 tháng của AWS EC2 kết hợp 4GB Swap RAM.
* **WebSocket:** Chạy ổn định 24/7 trực tiếp trên cổng máy ảo EC2, không bị rớt kết nối hoặc dính timeout.
