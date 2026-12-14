# ChemLab – Nền tảng học Hóa học 3D

Đồ án tốt nghiệp: hệ thống học Hóa học trực quan gồm backend Spring Boot và frontend Angular.

| Thư mục     | Công nghệ                                   | Cổng   |
|-------------|---------------------------------------------|--------|
| `backend/`  | Spring Boot 3.2, Java 17, Spring Security + JWT, JPA (H2 / MySQL / PostgreSQL) | `8888` |
| `frontend/` | Angular 17, Angular Material, Three.js, ngx-translate | `4200` |

## Chạy dự án

```bash
# Backend
cd backend
mvn spring-boot:run

# Frontend
cd frontend
npm install
npm start
```

## Biến môi trường

Key bí mật không được commit lên repo, cần đặt qua biến môi trường:

| Biến                 | Dùng cho                         | Bắt buộc |
|----------------------|----------------------------------|----------|
| `JWT_SECRET`         | Ký token đăng nhập (≥ 64 ký tự)  | Khi deploy |
| `OPENROUTER_API_KEY` | Các chức năng AI (OpenRouter)    | Khi dùng AI |
| `YOUTUBE_API_KEY`    | Gợi ý video bài giảng            | Không |

## Chạy bằng Docker (có sẵn dữ liệu mẫu)

```bash
docker compose up -d --build
```

| Dịch vụ  | Địa chỉ                                      |
|----------|----------------------------------------------|
| Web      | http://localhost:4200                        |
| API      | http://localhost:8888/api                    |
| MySQL    | `localhost:3307` (chemlab / chemlab123)      |

Lần chạy đầu tiên tự tạo dữ liệu mẫu (`BulkDataSeeder`): 12 lớp, 180 học sinh, 10 giáo viên,
32 bài học, ~200 câu hỏi, đề thi, bài nộp, kết quả quiz, thời khóa biểu. Xóa sạch để seed lại: `docker compose down -v`.

| Vai trò          | Tài khoản                                   | Mật khẩu     |
|------------------|---------------------------------------------|--------------|
| Quản trị viên    | `admin@chemlab.com`                         | `admin123`   |
| Giáo viên        | `teacher@chemlab.com`, `gv01` … `gv10@chemlab.com` | `teacher123` |
| Kiểm duyệt viên  | `checker@chemlab.com`, `kd01`, `kd02@chemlab.com`  | `checker123` |
| Học sinh         | `student@chemlab.com`, `hs001` … `hs180@chemlab.com` | `student123` |

## Deploy Render (gói free)

`render.yaml` tạo 1 PostgreSQL free + 1 web service free (backend phục vụ luôn giao diện Angular, build bằng `Dockerfile.render`).

1. Render Dashboard → **New** → **Blueprint** → chọn repo này.
2. Nhập `OPENROUTER_API_KEY` (và `YOUTUBE_API_KEY` nếu có) khi được hỏi; `JWT_SECRET` và thông tin DB được tạo tự động.
3. Chờ build xong (~10 phút lần đầu), mở URL `https://<tên-service>.onrender.com`.

Giới hạn gói free: service ngủ sau 15 phút không có truy cập (lần mở tiếp theo chờ ~1–3 phút);
PostgreSQL free hết hạn sau 30 ngày, khi đó tạo DB mới và deploy lại là có dữ liệu mẫu.
