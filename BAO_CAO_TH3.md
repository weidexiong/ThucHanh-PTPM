# BÁO CÁO BUỔI THỰC HÀNH 3 — THIẾT KẾ VÀ XÂY DỰNG RESTful API NÂNG CAO
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

---

## GIAI ĐOẠN 1 — PHÂN TÍCH & THIẾT KẾ RESTful RESOURCE

### 1. Phân tích các API chưa chuẩn REST (Action-oriented) trên PitchOS
| API chưa tốt (Action-oriented) | Vấn đề | Thiết kế lại chuẩn REST (Resource-oriented) |
|---|---|---|
| `GET /getAllPitches` | Đưa động từ `getAll` vào URI; dư thừa vì `GET` đã thể hiện hành động đọc | `GET /api/v1/pitches` |
| `GET /getPitchById?id=1` | Dùng query param cho định danh tài nguyên duy nhất | `GET /api/v1/pitches/1` |
| `POST /createPitch` | Động từ `create` lặp nghĩa với `POST` | `POST /api/v1/pitches` |
| `POST /deletePitch` | Dùng sai HTTP method (`POST` thay vì `DELETE`) và chứa động từ trong URI | `DELETE /api/v1/pitches/{id}` |
| `POST /searchPitch` | Tìm kiếm là thao tác đọc an toàn (safe/idempotent), phải dùng `GET` + query param | `GET /api/v1/pitches?name=My+Dinh&pitchType=san_5` |

### 2. Bảng thiết kế REST Resource cho Pitch Service (`th2/pitch-service`)
| Nghiệp vụ | HTTP Method | URI | HTTP Status |
|---|:---:|---|:---:|
| Lấy danh sách (kèm Search/Filter/Sort/Pagination) | `GET` | `/api/v1/pitches` | `200 OK` |
| Lấy chi tiết 1 sân bóng | `GET` | `/api/v1/pitches/{id}` | `200 OK` / `404 Not Found` |
| Tạo mới sân bóng | `POST` | `/api/v1/pitches` | `201 Created` (`Location` header) / `400` / `409` |
| Cập nhật toàn bộ thông tin sân | `PUT` | `/api/v1/pitches/{id}` | `200 OK` / `400` / `404` |
| Cập nhật một phần (ví dụ đổi `status` hoặc `pricePerHour`) | `PATCH` | `/api/v1/pitches/{id}` | `200 OK` / `400` / `404` |
| Xóa sân bóng | `DELETE` | `/api/v1/pitches/{id}` | `204 No Content` / `404` |

### 3. Giải thích các nguyên tắc thiết kế
- **`pitches` là gì & tại sao dùng danh từ số nhiều?** Là tập hợp tài nguyên (Resource Collection) đại diện cho các sân bóng; chuẩn REST dùng danh từ cho URI, còn hành động do HTTP Method (`GET`/`POST`/`PUT`/`PATCH`/`DELETE`) đảm nhiệm.
- **`{id}` có ý nghĩa gì?** Path parameter định danh duy nhất một sân bóng cụ thể trong tập `pitches`.
- **Tại sao `DELETE` không cần `/deletePitch`?** Bản thân phương thức `DELETE` đã mang ngữ nghĩa xóa tài nguyên được trỏ bởi `/api/v1/pitches/{id}`.
- **Khi nào dùng `PUT` vs `PATCH`?** `PUT` thay thế **toàn bộ** biểu diễn tài nguyên (client phải gửi đủ tất cả trường bắt buộc); `PATCH` chỉ cập nhật **một phần** (ví dụ chỉ gửi `{"status": "bao_tri"}` mà không phải gửi lại tên, địa chỉ, giá).

---

## GIAI ĐOẠN 2 — BẢNG CHUẨN HÓA HTTP STATUS CODE

| Tình huống trên PitchOS | HTTP Status | Ví dụ |
|---|:---:|---|
| Lấy danh sách / chi tiết sân thành công | `200 OK` | `GET /api/v1/pitches/1` |
| Tạo sân mới / tạo đơn đặt sân thành công | `201 Created` | `POST /api/v1/pitches` (kèm header `Location`) |
| Xóa sân thành công | `204 No Content` | `DELETE /api/v1/pitches/8` |
| Dữ liệu sai validation / tham số `page < 0` / sân bảo trì | `400 Bad Request` | `POST /api/v1/pitches` với `pricePerHour: 1000` |
| Chưa xác thực (thiếu/hết hạn JWT ở bản hoàn chỉnh) | `401 Unauthorized` | Gọi API quản trị không có token |
| Không đủ quyền (role `user` gọi API của `chusan`/`admin`) | `403 Forbidden` | Khách hàng tạo/xóa sân |
| Sân hoặc đơn đặt sân không tồn tại | `404 Not Found` | `GET /api/v1/pitches/9999` |
| Xung đột dữ liệu (trùng tên sân) | `409 Conflict` | `POST /api/v1/pitches` trùng tên sân đã có |
| Lỗi hệ thống nội bộ chưa lường trước | `500 Internal Server Error` | Bắt tập trung tại `GlobalExceptionHandler` |

---

## GIAI ĐOẠN 3 — VALIDATION & XỬ LÝ LỖI TẬP TRUNG (`@RestControllerAdvice`)

### 6 Quy tắc Bean Validation trên `Pitch` (`th2/pitch-service`)
1. `name`: `@NotBlank`, `@Size(min = 3, max = 150)`
2. `pitchType`: `@NotBlank`, `@Pattern(regexp = "^(san_5|san_7|san_10)$")`
3. `pricePerHour`: `@NotNull`, `@DecimalMin("50000.00")`, `@DecimalMax("10000000.00")`
4. `address`: `@NotBlank`, `@Size(min = 5, max = 255)`
5. `status`: `@NotBlank`, `@Pattern(regexp = "^(hoat_dong|bao_tri)$")`
6. `contactPhone`: `@Pattern(regexp = "^0\\d{9}$")` (10 chữ số bắt đầu bằng `0`)

### Cấu trúc Error Response thống nhất (`GlobalExceptionHandler`)
```json
{
  "timestamp": "2026-12-08T19:35:00",
  "status": 404,
  "error": "Not Found",
  "message": "Pitch with id 9999 was not found",
  "path": "/api/v1/pitches/9999"
}
```
Khi lỗi validation (`400 Bad Request`), response bổ sung thêm object `fieldErrors` liệt kê rõ từng trường sai.

---

## GIAI ĐOẠN 4 — SEARCH, FILTER, SORT & PAGINATION

Request kết hợp toàn bộ 5 tiêu chí trên `th2/pitch-service`:
```http
GET /api/v1/pitches?name=San&pitchType=san_5&status=hoat_dong&minPrice=200000&maxPrice=500000&sort=pricePerHour,asc&page=0&size=5
```
Response trả về kèm đầy đủ metadata phân trang: `{ "content": [...], "page": 0, "size": 5, "totalElements": ..., "totalPages": ... }`.

---

## GIAI ĐOẠN 5 — SWAGGER/OPENAPI & API VERSIONING

- **Swagger UI Pitch Service:** `http://localhost:8082/swagger-ui.html`
- **Swagger UI Booking Service:** `http://localhost:8083/swagger-ui.html`
- **So sánh Versioning v1 vs v2 & Backward Compatibility:**
  - `/api/v1/pitches/{id}` giữ nguyên trường phẳng `"pricePerHour": 300000.00` để **không làm gãy** `booking-service-springboot` và `booking-service-express` đã xây ở Buổi 2.
  - `/api/v2/pitches/{id}` tiến hóa cấu trúc sang `"pricing": { "pricePerHour": 300000.00, "currency": "VND" }` và bổ sung `_links` (HATEOAS: `self`, `v1`, `bookings`).
  - Nếu sửa trực tiếp cấu trúc v1 đang có client sử dụng (breaking change), tất cả Consumer cũ sẽ lỗi parse JSON hoặc `null` giá sân.

---

## THÁCH THỨC MỞ RỘNG (CHALLENGE 1–4)

- **Challenge 1 (Nested Resource):** `GET /api/v1/pitches/{pitchId}/bookings` trên Booking Service (`:8083`) lấy toàn bộ đơn đặt sân của sân `{pitchId}`.
- **Challenge 2 (Filter Bookings):** `GET /api/v1/bookings?userId=3&pitchId=1&status=cho_duyet&date=2026-10-27`.
- **Challenge 3 (Phân tích Idempotency `PUT` vs `POST`):**
  - `PUT /api/v1/pitches/1` gửi 2 lần cùng payload → tài nguyên sân #1 có trạng thái cuối cùng **giống hệt nhau** (**Idempotent**).
  - `POST /api/v1/pitches` (hoặc `POST /api/v1/bookings`) gửi 2 lần → có thể tạo ra 2 tài nguyên khác ID hoặc phát sinh lỗi trùng (`409 Conflict` / trùng lịch) (**Không mặc định Idempotent**).
- **Challenge 4 (HATEOAS):** Đã triển khai trực tiếp khối `_links` (`self`, `v1`, `bookings`) trong `PitchV2Controller` (`/api/v2/pitches/{id}`).
