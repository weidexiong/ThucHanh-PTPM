# KẾT QUẢ KIỂM THỬ TÍCH HỢP DỊCH VỤ (TH6)

| Mã TC | Tình huống kiểm thử | Dịch vụ tham gia | Kỳ vọng | Thực tế | Trạng thái |
|---|---|---|---|---|:-:|
| `INT6-01` | Đặt sân + gửi lặp cùng `Idempotency-Key` | Booking DB | Lần 1 `201`, lần 2 replay (`replayed=true`), chỉ có **1 bản ghi** DB | Đúng kỳ vọng (`BookingIntegrationTh6Test`) | PASS |
| `INT6-02` | Trùng `Idempotency-Key` nhưng khác payload (`pitchId`) | Booking Service | `409 Conflict` (`IDEMPOTENCY_CONFLICT`) | `409 Conflict` | PASS |
| `INT6-03` | Thanh toán `FAILED` → Bù trừ giải phóng khung giờ | Booking ↔ Payment | Chuyển `tu_choi`; khách hàng khác đặt lại được đúng khung giờ đó | Chuyển `tu_choi`, đặt lại thành công | PASS |
| `INT6-04` | Thanh toán `SUCCESS` → Xác nhận đơn | Booking ↔ Payment | Chuyển `da_duyet`, lưu `paymentId` & `transactionCode` | `status=da_duyet`, `PITCHOS-PAY-7001` | PASS |
| `INT6-05` | Bảo mật + Phân quyền + Ownership + Rollback | Auth + Pitch + Booking | Toàn bộ 16 test trước đó vẫn xanh 100% | 16/16 PASS | PASS |
