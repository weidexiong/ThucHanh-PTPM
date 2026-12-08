# THIẾT KẾ TÍCH HỢP DỊCH VỤ — PITCHOS (TH6)

## 1. Nhu cầu tích hợp & Phân vai Consumer / Provider
Trong PitchOS, nghiệp vụ **Đặt sân & Thanh toán xác nhận** không thể hoàn thành bởi một dịch vụ đơn lẻ mà cần điều phối xuyên suốt **3 dịch vụ**:

| Dịch vụ | Vai trò | Cổng | Trách nhiệm trong luồng tích hợp |
|---|---|:---:|---|
| `th2/auth-service` | Provider (Auth) | `8081` | Xác thực khách hàng, cấp Bearer JWT chứa `userId` & `role` |
| `th2/pitch-service` | **Provider 1** | `8082` | Cung cấp thông tin sân, đơn giá `pricePerHour`, trạng thái `hoat_dong`/`bao_tri` |
| `th2/payment-service` | **Provider 2** | `8085` | Tiếp nhận yêu cầu thanh toán mô phỏng (`MOCK`/`VNPAY`/`FAIL`), trả `paymentId` & `transactionCode` |
| `th2/booking-service-springboot` | **Consumer & Orchestrator** | `8083` | Xác thực JWT, chống gửi lặp bằng `Idempotency-Key`, gọi Pitch Service lấy giá, lưu đơn `cho_duyet`, gọi Payment Service xác nhận `da_duyet` hoặc bù trừ `tu_choi` giải phóng khung giờ |

## 2. Phân biệt TH2 và TH6 trên PitchOS
- **TH2:** Tập trung minh họa nguyên lý gọi REST `Booking → Pitch` cơ bản và so sánh Spring Boot vs Express.
- **TH6:** Hoàn thiện **quy trình nghiệp vụ xuyên suốt nhiều dịch vụ** (`Auth → Booking → Pitch → Payment`) có JWT, kiểm tra dữ liệu Provider (`pricePerHour > 0`, `status == hoat_dong`), `Idempotency-Key` chống tạo trùng đơn, và **xử lý nhất quán trạng thái** khi thanh toán thất bại/timeout (tự động chuyển `tu_choi` để giải phóng khung giờ).

## 3. Lưu ý nhất quán giao dịch phân tán
Một `@Transactional` trong `Booking Service` **không tự động rollback** giao dịch đã ghi ở `Pitch Service` hay `Payment Service`. Do đó khi `Payment Service` trả `FAILED` hoặc timeout `504` / lỗi `503`, Booking Service thực hiện **bước bù trừ (compensating action)** `markPaymentFailed()` chuyển trạng thái đơn sang `tu_choi` để giải phóng khung giờ đặt sân và **tuyệt đối không xác nhận đơn (`da_duyet`) khi chưa có thanh toán `SUCCESS`**.
