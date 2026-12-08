# KẾT QUẢ KIỂM THỬ BẢO MẬT PITCHOS (TH5 — NHIỆM VỤ 4)

| Mã TC | Nhóm | Request | Tài khoản / Token | Kỳ vọng | Thực tế | Trạng thái |
|---|---|---|---|---|---|:-:|
| `SEC-01` | Authentication | `POST /api/v1/auth/login` | `user01` / mật khẩu đúng | `200 OK` + JWT (`expiresIn=900`) | `200 OK`, trả JWT HS256 | PASS |
| `SEC-02` | Authentication | `POST /api/v1/auth/login` | `user01` / mật khẩu sai | `401 Unauthorized` | `401 Unauthorized` | PASS |
| `SEC-03` | Authentication | `POST /api/v1/auth/login` | `ghost` / `locked01` (`active=false`) | `401 Unauthorized` (không lộ tồn tại) | `401 Unauthorized` | PASS |
| `SEC-04` | Authentication | `GET /api/v1/auth/me` & `GET /api/v1/bookings/1` | Không gửi token | `401 Unauthorized` | `401 Unauthorized` | PASS |
| `SEC-05` | Authentication | `GET /api/v1/bookings/1` | Token sai chữ ký / hết hạn | `401 Unauthorized` | `401 Unauthorized` | PASS |
| `SEC-06` | Public API | `GET /api/v1/pitches` | Không gửi token | `200 OK` | `200 OK` | PASS |
| `SEC-07` | RBAC | `POST /api/v1/pitches` | `user01` (`ROLE_USER`) | `403 Forbidden` | `403 Forbidden` | PASS |
| `SEC-08` | RBAC + Validation | `POST /api/v1/pitches` (dữ liệu sai) | `chusan01` (`ROLE_CHUSAN`) | `400 Bad Request` (`fieldErrors`) | `400 Bad Request` | PASS |
| `SEC-09` | RBAC | `PATCH /api/v1/pitches/4` | `chusan01` (`ROLE_CHUSAN`) | `200 OK` | `200 OK` | PASS |
| `SEC-10` | **Ownership** | `GET /api/v1/bookings/{id_user1}` | `user01` (`userId=1`) | `200 OK` | `200 OK` | PASS |
| `SEC-11` | **Ownership** | `GET /api/v1/bookings/{id_user2}` | `user01` (`userId=1`) | **`403 Forbidden`** (`ACCESS_DENIED`) | `403 Forbidden` | PASS |
| `SEC-12` | **Ownership** | `DELETE /api/v1/bookings/{id_user2}` | `user01` (`userId=1`) | **`403 Forbidden`** | `403 Forbidden` | PASS |
| `SEC-13` | **Business Rule** | `DELETE /api/v1/bookings/{id_cho_duyet}` | `user01` (chủ đơn) | `204 No Content` | `204 No Content` | PASS |
| `SEC-14` | **Business Rule** | `DELETE /api/v1/bookings/{id_da_duyet}` | `user01` (chủ đơn) | **`400 Bad Request`** (`BOOKING_CANNOT_CANCEL`) | `400 Bad Request` | PASS |
| `SEC-15` | RBAC | `PATCH /api/v1/bookings/{id}` | `user01` vs `chusan01` | `403` (`user01`) / `200` (`chusan01`) | Đúng kỳ vọng | PASS |

*(Toàn bộ 15 kịch bản trên được kiểm chứng tự động bằng JUnit 5 + MockMvc trong `AuthServiceTest`, `PitchControllerTest` và `BookingSecurityTest`.)*
