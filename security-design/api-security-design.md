# THIẾT KẾ BẢO MẬT API & GIAO TIẾP LIÊN DỊCH VỤ (TH5 — NHIỆM VỤ 5)

## 1. Cơ chế Xác thực (JWT + BCrypt)
- Mật khẩu băm 1 chiều bằng **BCrypt** (`BCryptPasswordEncoder`), tuyệt đối không lưu plain-text và không in mật khẩu/JWT đầy đủ ra log.
- Access Token ký bằng **HS256** (`jwt.secret` đọc từ biến môi trường, không dùng thuật toán `none`), có thời hạn **900 giây (15 phút)** và `issuer = pitchos-auth-service`.
- Các service tài nguyên (`pitch-service`, `booking-service-springboot`) xác thực chữ ký, hạn dùng và `requireIssuer("pitchos-auth-service")` theo mô hình **Stateless** (`SessionCreationPolicy.STATELESS`).

## 2. Chính sách phân biệt `401 Unauthorized` vs. `403 Forbidden` vs. `400 Bad Request`
- **`401 Unauthorized`:** Không gửi header `Authorization: Bearer ...`, token sai chữ ký, sai issuer, hoặc token đã hết hạn.
- **`403 Forbidden`:** Token hợp lệ nhưng sai vai trò (ví dụ `USER` gọi `POST /api/v1/pitches` hoặc `PATCH /api/v1/bookings/{id}`) **hoặc** vi phạm quyền sở hữu tài nguyên (`user01` xem/hủy booking của `user02`).
- **`400 Bad Request`:** Đủ quyền (đúng chủ đơn) nhưng vi phạm điều kiện nghiệp vụ (hủy đơn đã ở trạng thái `da_duyet`) hoặc dữ liệu đầu vào sai validation.

## 3. Bảo mật giao tiếp giữa các Service (Service-to-Service Security)
Trả lời 4 câu hỏi kiến trúc của Giai đoạn 5 Bước 3 trên hệ thống PitchOS:
1. **Client gửi JWT đến service nào?** Client gửi Bearer JWT đến `Booking Service (:8083)` (hoặc `Pitch Service :8082` khi quản lý sân). Trong kiến trúc mở rộng, Client gửi đến **API Gateway** xác thực trước rồi mới định tuyến.
2. **Service gọi service khác có cần xác thực không?** **Có** với các API nội bộ nhạy cảm (ví dụ giữ chỗ sân, trừ tồn kho, cập nhật thanh toán). Trong TH5 PitchOS, `GET /api/v1/pitches/{id}` là dữ liệu tra cứu công khai, nhưng mọi API nội bộ ghi/nhạy cảm giữa `Booking → Pitch` phải được bảo vệ.
3. **Nếu service đích chỉ tin cậy token từ một `issuer` xác định, nó kiểm tra điều gì?** Kiểm tra chữ ký số (secret/JWKS), trường `iss` (`pitchos-auth-service`), thời hạn `exp`, và trong hệ thống thực tế kiểm thêm `aud` (audience) + `scope` để ngăn token của dịch vụ này bị dùng trái phép sang dịch vụ khác.
4. **Có nên chuyển tiếp nguyên trạng user JWT cho mọi service không?** **Không nên mù quáng.** Chuyển tiếp nguyên trạng làm tăng diện tích tấn công nếu một service trung gian bị lộ. Giải pháp khuyến nghị cho giao tiếp máy-với-máy (M2M): dùng **OAuth 2.0 Client Credentials** (token riêng cho từng service kèm `scope` hẹp như `pitch.internal.read`) hoặc **mTLS** trong mạng nội bộ.
