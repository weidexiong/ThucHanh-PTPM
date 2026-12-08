# SEQUENCE DIAGRAM — LUỒNG TÍCH HỢP ĐẶT SÂN & THANH TOÁN PITCHOS (TH6)

```mermaid
sequenceDiagram
    actor Client as Client (Postman)
    participant Auth as Auth Service (:8081)
    participant Booking as Booking Service (:8083)
    participant Pitch as Pitch Service (:8082)
    participant Payment as Payment Service (:8085)

    Client->>Auth: POST /api/v1/auth/login (user01)
    Auth-->>Client: 200 OK { accessToken: JWT }

    Client->>Booking: POST /api/v1/bookings (Bearer JWT + Idempotency-Key)
    alt Trung Idempotency-Key (Request lap)
        Booking-->>Client: 200 OK + X-Idempotency-Replayed: true (don cu)
    else Yeu cau moi
        Booking->>Pitch: GET /api/v1/pitches/{pitchId} (RestClient, timeout 3s)
        Pitch-->>Booking: 200 OK { pricePerHour: 300000, status: hoat_dong }
        Booking->>Booking: Tinh tien & luu Booking (status = cho_duyet)
        Booking-->>Client: 201 Created { id, totalPrice: 450000, status: cho_duyet }
    end

    Client->>Booking: POST /api/v1/bookings/{id}/pay { paymentMethod }
    Booking->>Payment: POST /api/v1/payments { bookingId, userId, amount, paymentMethod }
    alt Thanh toan SUCCESS (200 OK)
        Payment-->>Booking: 200 OK { paymentId, status: SUCCESS, transactionCode }
        Booking->>Booking: Cap nhat status = da_duyet + luu transactionCode
        Booking-->>Client: 200 OK { status: da_duyet, transactionCode }
    else Thanh toan FAILED (402) / Timeout (504) / Unavailable (503)
        Payment-->>Booking: 402 FAILED / Timeout / Connection Refused
        Booking->>Booking: Bu tru: cap nhat status = tu_choi (giai phong khung gio!)
        Booking-->>Client: 402 / 504 / 503 (Booking khong duoc xac nhan)
    end
```
