# BUỔI THỰC HÀNH 2 — GIAO TIẾP GIỮA CÁC DỊCH VỤ (PITCHOS)

Thư mục `th2/` tách riêng toàn bộ mã nguồn thực hành **Buổi 2: Service-to-Service Communication** theo đúng đề tài **PitchOS — Hệ thống Đặt sân bóng trực tuyến** (không chỉnh sửa bất kỳ file nào của dự án chính bên ngoài).

---

## 1. Cấu trúc thư mục `th2/`

```text
th2/
├── pitch-service/               # Provider (Spring Boot 3.2.5, cổng 8082, in-memory CRUD sân bóng + ?delayMs=)
├── booking-service-springboot/  # Consumer 1 (Spring Boot 3.2.5, cổng 8083, Spring RestClient + Timeout 3s + Retry 3x + Fallback)
├── booking-service-express/     # Consumer 2 (Node.js + Express, cổng 8084, gọi Spring Boot pitch-service qua HTTP/REST)
├── messaging-demo/              # Bài 4.3 — Giao tiếp bất đồng bộ qua RabbitMQ (BookingCreated -> Notification Service)
├── postman/
│   └── TH2_PitchOS_Collection.json
├── BAO_CAO_TH2.md               # Bài 1 (sơ đồ), Bài 3 (bảng so sánh 2 framework), Bài 4 (Sync vs Async), Exit Ticket 5 câu
└── README.md
```

---

## 2. Hướng dẫn khởi chạy từng phần

### Bước 1 — Chạy Provider `pitch-service` (Spring Boot, cổng `8082`)
```powershell
cd th2\pitch-service
mvn spring-boot:run
```
Kiểm tra danh sách 4 sân bóng mẫu PitchOS:
```powershell
curl.exe http://localhost:8082/api/v1/pitches
```

### Bước 2 — Chạy Consumer 1 `booking-service-springboot` (Bài 2, 4, 5 — cổng `8083`)
Mở terminal thứ 2:
```powershell
cd th2\booking-service-springboot
mvn spring-boot:run
```
Thử đặt sân thành công (`201 Created`):
```powershell
curl.exe -X POST http://localhost:8083/api/v1/bookings -H "Content-Type: application/json" -d "{\"userId\":3,\"pitchId\":1,\"startTime\":\"2026-10-27T18:00:00\",\"endTime\":\"2026-10-27T19:30:00\"}"
```

### Bước 3 — Chạy Consumer 2 `booking-service-express` (Bài 3 — Node.js + Express, cổng `8084`)
Mở terminal thứ 3:
```powershell
cd th2\booking-service-express
npm install
npm start
```
Gửi cùng một payload JSON sang Express (Express tự gọi sang Spring Boot `pitch-service` ở cổng `8082`):
```powershell
curl.exe -X POST http://localhost:8084/api/v1/bookings -H "Content-Type: application/json" -d "{\"userId\":3,\"pitchId\":2,\"startTime\":\"2026-10-28T18:00:00\",\"endTime\":\"2026-10-28T20:00:00\"}"
```

---

## 3. Kịch bản demo Bài 4 (Xử lý lỗi, Timeout, Bất đồng bộ) & Bài 5

| Kịch bản | Thao tác test | Kết quả mong đợi |
|---|---|---|
| **4.1a — Sân tồn tại** | `POST /api/v1/bookings` với `pitchId = 1` | `201 Created`, `totalPrice = 450000.00` (1.5h × 300k) |
| **4.1b — Sân không tồn tại** | `POST /api/v1/bookings` với `pitchId = 9999` | `404 Not Found` (`PITCH_NOT_FOUND`), không tạo đơn |
| **4.1c — Sân đang bảo trì** | `POST /api/v1/bookings` với `pitchId = 4` | `400 Bad Request` (`PITCH_MAINTENANCE`), không tạo đơn |
| **4.1d — Pitch Service tắt + Retry 3x + Fallback** | Tắt terminal `pitch-service`, gọi `POST /api/v1/bookings` | Log thử lại `1/3 → 2/3 → 3/3`, trả `503` + `status: "TEMPORARILY_UNAVAILABLE"` |
| **4.2 — Timeout (3 giây)** | Bật `pitch-service`, gọi `POST http://localhost:8083/api/v1/bookings?delayMs=5000` (hoặc `:8084`) | Sau đúng 3s ngắt kết nối và trả **`504 Gateway Timeout`** |
| **5.1 — Đọc URL từ config** | Đổi biến `PITCH_SERVICE_URL` hoặc `pitch.service.url` trong `application.properties` | Không hard-code URL trong code Java/JS |

### Bước 4 — Demo RabbitMQ (Bài 4.3 — Giao tiếp bất đồng bộ)
```powershell
cd th2\messaging-demo
docker compose -f docker-compose.rabbitmq.yml up -d
npm install

# Terminal A — Notification Service (Consumer lắng nghe queue)
npm run consumer

# Terminal B — Booking Service (Producer gửi sự kiện BookingCreated)
npm run producer
```
Truy cập giao diện quản trị RabbitMQ tại `http://localhost:15672` (tài khoản `guest` / `guest`).

---

## 4. Phần nâng cấp Buổi thực hành 3 (RESTful API nâng cao)

Xem báo cáo phân tích đầy đủ tại [BAO_CAO_TH3.md](file:///c:/Users/viduc/Downloads/PTPM/th2/BAO_CAO_TH3.md) và import Postman [TH3_PitchOS_Advanced_REST_Collection.json](file:///c:/Users/viduc/Downloads/PTPM/th2/postman/TH3_PitchOS_Advanced_REST_Collection.json).

- **Swagger UI (OpenAPI):**
  - Pitch Service: `http://localhost:8082/swagger-ui.html`
  - Booking Service: `http://localhost:8083/swagger-ui.html`
- **Search + Filter + Sort + Pagination:**
  ```powershell
  curl.exe "http://localhost:8082/api/v1/pitches?name=San&pitchType=san_5&status=hoat_dong&sort=pricePerHour,asc&page=0&size=5"
  ```
- **PATCH cập nhật một phần:**
  ```powershell
  curl.exe -X PATCH http://localhost:8082/api/v1/pitches/1 -H "Content-Type: application/json" -d "{\"pricePerHour\":310000.00}"
  ```
- **API Versioning v2 + HATEOAS (`_links`):**
  ```powershell
  curl.exe http://localhost:8082/api/v2/pitches/1
  ```
- **Nested Resource (Challenge 1) & Filter Bookings (Challenge 2):**
  ```powershell
  curl.exe "http://localhost:8083/api/v1/pitches/1/bookings"
  curl.exe "http://localhost:8083/api/v1/bookings?status=cho_duyet&date=2026-10-27"
  ```

---

## 5. Phần nâng cấp Buổi thực hành 4 (Spring Data JPA, Database-per-Service & `@Transactional`)

Xem tài liệu thiết kế đầy đủ 10 mục cho Bài tập lớn tại [data-and-service-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/data-and-service-design.md).

### Cách chạy 1 — Dùng 2 MySQL độc lập qua Docker (`3318` & `3319`):
```powershell
docker compose -f th2\database\docker-compose.db.yml up -d
# Terminal 1:
cd th2\pitch-service; mvn spring-boot:run
# Terminal 2:
cd th2\booking-service-springboot; mvn spring-boot:run
```
Kiểm chứng dữ liệu thực trong 2 MySQL tách biệt:
```powershell
docker exec -e MYSQL_PWD=123456 pitchos-th4-mysql-pitch mysql -uroot -e "SELECT id, name, price_per_hour, status FROM pitchos_th4_pitch_db.pitches;"
docker exec -e MYSQL_PWD=123456 pitchos-th4-mysql-booking mysql -uroot -e "SELECT id, user_id, pitch_id, total_price, status FROM pitchos_th4_booking_db.bookings;"
```

### Cách chạy 2 — Chạy nhanh không cần MySQL (profile `h2` MySQL-mode):
```powershell
cd th2\pitch-service; mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
cd th2\booking-service-springboot; mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

### Demo `@Transactional` Rollback (Bài 4 Bước 3):
Gửi `POST http://localhost:8083/api/v1/bookings?simulateRollback=true` → hệ thống giả lập lỗi ngay sau khi `save(booking)` → kiểm tra lại bảng `bookings` thấy **0 dòng mới** (đã rollback hoàn toàn).
