# HỢP ĐỒNG API TÍCH HỢP (API CONTRACT) — PITCHOS TH6

## 1. Booking Service → Pitch Service (`GET /api/v1/pitches/{id}`)
- **URL cấu hình:** `pitch.service.url=http://localhost:8082` (`connect-timeout=2s`, `read-timeout=3s`, `max-retries=3`)
- **Response `200 OK`:**
  ```json
  {
    "id": 1,
    "name": "San Bong Dai Hoc The Thao (San 5)",
    "pitchType": "san_5",
    "pricePerHour": 300000.00,
    "status": "hoat_dong"
  }
  ```
- **Mã lỗi xử lý:** `404` (sân không tồn tại) · `400` (`bao_tri`) · `502` (giá `<= 0`) · `503` (mất kết nối) · `504` (timeout > 3s).

## 2. Client → Booking Service (`POST /api/v1/bookings`)
- **Headers:** `Authorization: Bearer <JWT>`, `Idempotency-Key: <unique-key>` (tùy chọn, khuyến nghị chống gửi lặp)
- **Request Body:** `{ "pitchId": 1, "startTime": "2026-11-10T18:00:00", "endTime": "2026-11-10T19:30:00" }`
- **Response:** `201 Created` (lần đầu) · `200 OK` + `X-Idempotency-Replayed: true` (gửi lặp cùng key & payload) · `409 Conflict` (cùng key khác payload).

## 3. Booking Service → Payment Service (`POST /api/v1/payments`)
- **URL cấu hình:** `payment.service.url=http://localhost:8085` (`connect-timeout=2s`, `read-timeout=3s`)
- **Request Body:** `{ "bookingId": 1, "userId": 1, "amount": 450000.00, "paymentMethod": "MOCK" }`
- **Response thành công (`200 OK`):**
  ```json
  {
    "paymentId": 7001,
    "bookingId": 1,
    "status": "SUCCESS",
    "transactionCode": "PITCHOS-PAY-7001"
  }
  ```
- **Response thất bại (`402 Payment Required` khi `paymentMethod = "FAIL"`):** `{ "status": "FAILED", "message": "Thanh toan bi tu choi..." }` → Booking Service chuyển đơn sang `tu_choi` (giải phóng khung giờ).
