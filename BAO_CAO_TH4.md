# BÁO CÁO BUỔI THỰC HÀNH 4 — QUẢN LÝ DỮ LIỆU VÀ KẾT NỐI DỊCH VỤ
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

> 📌 **Tài liệu liên quan (Phần B — Bài tập lớn):** [data-and-service-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/data-and-service-design.md)  
> 📌 **Mã nguồn thực hành:** `th2/pitch-service/` (Provider :8082), `th2/booking-service-springboot/` (Consumer :8083), `th2/database/docker-compose.db.yml`

---

## BÀI 1 — THIẾT KẾ DỮ LIỆU CHO SERVICE (DATABASE-PER-SERVICE)

### 1. Bảng dữ liệu của từng Service
- **Pitch Service (`pitchos_th4_pitch_db`, cổng MySQL `3318`):**
  - Bảng `pitches`: `id (PK)`, `name`, `pitch_type (san_5/san_7/san_10)`, `price_per_hour`, `address`, `status (hoat_dong/bao_tri)`, `contact_phone`, `created_at`, `updated_at`.
- **Booking Service (`pitchos_th4_booking_db`, cổng MySQL `3319`):**
  - Bảng `bookings`: `id (PK)`, `user_id`, `pitch_id`, `pitch_name`, `start_time`, `end_time`, `total_price`, `status (cho_duyet/da_duyet/tu_choi)`, `created_at`.
  - Bảng `booking_audit_logs`: `id (PK)`, `booking_id`, `action`, `detail`, `created_at` (dùng minh họa `@Transactional` nhiều thao tác ghi trong cùng 1 local DB).

### 2. Trả lời câu hỏi bắt buộc
- **Câu hỏi:** `pitch_id` trong bảng `bookings` có phải là Foreign Key vật lý tới bảng `pitches` hay không?
- **Trả lời:** **KHÔNG.** Theo nguyên tắc **Database-per-Service**, `pitches` và `bookings` nằm trên hai CSDL tách biệt do hai service độc lập quản lý. `bookings` chỉ lưu `pitch_id` dưới dạng **Logical ID (`BIGINT`)** và kiểm tra sự tồn tại/đơn giá/trạng thái của sân thông qua REST API `GET /api/v1/pitches/{id}` của Pitch Service.

### 3. Kiến trúc dữ liệu & kết nối dịch vụ
```text
Pitch Service (:8082) ──► JPA/Hibernate ──► pitchos_th4_pitch_db (pitches)
       ▲
       │ HTTP GET /api/v1/pitches/{id} (REST API)
       │
Booking Service (:8083) ──► JPA/Hibernate ──► pitchos_th4_booking_db (bookings, booking_audit_logs)
```

---

## BÀI 2 — KẾT NỐI SPRING BOOT VỚI DATABASE

1. **Cấu hình kết nối MySQL độc lập cho 2 service:**
   - `th2/pitch-service/src/main/resources/application.properties`: kết nối `jdbc:mysql://localhost:3318/pitchos_th4_pitch_db`, `spring.jpa.hibernate.ddl-auto=update`, `spring.jpa.show-sql=true`.
   - `th2/booking-service-springboot/src/main/resources/application.properties`: kết nối `jdbc:mysql://localhost:3319/pitchos_th4_booking_db`, `spring.jpa.hibernate.ddl-auto=update`, `spring.jpa.show-sql=true`.
   - Bổ sung profile `h2` (`application-h2.properties`, H2 MySQL-mode) để chạy kiểm thử nhanh `mvn test` không phụ thuộc môi trường cài đặt.
2. **Chuyển đổi Entity JPA:**
   - `Pitch` (`@Entity @Table(name = "pitches")`) và `BookingEntity` (`@Entity @Table(name = "bookings")`) với `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)` và `@PrePersist`/`@PreUpdate`.
3. **Lệnh kiểm chứng dữ liệu thật trong MySQL sau khi gọi API `POST`:**
   ```sql
   SELECT id, name, pitch_type, price_per_hour, status FROM pitchos_th4_pitch_db.pitches;
   SELECT id, user_id, pitch_id, total_price, status, created_at FROM pitchos_th4_booking_db.bookings;
   ```

---

## BÀI 3 — PERSISTENCE LAYER VỚI SPRING DATA JPA

Luồng phân tầng chặt chẽ (Controller tuyệt đối không gọi trực tiếp Repository/DB):
```text
PitchController ──► PitchStoreService ──► PitchRepository (JpaRepository + JpaSpecificationExecutor) ──► Hibernate SQL ──► Database
BookingController ──► BookingWorkflowService ──► BookingRepository / BookingAuditLogRepository ──► Hibernate SQL ──► Database
```

- **Derived Query Methods & JPQL đã triển khai:**
  - `PitchRepository`: `findByNameContainingIgnoreCase(String name)`, `findByPitchTypeIgnoreCase(String pitchType, Pageable pageable)`, `findByStatusIgnoreCase(String status, Pageable pageable)`, `existsByNameIgnoreCase(String name)`.
  - `BookingRepository`: `@Query` JPQL `countOverlappingBookings(pitchId, startTime, endTime)` chống đặt trùng khung giờ, `findByPitchIdOrderByIdAsc(Long pitchId)`.
- **Pagination & Sorting bằng `Page<Pitch>` + `Pageable`:**
  - `GET /api/v1/pitches?pitchType=san_5&status=hoat_dong&sort=pricePerHour,asc&page=0&size=2` sinh câu lệnh SQL có `WHERE ... ORDER BY price_per_hour ASC LIMIT ? OFFSET ?` (đã xác minh qua `PitchControllerTest` — **5/5 PASS**).

---

## BÀI 4 — TRANSACTION (`@Transactional`) VÀ ROLLBACK

### 1. Thiết kế nghiệp vụ trong `BookingWorkflowService`
Khi đặt sân (`POST /api/v1/bookings`):
1. Gọi REST `GET /api/v1/pitches/{pitchId}` sang Pitch Service lấy giá & kiểm tra `status == hoat_dong`.
2. Vào phương thức `@Transactional` trên `Booking DB`:
   - Kiểm tra trùng khung giờ (`countOverlappingBookings`).
   - Lưu đơn vào bảng `bookings` (`bookingRepository.save(...)`).
   - Lưu nhật ký vào bảng `booking_audit_logs` (`auditLogRepository.save(...)`).

> ⚠️ **Lưu ý kiến trúc quan trọng:** `@Transactional` chỉ đảm bảo tính toàn vẹn (ACID / Rollback) cho các thao tác dữ liệu trong **cùng một local database transaction** (`Booking DB`), **KHÔNG biến lời gọi REST giữa Booking Service và Pitch Service thành distributed transaction**.

### 2. Kiểm chứng Rollback thực tế (`BookingTransactionTest` — 2/2 PASS)
- **Test 1 (Thành công — `simulateRollback=false`):** Hibernate thực thi `INSERT INTO bookings` và `INSERT INTO booking_audit_logs` → `COMMIT` → cả 2 bảng có đúng `1` dòng.
- **Test 2 (Giả lập lỗi sau khi đã `save(booking)` — `simulateRollback=true`):** Hệ thống ném `IllegalStateException` ngay sau lệnh `INSERT INTO bookings (id=2)` → Spring tự động **ROLLBACK** toàn bộ giao dịch → kiểm tra lại `SELECT COUNT(*)` trên cả `bookings` và `booking_audit_logs` đều trả về **`0` dòng**.

---

## BÀI 5 — KẾT NỐI HAI SERVICE & CHỨNG MINH 5 ĐIỀU CUỐI BUỔI

### 1. Kết quả kiểm thử tích hợp (`Booking → Pitch`)
| Kịch bản | Input / Trạng thái | HTTP Status | Kết quả |
|---|---|:---:|---|
| **Test A — Sân tồn tại** | `pitchId = 1` (`hoat_dong`, `300,000`/h, 1.5h) | `201 Created` | Tính `totalPrice = 450000.00`, lưu vào `bookings` & `booking_audit_logs` |
| **Test B — Sân không tồn tại** | `pitchId = 999999` | `404 Not Found` | Trả JSON chuẩn `PITCH_NOT_FOUND`, không tạo đơn trong `Booking DB` |
| **Test C — Pitch Service tắt** | Dừng `th2/pitch-service` | `503 Service Unavailable` | Retry 3 lần, trả JSON có kiểm soát `TEMPORARILY_UNAVAILABLE`, không lộ stack trace |

### 2. Checklist chứng minh 5 yêu cầu tổng hợp cuối buổi
1. ✔ **Pitch được lấy từ Database:** `PitchController` → `PitchStoreService` → `PitchRepository` → `pitchos_th4_pitch_db`.
2. ✔ **Booking được lưu vào Database:** `BookingController` → `BookingWorkflowService` (`@Transactional`) → `BookingRepository` → `pitchos_th4_booking_db`.
3. ✔ **Booking Service KHÔNG truy cập trực tiếp Pitch DB:** `BookingRepository` chỉ kết nối `pitchos_th4_booking_db`, hoàn toàn không chứa entity/datasource của Pitch.
4. ✔ **Giao tiếp qua REST API:** Booking Service gọi `GET /api/v1/pitches/{id}` qua Spring `RestClient` đọc cấu hình `pitch.service.url`.
5. ✔ **Xử lý lỗi đầy đủ:** Đã có chuẩn Error Response cho `400`, `404`, `409`, `502`, `503`, `504` và Rollback `@Transactional`.
