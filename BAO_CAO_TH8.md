# BÁO CÁO BUỔI THỰC HÀNH 8 — TRIỂN KHAI VÀ VẬN HÀNH DỊCH VỤ
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS

> 📌 **Bộ hồ sơ triển khai & vận hành (Mục 8.6):** [deployment-design.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/deployment/deployment-design.md) · [operation-guide.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/operation/operation-guide.md) · [failure-analysis.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/operation/failure-analysis.md) · [deployment-test-cases.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/test/deployment-test-cases.md)  
> 📌 **File cấu hình Docker:** [th2/docker-compose.yml](file:///c:/Users/viduc/Downloads/PTPM/th2/docker-compose.yml) · [th2/.env.example](file:///c:/Users/viduc/Downloads/PTPM/th2/.env.example)

---

## 1. TỔNG KẾT 6 NHIỆM VỤ ĐÃ HOÀN THÀNH TRONG `th2/`
1. **Kiến trúc triển khai:** Thiết kế hệ thống 9 container (3 MySQL + 1 Eureka + 1 Auth + 2 Pitch + 1 Payment + 1 Booking) trên bridge network `pitchos-th2-network`.
2. **Container hóa Multi-stage + Non-root:** Tạo đủ 5 `Dockerfile` multi-stage chạy bằng `USER appuser` cho `service-registry`, `auth-service`, `pitch-service`, `payment-service`, `booking-service-springboot`.
3. **Docker Compose & Healthcheck:** Khởi chạy toàn hệ thống bằng 1 lệnh `cd th2 && docker compose up -d --build`, kiểm soát thứ tự bằng `depends_on: condition: service_healthy` và chính sách `restart: unless-stopped`.
4. **Cấu hình môi trường & Named Volume:** Quản lý cấu hình qua `.env.example` (loại trừ `.env` trong `.gitignore`), gắn 3 Named Volume (`th2_mysql_auth_data`, `th2_mysql_pitch_data`, `th2_mysql_booking_data`) bảo toàn dữ liệu khi `docker compose down` / `up -d`.
5. **Spring Boot Actuator & Log:** Bật `/actuator/health` và `/actuator/info` (`show-details=never`) trên cả 5 dịch vụ Java, xem log tập trung qua `docker compose logs`.
6. **Kiểm thử sự cố & phục hồi (`DEP01–DEP08`):** Đầy đủ kịch bản dừng 1/2 Pitch instance, dừng Payment Service, dừng `mysql-th2-pitch`, và kiểm chứng bảo toàn dữ liệu sau restart.

## 2. KẾT NỐI TỪ TH8 SANG TH9–10
Từ nền tảng triển khai Docker Compose + Actuator ở TH8, hệ thống bước sang **TH9–10** (Kiểm thử, giám sát chuyên sâu `liveness`/`readiness`/`metrics`, `X-Correlation-ID` xuyên dịch vụ, Provider phản hồi chậm và Đánh giá cải tiến — đã lập kế hoạch tại [KE_HOACH_TH9_10.md](file:///c:/Users/viduc/Downloads/PTPM/KE_HOACH_TH9_10.md)).
