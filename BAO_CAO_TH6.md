# BÁO CÁO BUỔI THỰC HÀNH 6 — TÍCH HỢP VÀ TIÊU THỤ DỊCH VỤ
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

> 📌 **Thư mục hồ sơ tích hợp bắt buộc (`th2/integration/`):** [integration-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/integration/integration-design.md) · [api-contract.md](file:///c:/Users/viduc/Downloads/PTPM/th2/integration/api-contract.md) · [integration-flow.md](file:///c:/Users/viduc/Downloads/PTPM/th2/integration/sequence-diagram/integration-flow.md) · [integration-tests.json](file:///c:/Users/viduc/Downloads/PTPM/th2/integration/postman/integration-tests.json) · [test-results.md](file:///c:/Users/viduc/Downloads/PTPM/th2/integration/test-results.md)

---

## 1. QUY TRÌNH NGHIỆP VỤ TÍCH HỢP XUYÊN SUỐT TRÊN PITCHOS

Áp dụng mô hình **Bài 6.2 (Đặt chỗ — Giữ chỗ — Thanh toán — Xác nhận / Bù trừ)** vào hệ thống PitchOS với 4 microservice độc lập trong `th2/`:
1. **Xác thực (`th2/auth-service :8081`):** Khách hàng đăng nhập lấy Bearer JWT.
2. **Đặt sân (`th2/booking-service-springboot :8083` → `th2/pitch-service :8082`):**
   - Kiểm tra `Idempotency-Key` chống tạo đơn trùng khi gửi lặp.
   - Gọi `GET /api/v1/pitches/{id}` lấy giá & xác minh trạng thái `hoat_dong`.
   - Kiểm tra trùng khung giờ và lưu đơn ở trạng thái tạm `cho_duyet`.
3. **Thanh toán mô phỏng (`th2/booking-service-springboot :8083` → `th2/payment-service :8085`):**
   - Gọi `POST /api/v1/payments` với `{ bookingId, userId, amount, paymentMethod }`.
   - Nếu `SUCCESS` → cập nhật `status = da_duyet`, lưu `paymentId` và `transactionCode`.
   - Nếu `FAILED` (`402`), Timeout (`504`) hoặc Payment Service tắt (`503`) → tự động thực hiện hành động bù trừ chuyển `status = tu_choi`, giải phóng khung giờ cho khách khác đặt.

## 2. KẾT NỐI TỪ BÀI THỰC HÀNH 6 SANG BÀI THỰC HÀNH 7

| Tiêu chí | Bài thực hành 6 (Hiện tại trong `th2/`) | Bài thực hành 7 (Bước tiếp theo trên hệ thống chính) |
|---|---|---|
| **Địa chỉ gọi Provider** | Cấu hình URL cố định (`http://localhost:8082`, `:8085`) | Tra cứu động theo **Service ID** qua **Eureka Service Registry** |
| **Số lượng Instance** | 1 instance cố định cho mỗi dịch vụ | Nhiều instance (`pitch-1 :8082`, `pitch-2 :8084`) kèm LoadBalancer |
| **Trọng tâm kỹ thuật** | Tiêu thụ API, điều phối nghiệp vụ, Idempotency & bù trừ | Đăng ký, khám phá dịch vụ và chịu lỗi đa instance |
