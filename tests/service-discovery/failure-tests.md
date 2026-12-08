# BỘ CA KIỂM THỬ SERVICE DISCOVERY & SỰ CỐ (TC01–TC06 — TH7)

| Mã TC | Tình huống kiểm thử | Thao tác thực hiện | Kết quả mong đợi |
|:---:|---|---|---|
| **TC01** | Khởi động Registry và các dịch vụ | Chạy Eureka (`:8761`) + Auth (`:8081`) + Pitch×2 (`:8082`, `:8086`) + Payment (`:8085`) + Booking (`:8083`) | Eureka Dashboard `http://localhost:8761` hiển thị đủ 4 dịch vụ, `TH2-PITCH-SERVICE` có `UP (2)` |
| **TC02** | Consumer gọi Provider theo Service ID | Gửi `POST /api/v1/bookings` kèm JWT (`booking-service` gọi `http://th2-pitch-service/api/v1/pitches/1`) | `201 Created`, tính tiền chính xác, không hề hard-code `localhost:8082` |
| **TC03** | Cân bằng tải 2 instance Pitch | Gửi 20 request `GET /api/v1/bookings/pitch-instance` | Cả `pitch-1 (:8082)` và `pitch-2 (:8086)` đều xử lý luân phiên |
| **TC04** | Dừng 1 instance Pitch (`:8082`) | Tắt terminal `pitch-1`, tiếp tục gửi `GET /api/v1/bookings/pitch-instance` & `POST /api/v1/bookings` | Hệ thống vẫn phục vụ `200`/`201` bình thường qua `pitch-2 (:8086)` (có Retry khi chuyển mạch) |
| **TC05** | Dừng cả 2 instance Pitch | Tắt tiếp `pitch-2`, gọi `POST /api/v1/bookings` | Booking trả lỗi có kiểm soát `503 Service Unavailable` (`TEMPORARILY_UNAVAILABLE`), không treo vô hạn, DB sạch |
| **TC06** | Khởi động lại Pitch Service | Bật lại `pitch-1` và `pitch-2`, chờ ~20s | Tự đăng ký lại trên Eureka `UP (2)`, đặt sân hoạt động trở lại bình thường (`201 Created`) |
