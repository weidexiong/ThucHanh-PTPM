# BỘ CA KIỂM THỬ TRIỂN KHAI, SỰ CỐ & BẢO TOÀN DỮ LIỆU (DEP01–DEP08 — TH8)

| Mã TC | Tình huống kiểm thử | Lệnh / Thao tác | Kết quả mong đợi & Bằng chứng |
|:---:|---|---|---|
| **DEP01** | Khởi động toàn hệ thống bằng 1 lệnh | `cd th2 && docker compose up -d --build` → `docker compose ps` | Cả 9 container `healthy`; Eureka Dashboard hiển thị đủ 4 service (`TH2-PITCH-SERVICE` có `UP (2)`) |
| **DEP02** | Kiểm tra sức khỏe Actuator | `GET /actuator/health` trên `8761`, `8081`, `8082`, `8086`, `8085`, `8083` | Đều trả `200 OK` + `{"status":"UP"}`; không lộ thông tin nhạy cảm (`show-details=never`) |
| **DEP03** | Dừng 1 instance Pitch (Chịu lỗi) | `docker compose stop th2-pitch-service-1` → gọi `POST /api/v1/bookings` | Đặt sân vẫn thành công `201 Created` nhờ `th2-pitch-service-2` |
| **DEP04** | Dừng cả 2 instance Pitch | `docker compose stop th2-pitch-service-2` → gọi `POST /api/v1/bookings` | Trả `503 Service Unavailable`, log Booking ghi rõ nguyên nhân, không tạo bản ghi rác |
| **DEP05** | Khởi động lại Pitch Service | `docker compose start th2-pitch-service-1 th2-pitch-service-2` | Đăng ký lại Eureka `UP (2)`, đặt sân hoạt động bình thường |
| **DEP06** | Dừng Payment Service | `docker compose stop th2-payment-service` → gọi `POST /api/v1/bookings/{id}/pay` | Trả `503 PAYMENT_UNAVAILABLE`, đơn chuyển `tu_choi`, **không đánh dấu `da_duyet`** |
| **DEP07** | Dừng `mysql-th2-pitch` | `docker compose stop mysql-th2-pitch` → kiểm `/actuator/health` trên `:8082` → `start` lại | Actuator chuyển `DOWN` do mất kết nối HikariCP; bật lại thì tự phục hồi `UP`, dữ liệu sân còn nguyên |
| **DEP08** | Bảo toàn dữ liệu qua Named Volume | `docker compose down` (không `-v`) → `docker compose up -d` → `SELECT` trên `mysql-th2-booking` | Toàn bộ đơn đặt sân trước khi `down` vẫn còn nguyên vẹn 100% |
