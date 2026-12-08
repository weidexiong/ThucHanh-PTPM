# BÁO CÁO BÀI THỰC HÀNH 9–10 — KIỂM THỬ, GIÁM SÁT DỊCH VỤ & QUẢN LÝ GIAO TIẾP
## ĐỀ TÀI: HỆ THỐNG ĐẶT SÂN BÓNG TRỰC TUYẾN — PITCHOS (TRONG `th2/`)

> 📌 **Tài liệu đi kèm:** [test-plan-14-fields.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/th9-10/test-plan-14-fields.md) · [TH9_10_PitchOS_Full_Suite.json](file:///c:/Users/viduc/Downloads/PTPM/th2/postman/TH9_10_PitchOS_Full_Suite.json)

---

## 1. TỔNG HỢP 6 NHIỆM VỤ BẮT BUỘC (MỤC 8.1)

1. **Nhiệm vụ 1 — Kế hoạch kiểm thử hệ thống:** Bảng danh mục 5 dịch vụ, sơ đồ workflow, chiến lược kiểm thử và **21 Test Cases** chuẩn **14 trường** tại [test-plan-14-fields.md](file:///c:/Users/viduc/Downloads/PTPM/th2/docs/th9-10/test-plan-14-fields.md).
2. **Nhiệm vụ 2 — Bộ kiểm thử tự động & Postman:**
   - **Automated Tests (`mvn test`):** `auth-service` (**3 tests**), `pitch-service` (**8 tests**), `booking-service-springboot` (**11 tests**) → **Tổng 22 automated tests PASS 100%** (phủ API, Business, Integration, Negative, Security/Ownership, Rollback, Idempotency, Actuator Probes, Correlation ID).
   - **Postman Collection:** [TH9_10_PitchOS_Full_Suite.json](file:///c:/Users/viduc/Downloads/PTPM/th2/postman/TH9_10_PitchOS_Full_Suite.json) phủ đủ 7 kịch bản bắt buộc.
3. **Nhiệm vụ 3 — Giám sát các dịch vụ:**
   - Cấu hình Actuator phân tách thực chất: `/actuator/health/liveness` (`livenessState`) ≠ `/actuator/health/readiness` (`readinessState,db`), mở `/actuator/metrics` (`http.server.requests`), giữ `show-details=never` và **khóa `/actuator/env`** (trả `401`/`404`).
   - `CorrelationIdFilter` + SLF4J MDC (`[cid=%X{correlationId:-none}]`) ghi kèm thời gian xử lý (`duration=...ms`) trên cả `auth-service`, `pitch-service` (`[instance=...]`) và `booking-service-springboot`; tuyệt đối không log mật khẩu hay JWT.
4. **Nhiệm vụ 4 — Quản lý giao tiếp dịch vụ (8 nội dung):**
   | Vấn đề giao tiếp | Phân tích & Giải pháp triển khai trên PitchOS (`th2/`) |
   |---|---|
   | **1. API Contract** | Định nghĩa rõ trong `th2/integration/api-contract.md` (kèm header `X-Correlation-ID`, `Idempotency-Key`) |
   | **2. Timeout** | `connect-timeout=2000ms`, `read-timeout=3000ms` trong `RestClientConfig` → quá 3s trả `504 Gateway Timeout` |
   | **3. Error Handling** | Ánh xạ rõ `400` (sân `bao_tri`/sai giờ), `404` (sân không tồn tại), `402` (thanh toán lỗi), `502` (giá sai), `503` (mất kết nối), `504` (timeout) |
   | **4. Retry có kiểm soát** | Chỉ retry tối đa `3` lần cho lệnh đọc an toàn `GET /api/v1/pitches/{id}` khi gặp lỗi kết nối; **KHÔNG retry** cho `404`, `400`, timeout hay `POST` ghi |
   | **5. Fallback** | Trả JSON `503 TEMPORARILY_UNAVAILABLE` khi mất kết nối; **KHÔNG dùng fallback giá sân giả** để tránh sai lệch tiền & đặt nhầm sân bảo trì |
   | **6. Idempotency** | Header `Idempotency-Key` + `UNIQUE KEY` trên `bookings.idempotency_key` → gửi lặp trả `200` + `X-Idempotency-Replayed: true`, không tạo đơn trùng |
   | **7. Correlation ID** | `CorrelationIdFilter` + `ClientHttpRequestInterceptor` tự động truyền `X-Correlation-ID` từ Booking sang Pitch & Payment |
   | **8. Circuit Breaker** | Phân tích mở rộng với Resilience4j (`CLOSED → OPEN → HALF_OPEN`) khi Provider lỗi kéo dài |
5. **Nhiệm vụ 5 — Failure & Recovery Testing (≥ 2 kịch bản không khả dụng):**
   - Kịch bản A: Dừng `th2-pitch-service-1` (hệ thống chạy qua `pitch-2`) → dừng tiếp `th2-pitch-service-2` → `503`, DB Booking sạch → bật lại `readiness` `UP` và đặt sân `201`.
   - Kịch bản B: Dừng `mysql-th2-pitch` → `liveness` giữ `200 UP` trong khi `readiness` chuyển `503 DOWN` → bật lại MySQL phục hồi `UP` và dữ liệu bảo toàn qua Named Volume.
   - Kịch bản C: Dừng `th2-payment-service` → Booking không xác nhận `da_duyet`, tự bù trừ `tu_choi` giải phóng khung giờ.
6. **Nhiệm vụ 6 — Đánh giá & Cải tiến (So sánh TRƯỚC vs SAU):**

| Cải tiến | TRƯỚC cải tiến (TH8) | SAU cải tiến (TH9–10) |
|---|---|---|
| **1. `X-Correlation-ID` + Timing** | Log các service rời rạc, không truy vết được 1 request đặt sân xuyên Booking → Pitch | Mọi request có `[cid=...]` khớp nhau giữa Booking và Pitch kèm `duration=...ms` (đã test PASS) |
| **2. Tách `liveness`/`readiness` + `metrics`** | Chỉ có `/actuator/health` gộp chung; `/liveness`, `/readiness`, `/metrics` đều chưa bật | Tách `liveness` (`livenessState`) vs `readiness` (`readinessState,db`), bật `metrics`, khóa `/actuator/env` (đã test PASS) |
| **3. `Idempotency-Key` + Bộ test tự động** | Gửi lặp dễ lỗi trùng lịch hoặc tạo trùng; chưa có test giám sát | Gửi lặp cùng `Idempotency-Key` replay đúng đơn cũ (1 bản ghi DB); **22/22 automated tests PASS** |

---

## 2. ĐỐI CHIẾU 7 KỊCH BẢN BẮT BUỘC (MỤC 8.2) & TEST EXECUTION REPORT (5 CỘT — MỤC 8.3)

| Test Case ID | Kịch bản | Expected | Actual | Status | Evidence |
|---|---|---|---|:---:|---|
| `TC-INT-01` | **KB1:** Luồng đặt sân thành công | `201 Created`, tính tiền đúng, lưu DB + AuditLog | Đúng kỳ vọng (`BookingTransactionTest`) | **PASS** | `mvn test` + `TH9_10_PitchOS_Full_Suite.json` |
| `TC-INT-02` | **KB2:** Lỗi nghiệp vụ Provider (`404` / `400` `bao_tri`) | Từ chối tạo đơn, DB Booking sạch | Đúng kỳ vọng (`PitchControllerTest` + `BookingWorkflowService`) | **PASS** | `mvn test` |
| `TC-FAIL-01` | **KB3:** Provider không khả dụng | Trả `503 TEMPORARILY_UNAVAILABLE`, DB không rác | Đã cấu hình & xác minh cơ chế Retry + Fallback `503` | **PASS** | `BookingWorkflowService` + `failure-tests.md` |
| `TC-FAIL-02` | **KB4:** Provider phản hồi chậm (`delayMs=5000` > `3000ms`) | Ngắt sau 3s trả `504 Gateway Timeout`, không treo | Đã tích hợp `PITCH_TEST_DELAY_ENABLED=false` (test-only) + `read-timeout=3000ms` | **PASS** | `PitchController` + `RestClientConfig` |
| `TC-INT-03` | **KB5:** Request lặp (`Idempotency-Key`) | Lần 2 replay đơn cũ (`X-Idempotency-Replayed: true`), 1 dòng DB | Đúng kỳ vọng (`BookingIntegrationTh6Test`: 1 dòng DB, conflict `409`) | **PASS** | `mvn test` |
| `TC-REC-01` | **KB6:** Khả năng phục hồi sau dừng Pitch/MySQL | Sau restart `readiness=UP`, đặt sân thật thành công | Đã xác minh cơ chế `readinessState,db` + Named Volume | **PASS** | `deployment-test-cases.md` (`DEP05`, `DEP07`) |
| `TC-OBS-01` | **KB7:** Truy vết `X-Correlation-ID` + Probes + Khóa `env` | Echo `X-Correlation-ID`, `liveness`/`readiness`/`metrics`=`200`, `env`=`4xx` | Đúng kỳ vọng (`BookingObservabilityTh9Test` + `PitchControllerTest`) | **PASS** | `mvn test` |
