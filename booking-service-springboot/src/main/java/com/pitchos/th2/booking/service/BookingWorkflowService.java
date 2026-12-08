package com.pitchos.th2.booking.service;

import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.model.BookingModels.PitchDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class BookingWorkflowService {
    private static final Logger log = LoggerFactory.getLogger(BookingWorkflowService.class);
    private static final String PITCH_ACTIVE = "hoat_dong";

    private final RestClient pitchRestClient;
    private final int maxRetries;
    private final long retryDelayMs;
    private final Map<Long, BookingRecord> bookings = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(5000);

    public BookingWorkflowService(
            RestClient pitchRestClient,
            @Value("${pitch.service.max-retries:3}") int maxRetries,
            @Value("${pitch.service.retry-delay-ms:300}") long retryDelayMs) {
        this.pitchRestClient = pitchRestClient;
        this.maxRetries = Math.max(1, maxRetries);
        this.retryDelayMs = Math.max(0, retryDelayMs);
    }

    public List<BookingRecord> findAll() {
        return new ArrayList<>(bookings.values());
    }

    /**
     * TH3 Challenge 2: Loc danh sach don dat san theo userId, pitchId, status va ngay (yyyy-MM-dd).
     */
    public List<BookingRecord> search(Long userId, Long pitchId, String status, java.time.LocalDate date) {
        return bookings.values().stream()
                .filter(b -> userId == null || userId.equals(b.getUserId()))
                .filter(b -> pitchId == null || pitchId.equals(b.getPitchId()))
                .filter(b -> status == null || status.isBlank() || status.equalsIgnoreCase(b.getStatus()))
                .filter(b -> date == null || date.equals(b.getStartTime().toLocalDate()))
                .sorted(java.util.Comparator.comparing(BookingRecord::getId))
                .toList();
    }

    public BookingRecord getByIdOrThrow(Long id) {
        BookingRecord record = bookings.get(id);
        if (record == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                    "Booking with id " + id + " was not found");
        }
        return record;
    }

    public BookingRecord updateStatus(Long id, String newStatus) {
        if (!"da_duyet".equalsIgnoreCase(newStatus) && !"tu_choi".equalsIgnoreCase(newStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS",
                    "Trang thai cap nhat chi nhan: da_duyet hoac tu_choi");
        }
        BookingRecord record = getByIdOrThrow(id);
        record.setStatus(newStatus.toLowerCase());
        return record;
    }

    public BookingRecord createBooking(CreateBookingRequest req, long simulateDelayMs) {
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "endTime phai sau startTime");
        }

        // Goi sang Provider Pitch Service qua Spring RestClient (co Timeout + Retry)
        PitchDTO pitch = fetchPitchWithRetry(req.getPitchId(), simulateDelayMs);

        if (pitch == null || pitch.getPricePerHour() == null
                || pitch.getPricePerHour().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "INVALID_PROVIDER_DATA",
                    "Du lieu don gia tu Pitch Service khong hop le");
        }

        if (!PITCH_ACTIVE.equalsIgnoreCase(pitch.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PITCH_MAINTENANCE",
                    "San bong hien dang bao tri (status=" + pitch.getStatus() + "), khong the dat");
        }

        boolean overlap = bookings.values().stream().anyMatch(b ->
                b.getPitchId().equals(req.getPitchId())
                        && !"tu_choi".equals(b.getStatus())
                        && b.getStartTime().isBefore(req.getEndTime())
                        && b.getEndTime().isAfter(req.getStartTime()));
        if (overlap) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TIME_SLOT_CONFLICT",
                    "Khung gio nay da co nguoi dat");
        }

        long minutes = Duration.between(req.getStartTime(), req.getEndTime()).toMinutes();
        BigDecimal totalPrice = pitch.getPricePerHour()
                .multiply(BigDecimal.valueOf(minutes))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

        BookingRecord record = new BookingRecord();
        record.setId(seq.incrementAndGet());
        record.setUserId(req.getUserId());
        record.setPitchId(req.getPitchId());
        record.setPitchName(pitch.getName());
        record.setStartTime(req.getStartTime());
        record.setEndTime(req.getEndTime());
        record.setTotalPrice(totalPrice);
        record.setStatus("cho_duyet");
        record.setCreatedAt(LocalDateTime.now());

        bookings.put(record.getId(), record);
        log.info("Tao booking thanh cong: id={}, pitchId={}, totalPrice={}",
                record.getId(), record.getPitchId(), record.getTotalPrice());
        return record;
    }

    /**
     * Bai 2 + Bai 4.1 + Bai 4.2 + Bai 5 Muc 2 (Retry toi da 3 lan) & Muc 3 (Fallback).
     */
    private PitchDTO fetchPitchWithRetry(Long pitchId, long simulateDelayMs) {
        String uri = simulateDelayMs > 0
                ? "/api/v1/pitches/{id}?delayMs=" + simulateDelayMs
                : "/api/v1/pitches/{id}";

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                log.info("[RestClient] Goi Pitch Service GET {} (pitchId={}, attempt {}/{})",
                        uri, pitchId, attempt, maxRetries);
                return pitchRestClient.get()
                        .uri(uri, pitchId)
                        .retrieve()
                        .body(PitchDTO.class);
            } catch (HttpClientErrorException.NotFound e) {
                // 404: San khong ton tai -> khong retry
                throw new ApiException(HttpStatus.NOT_FOUND, "PITCH_NOT_FOUND",
                        "Khong tim thay san bong id=" + pitchId + " tren Pitch Service");
            } catch (HttpClientErrorException e) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_CLIENT_ERROR",
                        "Pitch Service tra loi HTTP " + e.getStatusCode().value());
            } catch (ResourceAccessException e) {
                if (isTimeout(e)) {
                    // Bai 4.2: Qua 3s -> tra ngay 504 Gateway Timeout (khong retry de tranh treo)
                    log.error("[TIMEOUT] Pitch Service khong phan hoi trong thoi gian cho phep: {}", e.getMessage());
                    throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "GATEWAY_TIMEOUT",
                            "Pitch Service phan hoi qua thoi gian cho phep (Timeout 3s)");
                }

                // Bai 5 Muc 2: Loi ket noi (Connection refused) -> thu lai toi da maxRetries lan
                log.warn("[RETRY {}/{}] Khong ket noi duoc Pitch Service: {}", attempt, maxRetries, e.getMessage());
                if (attempt == maxRetries) {
                    // Bai 5 Muc 3: Fallback response than thien
                    throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TEMPORARILY_UNAVAILABLE",
                            "Pitch service is currently unavailable (da thu lai " + maxRetries + " lan)");
                }
                sleepQuietly(retryDelayMs);
            }
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TEMPORARILY_UNAVAILABLE",
                "Pitch service is currently unavailable");
    }

    private boolean isTimeout(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof SocketTimeoutException) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private void sleepQuietly(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static class ApiException extends RuntimeException {
        private final HttpStatus httpStatus;
        private final String errorCode;

        public ApiException(HttpStatus httpStatus, String errorCode, String message) {
            super(message);
            this.httpStatus = httpStatus;
            this.errorCode = errorCode;
        }

        public HttpStatus getHttpStatus() { return httpStatus; }
        public String getErrorCode() { return errorCode; }
    }
}
