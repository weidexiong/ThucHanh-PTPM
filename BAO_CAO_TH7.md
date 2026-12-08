# BÁO CÁO BUỔI THỰC HÀNH 7 — MICROSERVICES VÀ SERVICE REGISTRY
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

> 📌 **Hồ sơ kiến trúc & kiểm thử TH7:** [microservices-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/architecture/microservices-design.md) · [registry-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/service-registry/registry-design.md) · [load-balancing-results.md](file:///c:/Users/viduc/Downloads/PTPM/th2/tests/service-discovery/load-balancing-results.md) · [failure-tests.md](file:///c:/Users/viduc/Downloads/PTPM/th2/tests/service-discovery/failure-tests.md)

---

## 1. Kiến trúc hệ thống trước và sau TH7
- **Trước TH7 (TH6):** `th2/booking-service-springboot` gọi `pitch-service` (`http://localhost:8082`) và `payment-service` (`http://localhost:8085`) qua URL cố định, chỉ chạy 1 instance.
- **Sau TH7:** Bổ sung `th2/service-registry` (Eureka Server `:8761`), đăng ký đủ 4 microservice nghiệp vụ, chuyển `RestClientConfig` sang `@LoadBalanced RestClient.Builder` gọi theo Service ID (`http://th2-pitch-service`, `http://th2-payment-service`), và chạy **2 instance `th2-pitch-service`** (`:8082` & `:8086`) dùng chung `pitchos_th4_pitch_db`.

## 2. Trách nhiệm & Quyền sở hữu dữ liệu từng dịch vụ
Xem bảng chi tiết 5 dịch vụ tại [microservices-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/architecture/microservices-design.md): mỗi microservice giữ nguyên nguyên tắc Database-per-Service từ TH4, Eureka Server không lưu dữ liệu nghiệp vụ, và Spring Security + JWT từ TH5 vẫn được thực thi đầy đủ.

## 3. Service Discovery, LoadBalancer & Xử lý lỗi (TC01–TC06)
- `th2/pitch-service` cung cấp `GET /api/v1/instance-info` trả `serviceName`, `instanceId`, `port`.
- `th2/booking-service-springboot` cung cấp `GET /api/v1/bookings/pitch-instance` gọi qua `@LoadBalanced RestClient` để chứng minh phân phối tải trên 20 requests và chịu lỗi khi dừng 1 hoặc 2 instance (chi tiết tại [failure-tests.md](file:///c:/Users/viduc/Downloads/PTPM/th2/tests/service-discovery/failure-tests.md)).

## 4. Hạn chế & Hướng hoàn thiện sang Bài thực hành 8 (Docker & Vận hành)
- Hiện tại trong `th2/` phải mở nhiều terminal chạy từng `mvn spring-boot:run` thủ công.
- Bước tiếp theo ở **Bài thực hành 8** (và đã hoàn thiện ở dự án chính bên ngoài `th2/`): đóng gói mỗi dịch vụ bằng Dockerfile multi-stage, điều phối toàn bộ 8 container qua `docker-compose.yml` với mạng nội bộ, biến môi trường, Named Volume và giám sát sức khỏe bằng Spring Boot Actuator.
