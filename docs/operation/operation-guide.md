# HƯỚNG DẪN TRIỂN KHAI & VẬN HÀNH HỆ THỐNG PITCHOS (TH8)

## 1. Triển khai từ đầu trên máy sạch (1 lệnh Docker Compose)
```powershell
cd th2
copy .env.example .env
docker compose up -d --build
```

## 2. Kiểm tra trạng thái Container & Eureka Dashboard
```powershell
docker compose ps
```
- Toàn bộ 9 container đạt trạng thái `(healthy)`.
- Mở Eureka Dashboard: `http://localhost:8761` → xác nhận `TH2-AUTH-SERVICE (1)`, `TH2-PITCH-SERVICE (2)`, `TH2-PAYMENT-SERVICE (1)`, `TH2-BOOKING-SERVICE-SPRINGBOOT (1)`.

## 3. Kiểm tra sức khỏe ứng dụng qua Spring Boot Actuator
```powershell
curl.exe http://localhost:8761/actuator/health
curl.exe http://localhost:8081/actuator/health
curl.exe http://localhost:8082/actuator/health
curl.exe http://localhost:8086/actuator/health
curl.exe http://localhost:8085/actuator/health
curl.exe http://localhost:8083/actuator/health
```
Kết quả kỳ vọng: `{"status":"UP"}` (`show-details=never`, không lộ thông tin DB hay cấu hình bí mật).

## 4. Các lệnh vận hành thường dùng
```powershell
# Xem log toàn hệ thống hoặc từng dịch vụ
docker compose logs -f th2-booking-service
docker compose logs --tail=50 th2-pitch-service-1 th2-pitch-service-2

# Dừng và khởi động lại 1 dịch vụ (test chịu lỗi / phục hồi)
docker compose stop th2-pitch-service-1
docker compose start th2-pitch-service-1
docker compose restart th2-booking-service

# Dừng toàn bộ hệ thống NHƯNG GIỮ NGUYÊN DỮ LIỆU (KHÔNG DÙNG cờ -v!)
docker compose down
docker compose up -d
```
> ⚠️ **Cảnh báo:** Không dùng `docker compose down -v` khi muốn bảo toàn dữ liệu, vì cờ `-v` sẽ xóa sạch các Named Volume (`th2_mysql_*_data`).
