# BÁO CÁO BUỔI THỰC HÀNH 5 — DỊCH VỤ XÁC THỰC VÀ BẢO MẬT
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

> 📌 **Thư mục sản phẩm Bài tập lớn (Mục 6):** [security-requirements.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/security-requirements.md) · [role-permission-matrix.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/role-permission-matrix.md) · [api-security-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/api-security-design.md) · [postman-collection.json](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/postman-collection.json) · [test-results.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/test-results.md)

---

## 1. TỔNG QUAN KIẾN TRÚC BẢO MẬT PITCHOS (TH5)

```text
Client / Postman
   │  1. POST /api/v1/auth/login  ──► th2/auth-service (:8081) [BCrypt + JWT HS256, exp=900s]
   │  ◄── { accessToken, tokenType: "Bearer", expiresIn: 900 }
   │
   ├─ 2. GET /api/v1/pitches/**        ──► th2/pitch-service (:8082) [Public - 200 OK]
   ├─ 3. POST/PATCH/DELETE /pitches/** ──► th2/pitch-service (:8082) [JWT + RBAC: CHUSAN/ADMIN]
   └─ 4. POST/GET/PATCH/DELETE /bookings ──► th2/booking-service-springboot (:8083)
                                             [JWT + RBAC + Ownership Check + Cancel Business Rule]
```

## 2. ĐỐI CHIẾU CÁC GIAI ĐOẠN THỰC HÀNH (150 PHÚT)

1. **Giai đoạn 1 — Ma trận quyền:** Đã lập đủ 3 vai trò (`USER`, `CHUSAN`, `ADMIN`) × 10 API trong [role-permission-matrix.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/role-permission-matrix.md), tách rõ API công khai (`GET /api/v1/pitches/**`) và API cần bảo vệ.
2. **Giai đoạn 2 — Đăng nhập, BCrypt & JWT:** Xây dựng `th2/auth-service` (`:8081`) dùng `BCryptPasswordEncoder`, ký JWT HS256 với `issuer = pitchos-auth-service`, `expiresIn = 900s`, không trả thông báo làm lộ sự tồn tại tài khoản, từ chối tài khoản `active = false` (`locked01`).
3. **Giai đoạn 3 & 4 — RBAC, Quyền sở hữu & Điều kiện nghiệp vụ:**
   - **Pitch Service (`:8082`):** Công khai tra cứu sân (`GET`), bảo vệ thao tác quản lý (`POST`/`PUT`/`PATCH`/`DELETE`) bằng `@PreAuthorize("hasAnyRole('CHUSAN','ADMIN')")`.
   - **Booking Service (`:8083`):** Mọi API yêu cầu JWT; `POST /api/v1/bookings` lấy `userId` trực tiếp từ JWT Principal; `GET/DELETE /api/v1/bookings/{id}` kiểm tra **quyền sở hữu** (`booking.userId == jwt.userId`, sai trả `403`); hủy đơn phân biệt rõ **phân quyền (`403`)** với **điều kiện nghiệp vụ (`400` khi đơn đã `da_duyet`)**.
4. **Giai đoạn 5 — Kiểm thử bảo mật & Giao tiếp liên dịch vụ:** Đã kiểm thử tự động đủ `401` (thiếu/sai/hết hạn token), `403` (sai vai trò & xem/hủy đơn người khác), `400` (điều kiện nghiệp vụ/validation) và phân tích 4 câu hỏi bảo mật liên dịch vụ trong [api-security-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/api-security-design.md).
5. **Giai đoạn 6 — So sánh nghiệp vụ bảo mật:** Trình bày chi tiết bảng so sánh Phòng khám vs. Đặt vé máy bay vs. PitchOS trong [security-requirements.md](file:///c:/Users/viduc/Downloads/PTPM/th2/security-design/security-requirements.md).
