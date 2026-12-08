# YÊU CẦU BẢO MẬT HỆ THỐNG PITCHOS (TH5 — NHIỆM VỤ 1)

## 1. Tài sản cần bảo vệ trên hệ thống PitchOS
| STT | Tài sản / Chức năng | Mức độ nhạy cảm | Rủi ro nếu bị xâm phạm |
|:---:|---|:---:|---|
| 1 | **Thông tin tài khoản & mật khẩu (`users`)** | Rất cao | Chiếm đoạt tài khoản, mạo danh chủ sân/admin |
| 2 | **Đơn đặt sân & lịch sử giao dịch (`bookings`, `booking_audit_logs`)** | Cao | Xem trộm hoặc hủy trái phép đơn đặt sân của khách hàng khác (IDOR / Broken Object Level Authorization) |
| 3 | **Danh mục sân, đơn giá & trạng thái (`pitches`)** | Cao | Khách hàng tự sửa giá sân xuống 0đ hoặc chuyển sân sang `bao_tri` gây phá hoại kinh doanh |
| 4 | **Chức năng duyệt/từ chối đơn đặt sân** | Cao | Khách hàng tự duyệt đơn đặt sân của chính mình mà chưa thanh toán |

## 2. So sánh mô hình bảo mật: Phòng khám vs. Đặt vé máy bay vs. PitchOS
| Tiêu chí | Phòng khám đa khoa | Đặt vé máy bay | PitchOS (Đặt sân bóng) |
|---|---|---|---|
| **Tài sản cốt lõi** | Hồ sơ bệnh án, thông tin y tế bệnh nhân | Đặt chỗ, thanh toán, chuyến bay | Tài khoản, đơn đặt sân, bảng giá & trạng thái sân |
| **API công khai** | Rất hạn chế | Tra cứu chuyến bay (`GET /flights`) | Tra cứu danh sách & chi tiết sân (`GET /api/v1/pitches/**`) |
| **Quy tắc phân quyền** | Role + phạm vi điều trị | Role + quyền sở hữu booking + trạng thái vé | Role (`USER`/`CHUSAN`/`ADMIN`) + **quyền sở hữu booking (`userId`)** + **trạng thái `cho_duyet`** |
| **Rủi ro đặc thù** | Lộ dữ liệu y tế nhạy cảm | Xem/hủy vé người khác, sửa giá chuyến bay | Khách xem/hủy đơn người khác, tự duyệt đơn, sửa giá sân |
