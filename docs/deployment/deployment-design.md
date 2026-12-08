# THIẾT KẾ TRIỂN KHAI HỆ THỐNG PITCHOS BẰNG DOCKER COMPOSE (TH8)

## 1. Sơ đồ kiến trúc triển khai (9 Container trên mạng `pitchos-th2-network`)
```mermaid
flowchart TB
    Client["Client / Postman"]
    Eureka["th2-service-registry (:8761)<br/>Eureka Server"]
    Auth["th2-auth-service (:8081)"]
    Pitch1["th2-pitch-service-1 (:8082)<br/>INSTANCE_ID=pitch-1"]
    Pitch2["th2-pitch-service-2 (:8086 -> 8082)<br/>INSTANCE_ID=pitch-2"]
    Payment["th2-payment-service (:8085)"]
    Booking["th2-booking-service (:8083)<br/>Consumer + @LoadBalanced"]

    DbAuth[("mysql-th2-auth (:3317)<br/>vol: th2_mysql_auth_data")]
    DbPitch[("mysql-th2-pitch (:3318)<br/>vol: th2_mysql_pitch_data")]
    DbBooking[("mysql-th2-booking (:3319)<br/>vol: th2_mysql_booking_data")]

    Client --> Auth
    Client --> Booking
    Client --> Pitch1
    Booking -->|Service ID: th2-pitch-service| Pitch1
    Booking -->|Service ID: th2-pitch-service| Pitch2
    Booking -->|Service ID: th2-payment-service| Payment
    Auth --> DbAuth
    Pitch1 --> DbPitch
    Pitch2 --> DbPitch
    Booking --> DbBooking
    Auth -.->|Heartbeat| Eureka
    Pitch1 -.->|Heartbeat| Eureka
    Pitch2 -.->|Heartbeat| Eureka
    Payment -.->|Heartbeat| Eureka
    Booking -.->|Discovery| Eureka
```

## 2. Bảng chi tiết 9 Container & Chính sách triển khai
| Service (Compose) | Responsibility | Database / Volume | Consumer | Provider | Số instance |
|---|---|---|---|---|:---:|
| `th2-service-registry` | Service Registry (Eureka) | — | Toàn bộ microservices | — | 1 |
| `th2-auth-service` | Xác thực BCrypt & cấp JWT | `mysql-th2-auth` (`th2_mysql_auth_data`) | Client | — | 1 |
| `th2-pitch-service-1` & `-2` | Quản lý sân, giá, tìm kiếm/phân trang | `mysql-th2-pitch` (`th2_mysql_pitch_data`) — **dùng chung** | `th2-booking-service`, Client | — | **2** |
| `th2-payment-service` | Thanh toán mô phỏng (`MOCK`/`FAIL`) | In-memory | `th2-booking-service` | — | 1 |
| `th2-booking-service` | Đặt sân, Idempotency, điều phối thanh toán | `mysql-th2-booking` (`th2_mysql_booking_data`) | Client | `th2-pitch-service`, `th2-payment-service` | 1 |

## 3. Kỹ thuật tối ưu & Bảo mật triển khai
- **Dockerfile Multi-stage + Non-root:** Tách giai đoạn build (`maven:3.9.9-eclipse-temurin-17`) khỏi giai đoạn chạy (`eclipse-temurin:17-jre-alpine`), chạy bằng `USER appuser` để tăng bảo mật.
- **Không dùng `localhost` giữa các container:** Toàn bộ giao tiếp nội bộ dùng Docker DNS (`http://th2-service-registry:8761/eureka/`, `MYSQL_HOST=mysql-th2-pitch`, ...).
- **Quản lý biến môi trường:** Mẫu tại `th2/.env.example`, file `.env` thật được đưa vào `th2/.gitignore`, tuyệt đối không đóng gói mật khẩu vào Docker image.
- **Thứ tự khởi động an toàn:** Dùng `depends_on` kết hợp `condition: service_healthy` (MySQL check bằng `mysqladmin ping`, Java service check bằng `wget /actuator/health | grep UP`), riêng `th2-pitch-service-2` chờ `th2-pitch-service-1` healthy để tránh xung đột seed dữ liệu lần đầu.
