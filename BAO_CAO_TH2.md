# BÁO CÁO BUỔI THỰC HÀNH 2 — GIAO TIẾP GIỮA CÁC DỊCH VỤ
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

---

## BÀI 1 — KHẢO SÁT GIAO TIẾP GIỮA CÁC SERVICE TRÊN PITCHOS

### 1. Xác định các service trong hệ thống PitchOS
- **Auth & User Service:** Quản lý tài khoản khách hàng (`user`), chủ sân (`chusan`), quản trị viên (`admin`) và xác thực JWT.
- **Pitch Service (Provider):** Quản lý danh mục sân bóng (`san_5`, `san_7`, `san_10`), đơn giá theo giờ (`pricePerHour`), địa chỉ và trạng thái (`hoat_dong`, `bao_tri`).
- **Booking Service (Consumer):** Tiếp nhận yêu cầu đặt sân, kiểm tra trùng lịch, tính tổng tiền thuê và quản lý trạng thái đơn (`cho_duyet`, `da_duyet`, `tu_choi`).
- **Notification Service (mở rộng bất đồng bộ):** Nhận sự kiện `BookingCreated` từ Message Broker (RabbitMQ) để gửi thông báo xác nhận cho khách hàng và chủ sân.

### 2. Xác định Dependency & Sơ đồ giao tiếp Service-to-Service
Khi khách hàng tạo đơn đặt sân, **Booking Service** phụ thuộc vào **Pitch Service** để xác minh sân có tồn tại, có đang `hoat_dong` và lấy `pricePerHour` tính tổng tiền:

```text
Client (Postman)
   │  POST /api/v1/bookings  { userId, pitchId, startTime, endTime }
   ▼
Booking Service (Consumer - :8083 Spring Boot / :8084 Express)
   │  HTTP GET /api/v1/pitches/1   (Accept: application/json)
   ▼
Pitch Service (Provider - :8082 Spring Boot)
   │  200 OK  { "id": 1, "name": "San 5", "pricePerHour": 300000.00, "status": "hoat_dong" }
   ▼
Booking Service  ──► Tính totalPrice = 1.5 * 300000 = 450000.00 ──► 201 Created
   │
   │  (Bất đồng bộ — Bài 4.3) Event: BookingCreated
   ▼
RabbitMQ (Queue: pitchos.booking.created)
   ▼
Notification Service (Consumer) ──► In thông báo đơn đặt sân mới
```

### 3. Trả lời 6 câu hỏi phân tích Bài 1
1. **Ai gửi request?** `Booking Service` (vai trò **Consumer**) gửi request kiểm tra sân.
2. **Ai nhận request?** `Pitch Service` (vai trò **Provider**) nhận request và trả thông tin sân.
3. **Protocol sử dụng?** `HTTP/1.1` theo kiến trúc `REST`.
4. **Dữ liệu biểu diễn bằng gì?** `JSON` (`application/json`).
5. **Ý nghĩa HTTP status code:** `200 OK` (tìm thấy sân), `201 Created` (tạo đơn thành công), `400 Bad Request` (sân bảo trì/trùng lịch/sai giờ), `404 Not Found` (sân không tồn tại), `503 Service Unavailable` (Provider tắt), `504 Gateway Timeout` (Provider phản hồi quá 3 giây).
6. **Nếu Pitch Service ngừng hoạt động?** Booking Service gặp lỗi kết nối (`Connection refused`), không lấy được giá và trạng thái sân nên **không được phép tạo đơn**, sau khi retry thất bại sẽ trả về `503 Service Unavailable` kèm thông báo `TEMPORARILY_UNAVAILABLE`.

---

## BÀI 3 — BẢNG SO SÁNH SPRING BOOT VS. NODE.JS + EXPRESS

| Tiêu chí | Spring Boot (`booking-service-springboot`) | Node.js + Express (`booking-service-express`) |
|---|---|---|
| **Ngôn ngữ** | Java 17 (kiểu tĩnh — Strongly Typed) | JavaScript / Node.js (kiểu động) |
| **Tạo REST API** | Annotation `@RestController`, `@GetMapping`, `@PostMapping` | Hàm định tuyến trực tiếp `app.get(...)`, `app.post(...)` |
| **HTTP Client** | Spring `RestClient` + `SimpleClientHttpRequestFactory` (timeout) | `fetch()` tích hợp sẵn + `AbortController` (timeout) |
| **Xử lý JSON** | Tự động ánh xạ qua Jackson (`BookingModels` DTO) | Middleware `express.json()` + `resp.json()` gốc JS |
| **Dependency** | Quản lý qua Maven (`pom.xml`), bộ starter đầy đủ | Quản lý qua npm (`package.json`), chỉ cần 1 gói `express` |
| **Cấu hình** | File `application.properties` + `@Value` | Biến môi trường `process.env.*` |
| **Thời gian khởi động** | ~1.5 – 3 giây (khởi động JVM + Spring Context) | < 0.2 giây (rất nhẹ, khởi động tức thì) |
| **Mức độ phức tạp** | Cao hơn (nhiều lớp Config/Model/Service/Controller), chặt chẽ cho dự án lớn | Rất gọn (1 file `server.js`), linh hoạt cho prototype/service nhỏ |

> **Kết luận kiến trúc:** Cả hai Consumer viết bằng 2 ngôn ngữ và framework khác nhau đều gọi thành công cùng một Spring Boot Provider (`pitch-service :8082`) qua chuẩn **HTTP/REST + JSON** → chứng minh **kiến trúc dịch vụ và giao thức giao tiếp độc lập với framework triển khai**.

---

## BÀI 4 — PHÂN BIỆT SYNCHRONOUS VS. ASYNCHRONOUS COMMUNICATION

| Tiêu chí | Giao tiếp đồng bộ (Synchronous — REST) | Giao tiếp bất đồng bộ (Asynchronous — RabbitMQ) |
|---|---|---|
| **Luồng xử lý** | `Booking → Pitch → Response` (Booking phải chờ Pitch trả lời) | `Booking → RabbitMQ (Queue) → Notification` (Booking gửi xong tiếp tục ngay) |
| **Mức độ phụ thuộc thời gian** | Cao — Pitch tắt hoặc chậm là Booking bị lỗi (`503`/`504`) ngay | Thấp — Notification Service có thể tạm tắt, message vẫn nằm an toàn trong Queue |
| **Áp dụng trên PitchOS** | Kiểm tra sân tồn tại & lấy `pricePerHour` (cần kết quả ngay để tính tiền) | Gửi thông báo xác nhận đơn (`BookingCreated`), ghi log thống kê, gửi email/SMS |

---

## EXIT TICKET — TRẢ LỜI 5 CÂU HỎI CUỐI BUỔI

1. **REST API và Spring Boot có phải là một khái niệm không? Giải thích.**  
   Không. **REST** là một phong cách kiến trúc giao tiếp qua HTTP/JSON (độc lập ngôn ngữ), còn **Spring Boot** chỉ là một framework của Java giúp xây dựng REST API. Bằng chứng ở Bài 3: `Node.js + Express` vẫn xây dựng và tiêu thụ REST API của Spring Boot bình thường.
2. **Trong mô hình `Booking → Pitch`, service nào là Consumer, service nào là Provider?**  
   `Booking Service` là **Consumer** (bên gọi và tiêu thụ dữ liệu sân), còn `Pitch Service` là **Provider** (bên sở hữu và cung cấp API thông tin sân bóng).
3. **Điều gì xảy ra nếu Pitch Service bị ngừng hoạt động?**  
   Lời gọi HTTP từ Booking Service bị `Connection refused`. Booking không thể xác minh trạng thái sân hay tính tiền, do đó không tạo đơn rác mà thực hiện retry (tối đa 3 lần) rồi trả về `503 Service Unavailable` với payload fallback `TEMPORARILY_UNAVAILABLE`.
4. **Phân biệt Synchronous communication và Asynchronous communication:**  
   - *Synchronous:* Bên gọi gửi request và **chờ** bên nhận trả response rồi mới đi tiếp (ví dụ Booking gọi `GET /api/v1/pitches/{id}`).
   - *Asynchronous:* Bên gửi đẩy event/message vào Message Broker (RabbitMQ) rồi **không cần chờ** bên nhận xử lý xong (ví dụ phát `BookingCreated` cho Notification Service).
5. **Khi nào nên cân nhắc giao tiếp bất đồng bộ thay vì gọi REST trực tiếp?**  
   Khi tác vụ phía sau không cần trả kết quả tức thì cho người dùng (gửi email/SMS thông báo đặt sân, cập nhật báo cáo doanh thu, xử lý tác vụ tốn thời gian) hoặc cần giảm ghép nối giữa các service để hệ thống vẫn nhận đơn khi service phụ trợ tạm gián đoạn.
