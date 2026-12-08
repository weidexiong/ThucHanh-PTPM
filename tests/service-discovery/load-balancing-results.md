# KỊCH BẢN & BẢNG KIỂM CHỨNG CÂN BẰNG TẢI 2 INSTANCE PITCH (TH7)

## 1. Lệnh khởi chạy hệ thống TH7 với 2 Instance Pitch Service
```powershell
# Terminal 1: Eureka Server (:8761) -> Mở http://localhost:8761
cd th2\service-registry; mvn spring-boot:run

# Terminal 2: Pitch Instance 1 (:8082, pitch-1)
cd th2\pitch-service; $env:SERVER_PORT="8082"; $env:INSTANCE_ID="pitch-1"; mvn spring-boot:run

# Terminal 3: Pitch Instance 2 (:8086, pitch-2) — cùng Service ID "th2-pitch-service", cùng DB pitchos_th4_pitch_db
cd th2\pitch-service; $env:SERVER_PORT="8086"; $env:INSTANCE_ID="pitch-2"; mvn spring-boot:run

# Terminal 4: Payment Service (:8085) & Auth Service (:8081)
cd th2\payment-service; mvn spring-boot:run
cd th2\auth-service; mvn spring-boot:run

# Terminal 5: Booking Service (:8083) — gọi Provider theo Service ID
cd th2\booking-service-springboot; mvn spring-boot:run
```

## 2. Lệnh gửi 20 requests liên tiếp kiểm chứng LoadBalancer
```powershell
1..20 | ForEach-Object {
    $res = Invoke-RestMethod http://localhost:8083/api/v1/bookings/pitch-instance
    "{0,2}. instance={1} | port={2}" -f $_, $res.instanceId, $res.port
}
```

## 3. Mẫu bảng thống kê kết quả phân phối (20 requests)
| Lần gửi | Endpoint gọi từ Consumer | Instance xử lý (Kỳ vọng) | Port | Kết quả |
|:---:|---|---|---|:---:|
| 1 | `GET /api/v1/bookings/pitch-instance` | `th2-pitch-service:pitch-1` | `8082` | `200 OK` |
| 2 | `GET /api/v1/bookings/pitch-instance` | `th2-pitch-service:pitch-2` | `8086` | `200 OK` |
| 3–20 | Luân phiên Round-Robin qua Spring Cloud LoadBalancer | ~10 lần `pitch-1` / ~10 lần `pitch-2` | `8082` / `8086` | `200 OK` |
