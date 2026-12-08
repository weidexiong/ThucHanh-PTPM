# PHÂN TÍCH SỰ CỐ & 3 CẤP ĐỘ TRẠNG THÁI VẬN HÀNH (TH8)

## 1. Phân biệt 3 cấp độ trạng thái hệ thống
| Cấp độ | Công cụ kiểm tra | Ý nghĩa thực tế trên PitchOS |
|---|---|---|
| **1. Container Status** | `docker compose ps` | Tiến trình container đang chạy (`Up`), **không đảm bảo** Spring Boot đã khởi động xong hay kết nối được MySQL |
| **2. Application Health** | `GET /actuator/health` | Ứng dụng Spring Boot và kết nối nội bộ (Datasource HikariCP) báo `UP` |
| **3. Business Availability** | Gọi `POST /api/v1/bookings` + `/pay` | Nghiệp vụ đặt sân end-to-end thực sự thành công. Ví dụ `th2-booking-service` đang `UP`, nhưng cả 2 `th2-pitch-service` đều dừng → **Business Availability = KHÔNG khả dụng** |

## 2. Phân tích 3 sự cố thực tế thường gặp khi triển khai Docker
| Sự cố | Nguyên nhân gốc | Ảnh hưởng nghiệp vụ | Cách phòng ngừa / Khắc phục |
|---|---|---|---|
| **1. Service không đăng ký được Eureka trong Docker** | Dùng `http://localhost:8761/eureka/` trong container (`localhost` trỏ về chính container đó) | Booking không tìm thấy Pitch/Payment → `503` | Truyền `EUREKA_URL=http://th2-service-registry:8761/eureka/` qua mạng `pitchos-th2-network` |
| **2. Dừng cả 2 instance Pitch Service** | Mất hoàn toàn Provider hoặc lỗi `mysql-th2-pitch` | Booking không lấy được giá & trạng thái sân | Timeout `2s`/`3s`, Retry 3 lần, trả `503 TEMPORARILY_UNAVAILABLE`, giữ DB sạch; chạy 2 instance + `restart: unless-stopped` |
| **3. Dừng `th2-payment-service` giữa lúc thanh toán** | Container Payment bị dừng hoặc mạng gián đoạn | Không nhận được xác nhận thanh toán | Booking **tuyệt đối không xác nhận `da_duyet`**, tự chuyển `tu_choi` giải phóng khung giờ |
