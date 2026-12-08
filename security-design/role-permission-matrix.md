# MA TRẬN PHÂN QUYỀN HỆ THỐNG PITCHOS (TH5 — NHIỆM VỤ 2)

## 1. Tài khoản mẫu trong `th2/auth-service` (mật khẩu chung: `DemoPassword123!`, băm BCrypt)
| Tài khoản | Vai trò | `userId` | `active` | Mục đích kiểm thử |
|---|---|:---:|:---:|---|
| `user01` | `USER` | `1` | `true` | Khách hàng 1 — đặt/xem/hủy đơn của mình, bị chặn xem/hủy đơn `user02` |
| `user02` | `USER` | `2` | `true` | Khách hàng 2 — chủ sở hữu đơn đặt sân khác để test Ownership (`403`) |
| `chusan01` | `CHUSAN` | `3` | `true` | Chủ sân — tạo/sửa/xóa sân, duyệt/từ chối đơn đặt sân |
| `admin01` | `ADMIN` | `4` | `true` | Quản trị viên — toàn quyền quản trị hệ thống |
| `locked01` | `USER` | `5` | `false` | Tài khoản bị vô hiệu hóa — test từ chối đăng nhập (`401`) |

## 2. Ma trận quyền chi tiết (3 Vai trò × 10 API)
| # | Method & URI | Công khai | `USER` | `CHUSAN` | `ADMIN` | Kiểm tra sở hữu / Nghiệp vụ | Lỗi khi vi phạm |
|:-:|---|:---:|:---:|:---:|:---:|---|:---:|
| 1 | `POST /api/v1/auth/login` | Có | ✔ | ✔ | ✔ | Kiểm BCrypt + `active=true` | `401` |
| 2 | `GET /api/v1/auth/me` | Không | ✔ | ✔ | ✔ | Chỉ trả thông tin từ JWT của chính mình | `401` |
| 3 | `GET /api/v1/pitches` & `/{id}` | **Có** | ✔ | ✔ | ✔ | Công khai để khách tra cứu sân | `404` |
| 4 | `POST /api/v1/pitches` | Không | ❌ | ✔ | ✔ | `@PreAuthorize("hasAnyRole('CHUSAN','ADMIN')")` | `401` / `403` |
| 5 | `PUT` / `PATCH /api/v1/pitches/{id}` | Không | ❌ | ✔ | ✔ | Ngăn khách tự sửa giá/trạng thái sân | `401` / `403` |
| 6 | `DELETE /api/v1/pitches/{id}` | Không | ❌ | ✔ | ✔ | Chỉ chủ sân/admin xóa sân | `401` / `403` |
| 7 | `POST /api/v1/bookings` | Không | ✔ | ✔ | ✔ | Lấy `userId` từ JWT (chống giả mạo) | `401` / `400` |
| 8 | `GET /api/v1/bookings/{id}` | Không | **Chỉ đơn của mình** | ✔ | ✔ | **Ownership Check:** `booking.userId == jwt.userId` | `401` / **`403`** |
| 9 | `DELETE /api/v1/bookings/{id}` | Không | **Chỉ đơn của mình** | ❌ | ✔ | **Ownership (`403`)** + **Nghiệp vụ:** chỉ hủy khi `cho_duyet` (**`400`** nếu `da_duyet`) | `401` / **`403`** / **`400`** |
| 10 | `PATCH /api/v1/bookings/{id}` | Không | ❌ | ✔ | ✔ | Duyệt (`da_duyet`) / từ chối (`tu_choi`) đơn | `401` / **`403`** |
