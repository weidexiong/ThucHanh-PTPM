# THIẾT KẾ DỮ LIỆU VÀ KẾT NỐI DỊCH VỤ — HỆ THỐNG PITCHOS (TH4)
## PHẦN B: ÁP DỤNG MÔ HÌNH DATABASE-PER-SERVICE VÀO BÀI TẬP LỚN

---

## 1. DANH SÁCH SERVICE TRONG HỆ THỐNG PITCHOS

| STT | Tên Service | Cổng | Vai trò | Trách nhiệm chính |
|:---:|---|:---:|---|---|
| 1 | `pitchos-auth-service` | `8081` | Provider (Auth) | Quản lý tài khoản (`user`, `chusan`, `admin`), đăng ký, đăng nhập, phát hành JWT |
| 2 | `pitchos-pitch-service` (`th2/pitch-service`) | `8082` | **Provider** | Quản lý danh mục sân bóng, đơn giá theo giờ, trạng thái `hoat_dong` / `bao_tri`, Search/Filter/Sort/Pagination |
| 3 | `pitchos-booking-service` (`th2/booking-service-springboot`) | `8083` | **Consumer** | Tiếp nhận đơn đặt sân, kiểm tra trùng lịch, gọi REST sang Pitch Service lấy giá & trạng thái, tính tiền, lưu lịch sử giao dịch |
| 4 | `notification-service` (`th2/messaging-demo`) | Async | Consumer (RabbitMQ) | Lắng nghe sự kiện `BookingCreated` để gửi thông báo bất đồng bộ |

---

## 2. DATABASE CỦA TỪNG SERVICE (DATABASE-PER-SERVICE)

| Service | Tên Database (TH4 / Đề tài chính) | Cổng MySQL (TH4) | Nguyên tắc cô lập |
|---|---|:---:|---|
| Auth Service | `pitchos_user_db` | `3307` | Chỉ Auth Service có quyền đọc/ghi |
| Pitch Service | `pitchos_th4_pitch_db` (`pitchos_pitch_db`) | `3318` | Chỉ Pitch Service có quyền đọc/ghi |
| Booking Service | `pitchos_th4_booking_db` (`pitchos_booking_db`) | `3319` | Chỉ Booking Service có quyền đọc/ghi; **tuyệt đối không kết nối tới Pitch DB** |

---

## 3. THIẾT KẾ ENTITY CỦA TỪNG SERVICE

### 3.1. `Pitch` (Bảng `pitches` — sở hữu bởi Pitch Service)
| Thuộc tính | Cột DB | Kiểu dữ liệu | Khóa / Ràng buộc | Bắt buộc |
|---|---|---|---|:-:|
| `id` | `id` | `BIGINT` | `PK`, `AUTO_INCREMENT` | Có |
| `name` | `name` | `VARCHAR(150)` | `NOT NULL`, độ dài 3–150, không trùng | Có |
| `pitchType` | `pitch_type` | `VARCHAR(20)` | `san_5` / `san_7` / `san_10` | Có |
| `pricePerHour` | `price_per_hour` | `DECIMAL(12,2)` | `50,000` – `10,000,000` | Có |
| `address` | `address` | `VARCHAR(255)` | Độ dài 5–255 | Có |
| `status` | `status` | `VARCHAR(20)` | `hoat_dong` / `bao_tri` | Có |
| `contactPhone` | `contact_phone` | `VARCHAR(15)` | Regex `^0\d{9}$` (10 chữ số) | Không |
| `createdAt`, `updatedAt` | `created_at`, `updated_at` | `DATETIME` | Tự sinh qua `@PrePersist` / `@PreUpdate` | Tự động |

### 3.2. `BookingEntity` & `BookingAuditLog` (Bảng `bookings`, `booking_audit_logs` — sở hữu bởi Booking Service)
| Thuộc tính (`BookingEntity`) | Cột DB | Kiểu dữ liệu | Khóa / Ràng buộc | Bắt buộc |
|---|---|---|---|:-:|
| `id` | `id` | `BIGINT` | `PK`, `AUTO_INCREMENT` | Có |
| `userId` | `user_id` | `BIGINT` | **Logical ID** (từ Auth Service, không FK vật lý) | Có |
| `pitchId` | `pitch_id` | `BIGINT` | **Logical ID** (từ Pitch Service, **không FK vật lý**) | Có |
| `pitchName` | `pitch_name` | `VARCHAR(150)` | Snapshot tên sân tại thời điểm đặt | Không |
| `startTime`, `endTime` | `start_time`, `end_time` | `DATETIME` | `endTime > startTime`, không trùng khung giờ | Có |
| `totalPrice` | `total_price` | `DECIMAL(12,2)` | `> 0`, tính từ `pricePerHour` của Pitch Service | Có |
| `status` | `status` | `VARCHAR(20)` | `cho_duyet` / `da_duyet` / `tu_choi` | Có |
| `createdAt` | `created_at` | `DATETIME` | Tự sinh qua `@PrePersist` | Tự động |

---

## 4. QUYỀN SỞ HỮU DỮ LIỆU & GIẢI THÍCH CÂU HỎI BẮT BUỘC

| Dữ liệu | Service sở hữu | Database | Cách service khác truy cập |
|---|---|---|---|
| Tài khoản `users` | Auth Service | `pitchos_user_db` | Qua JWT / API của Auth Service |
| Danh mục sân `pitches` | Pitch Service | `pitchos_th4_pitch_db` | Qua REST API `GET /api/v1/pitches/{id}` |
| Đơn đặt sân `bookings` & `booking_audit_logs` | Booking Service | `pitchos_th4_booking_db` | Qua REST API `GET /api/v1/bookings` |

> **Trả lời câu hỏi bắt buộc (Bài 1):** `pitch_id` trong bảng `bookings` **KHÔNG phải Foreign Key vật lý** trỏ sang bảng `pitches`, vì hai bảng nằm trên hai Database độc lập của hai microservice khác nhau. Booking Service chỉ lưu `pitch_id` dạng Logical ID (`BIGINT`) và xác minh sự tồn tại, trạng thái `hoat_dong` cùng đơn giá thông qua REST API của Pitch Service.

---

## 5. API CỦA TỪNG SERVICE

- **Pitch Service (`:8082`):**
  - `GET /api/v1/pitches?name=&pitchType=&status=&minPrice=&maxPrice=&sort=&page=&size=`
  - `GET /api/v1/pitches/{id}` · `POST /api/v1/pitches` · `PUT /api/v1/pitches/{id}` · `PATCH /api/v1/pitches/{id}` · `DELETE /api/v1/pitches/{id}`
  - `GET /api/v2/pitches`, `GET /api/v2/pitches/{id}` (Versioning + HATEOAS)
- **Booking Service (`:8083`):**
  - `POST /api/v1/bookings` (hỗ trợ `?delayMs=` và `?simulateRollback=true`)
  - `GET /api/v1/bookings?userId=&pitchId=&status=&date=` · `GET /api/v1/bookings/{id}` · `PATCH /api/v1/bookings/{id}`
  - `GET /api/v1/pitches/{pitchId}/bookings` (Nested Resource)

---

## 6. SERVICE-TO-SERVICE COMMUNICATION (`Booking → Pitch`)

- **Request:** `GET http://localhost:8082/api/v1/pitches/{pitchId}` (qua Spring `RestClient`, URL đọc từ `pitch.service.url`, timeout `connect=2s`, `read=3s`, retry tối đa `3` lần cho lỗi kết nối).
- **Response thành công (`200 OK`):** JSON chứa `id`, `name`, `pricePerHour`, `status`.
- **Trường hợp lỗi:** `404` (sân không tồn tại → không tạo đơn), `400` (sân `bao_tri`), `503` (Pitch Service tắt → Fallback `TEMPORARILY_UNAVAILABLE`), `504` (quá timeout 3s).

---

## 7. SEQUENCE DIAGRAM (LUỒNG ĐẶT SÂN END-TO-END)

```mermaid
sequenceDiagram
    actor Client as Client (Postman)
    participant Booking as Booking Service (:8083)
    participant Pitch as Pitch Service (:8082)
    participant PitchDB as pitchos_th4_pitch_db
    participant BookingDB as pitchos_th4_booking_db

    Client->>Booking: POST /api/v1/bookings {userId, pitchId, startTime, endTime}
    Booking->>Pitch: GET /api/v1/pitches/{pitchId} (RestClient)
    Pitch->>PitchDB: SELECT * FROM pitches WHERE id = ?
    PitchDB-->>Pitch: Pitch row (pricePerHour=300000, status=hoat_dong)
    Pitch-->>Booking: 200 OK (Pitch JSON)
    Note over Booking,BookingDB: Bat dau @Transactional (local Booking DB)
    Booking->>BookingDB: SELECT COUNT(*) overlapping bookings
    Booking->>BookingDB: INSERT INTO bookings (...)
    Booking->>BookingDB: INSERT INTO booking_audit_logs (...)
    BookingDB-->>Booking: COMMIT (hoac ROLLBACK neu loi)
    Booking-->>Client: 201 Created + Location + Booking JSON
```

---

## 8. DATABASE DIAGRAM (TÁCH RỜI DATABASE-PER-SERVICE)

```mermaid
erDiagram
    PITCHES {
        BIGINT id PK
        VARCHAR name
        VARCHAR pitch_type
        DECIMAL price_per_hour
        VARCHAR address
        VARCHAR status
        VARCHAR contact_phone
        DATETIME created_at
        DATETIME updated_at
    }

    BOOKINGS {
        BIGINT id PK
        BIGINT user_id "Logical ID (Auth DB)"
        BIGINT pitch_id "Logical ID (Pitch DB - NO FK)"
        VARCHAR pitch_name
        DATETIME start_time
        DATETIME end_time
        DECIMAL total_price
        VARCHAR status
        DATETIME created_at
    }

    BOOKING_AUDIT_LOGS {
        BIGINT id PK
        BIGINT booking_id "Cung Booking DB"
        VARCHAR action
        VARCHAR detail
        DATETIME created_at
    }

    BOOKINGS ||--o{ BOOKING_AUDIT_LOGS : "local DB relation"
```

---

## 9. NGHIỆP VỤ END-TO-END

```text
Client (Postman)
  ↓  POST /api/v1/bookings { userId: 3, pitchId: 1, startTime, endTime }
Booking Service (:8083)
  ↓  GET /api/v1/pitches/1  (REST API — không truy cập Pitch DB)
Pitch Service (:8082)
  ↓  PitchRepository.findById(1)  (JPA / Hibernate SQL)
pitchos_th4_pitch_db (MySQL :3318)
  ↓  Trả bản ghi sân số 1 (300,000 VND/giờ, hoat_dong)
Pitch Service (:8082)
  ↓  200 OK JSON
Booking Service (:8083)
  ↓  @Transactional: kiểm trùng lịch → INSERT bookings + INSERT booking_audit_logs
pitchos_th4_booking_db (MySQL :3319)
  ↓  COMMIT thành công
Client (Postman)  ◄── 201 Created { id, totalPrice: 450000.00, status: "cho_duyet" }
```

---

## 10. CÁC TÌNH HUỐNG LỖI & CƠ CHẾ XỬ LÝ

| Tình huống | HTTP Status | Cách xử lý & Lưu ý kiến trúc |
|---|:---:|---|
| Dữ liệu đầu vào sai (`endTime <= startTime`, thiếu trường) | `400 Bad Request` | Bean Validation + `GlobalExceptionHandler` |
| Sân đang bảo trì (`status = bao_tri`) hoặc trùng khung giờ | `400 Bad Request` | Kiểm tra trước khi `INSERT`, DB sạch |
| Sân không tồn tại (`pitchId = 9999`) | `404 Not Found` | Bắt `HttpClientErrorException.NotFound`, không tạo Booking |
| Pitch Service bị tắt (`Connection refused`) | `503 Service Unavailable` | Retry 3 lần rồi trả Fallback JSON có kiểm soát, không lộ stack trace |
| Pitch Service phản hồi quá 3 giây | `504 Gateway Timeout` | `SimpleClientHttpRequestFactory` cắt timeout |
| Lỗi xảy ra sau khi đã `save(booking)` (`?simulateRollback=true`) | `500 Internal Server Error` | `@Transactional` **rollback toàn bộ** cả `bookings` và `booking_audit_logs` (0 dòng rác). *Lưu ý: `@Transactional` chỉ bảo vệ giao dịch cục bộ trong `Booking DB`, không tạo distributed transaction xuyên qua REST call.* |
