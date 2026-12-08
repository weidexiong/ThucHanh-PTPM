# THIẾT KẾ KIẾN TRÚC MICROSERVICES — PITCHOS (TH7)

## 1. Kiến trúc TRƯỚC (TH6 — URL cố định) vs. SAU (TH7 — Service Registry & Discovery)

### Trước TH7 (Cấu hình URL/Port cố định)
```text
Booking Service (:8083) ──► http://localhost:8082 (Pitch Service - 1 instance)
                        ──► http://localhost:8085 (Payment Service - 1 instance)
```
Hạn chế: đổi cổng hoặc thêm instance phải sửa cấu hình thủ công trên Consumer; 1 instance Pitch chết là cả hệ thống ngưng đặt sân.

### Sau TH7 (Service Discovery + LoadBalancer + 2 Instance Pitch)
```text
Client / Postman
       │
       ▼
Booking Service (:8083) [Service ID: th2-booking-service-springboot]
  ├── @LoadBalanced http://th2-pitch-service ──► Pitch Instance 1 (:8082, pitch-1)
  │                                          ──► Pitch Instance 2 (:8086, pitch-2)  (Chung pitchos_th4_pitch_db)
  └── @LoadBalanced http://th2-payment-service ─► Payment Service (:8085)
       ▲
       │  Đăng ký & Heartbeat (10s/lần)
       ▼
Service Registry (Eureka Server :8761)  ◄── Auth Service (:8081)
```

## 2. Bảng mô tả 5 dịch vụ trong kiến trúc Microservices PitchOS
| Service ID | Cổng | Trách nhiệm nghiệp vụ | API chính | Dữ liệu sở hữu | Consumer | Provider sử dụng |
|---|:---:|---|---|---|---|---|
| `th2-service-registry` | `8761` | Quản lý danh bạ & heartbeat các instance (không xử lý nghiệp vụ) | `/eureka/`, Dashboard `/` | Registry (in-memory) | Toàn bộ Microservices | — |
| `th2-auth-service` | `8081` | Xác thực BCrypt, phát hành JWT HS256 | `/api/v1/auth/login`, `/register`, `/me` | `pitchos_th5_auth_db` | Client | — |
| `th2-pitch-service` | `8082`, `8086` (**2 inst**) | Quản lý danh mục sân, giá, trạng thái, Search/Filter/Sort/Page | `/api/v1/pitches/**`, `/api/v2/pitches/**`, `/api/v1/instance-info` | `pitchos_th4_pitch_db` *(dùng chung 2 instance)* | `th2-booking-service-springboot`, Client | — |
| `th2-payment-service` | `8085` | Thanh toán mô phỏng (`MOCK`/`VNPAY`/`FAIL`) | `/api/v1/payments/**` | In-memory payment store | `th2-booking-service-springboot` | — |
| `th2-booking-service-springboot` | `8083` | Đặt sân, chống trùng, Idempotency, điều phối thanh toán & bù trừ | `/api/v1/bookings/**`, `/api/v1/bookings/pitch-instance` | `pitchos_th4_booking_db` | Client | `th2-pitch-service`, `th2-payment-service` |
