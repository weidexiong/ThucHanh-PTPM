# THIẾT KẾ SERVICE REGISTRY & PHÂN BIỆT KHÁI NIỆM (TH7)

## 1. Cấu hình Netflix Eureka Server (`th2/service-registry :8761`)
- Kích hoạt bằng `@EnableEurekaServer`.
- Tắt tự đăng ký (`eureka.client.register-with-eureka=false`, `eureka.client.fetch-registry=false`) và tắt self-preservation trong môi trường lab (`eureka.server.enable-self-preservation=false`) để quan sát loại bỏ instance nhanh khi test dừng dịch vụ.
- Cấu hình Heartbeat trên Pitch Service: gửi nhịp tim mỗi `10s`, loại khỏi danh bạ sau `30s` không phản hồi.

## 2. Phân biệt 3 khái niệm cốt lõi (tránh nhầm lẫn kỹ thuật)
1. **Service Registry (Eureka Server):** Quản lý danh sách các instance đang đăng ký (Service ID → IP:Port). **KHÔNG phải API Gateway** và **KHÔNG thay thế Spring Security/JWT**.
2. **Service Discovery + LoadBalancer:** Cơ chế phía Consumer (`@LoadBalanced RestClient.Builder`) tra cứu danh bạ Eureka theo Service ID (`http://th2-pitch-service`) và chọn luân phiên giữa instance `8082` và `8086`.
3. **Health Check thực tế ≠ Trạng thái đăng ký Eureka:** Một instance vừa tắt có thể vẫn hiển thị trên Eureka Dashboard tối đa ~30 giây trước khi hết hạn lease; vì vậy Consumer vẫn cần Timeout (`2s`/`3s`) và Retry để xử lý sạch lỗi kết nối thoáng qua.
4. **Cân bằng tải ≠ Nhất quán dữ liệu:** 2 instance `th2-pitch-service` (`:8082` và `:8086`) bắt buộc **dùng chung cùng một CSDL `pitchos_th4_pitch_db`** để đảm bảo dữ liệu sân và giá đồng nhất tuyệt đối giữa 2 instance.
