package com.pitchos.th2.booking.service;

import com.pitchos.th2.booking.entity.BookingAuditLog;
import com.pitchos.th2.booking.entity.BookingEntity;
import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.model.BookingModels.PitchDTO;
import com.pitchos.th2.booking.repository.BookingAuditLogRepository;
import com.pitchos.th2.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class BookingWorkflowService {
    private static final Logger log = LoggerFactory.getLogger(BookingWorkflowService.class);
    private static final String PITCH_ACTIVE = "hoat_dong";

    private final RestClient pitchRestClient;
    private final BookingRepository bookingRepository;
    private final BookingAuditLogRepository auditLogRepository;
    private final int maxRetries;
    private final long retryDelayMs;

    public BookingWorkflowService(
            RestClient pitchRestClient,
            BookingRepository bookingRepository,
            BookingAuditLogRepository auditLogRepository,
            @Value("${pitch.service.max-retries:3}") int maxRetries,
            @Value("${pitch.service.retry-delay-ms:300}") long retryDelayMs) {
        this.pitchRestClient = pitchRestClient;
        this.bookingRepository = bookingRepository;
        this.auditLogRepository = auditLogRepository;
        this.maxRetries = Math.max(1, maxRetries);
        this.retryDelayMs = Math.max(0, retryDelayMs);
    }

    @Transactional(readOnly = true)
    public List<BookingRecord> search(Long userId, Long pitchId, String status, LocalDate date) {
        return bookingRepository.findAll().stream()
                .filter(b -> userId == null || userId.equals(b.getUserId()))
                .filter(b -> pitchId == null || pitchId.equals(b.getPitchId()))
                .filter(b -> status == null || status.isBlank() || status.equalsIgnoreCase(b.getStatus()))
                .filter(b -> date == null || date.equals(b.getStartTime().toLocalDate()))
                .sorted(Comparator.comparing(BookingEntity::getId))
                .map(this::toRecord)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookingRecord getByIdForUser(Long id, Long requesterUserId, boolean isStaffOrAdmin) {
        BookingEntity entity = bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking with id " + id + " was not found"));
        // TH5 Ownership Check: Khach hang chi duoc xem don dat san cua chinh minh
        if (!isStaffOrAdmin && !entity.getUserId().equals(requesterUserId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "Ban khong co quyen xem don dat san cua nguoi dung khac");
        }
        return toRecord(entity);
    }

    @Transactional
    public void cancelBooking(Long id, Long requesterUserId, boolean isAdmin) {
        BookingEntity entity = bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking with id " + id + " was not found"));
        // 1. Kiem tra quyen so huu (Authorization - 403)
        if (!isAdmin && !entity.getUserId().equals(requesterUserId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "Ban khong co quyen huy don dat san cua nguoi dung khac");
        }
        // 2. Kiem tra dieu kien nghiep vu (Business Rule - 400): chi huy duoc khi dang cho_duyet
        if (!"cho_duyet".equalsIgnoreCase(entity.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BOOKING_CANNOT_CANCEL",
                    "Chi co the huy don dang o trang thai cho_duyet (hien tai: " + entity.getStatus() + ")");
        }
        auditLogRepository.save(new BookingAuditLog(entity.getId(), "BOOKING_CANCELLED",
                "Huy don dat san boi userId=" + requesterUserId));
        bookingRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public BookingRecord getByIdOrThrow(Long id) {
        BookingEntity entity = bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking with id " + id + " was not found"));
        return toRecord(entity);
    }

    @Transactional
    public BookingRecord updateStatus(Long id, String newStatus) {
        if (!"da_duyet".equalsIgnoreCase(newStatus) && !"tu_choi".equalsIgnoreCase(newStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS",
                    "Trang thai cap nhat chi nhan: da_duyet hoac tu_choi");
        }
        BookingEntity entity = bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking with id " + id + " was not found"));
        entity.setStatus(newStatus.toLowerCase());
        BookingEntity saved = bookingRepository.save(entity);
        auditLogRepository.save(new BookingAuditLog(saved.getId(), "STATUS_UPDATED",
                "Cap nhat trang thai thanh " + saved.getStatus()));
        return toRecord(saved);
    }

    /**
     * TH4 Bai 4 & 5:
     * - Goi REST sang Pitch Service de kiem tra san (KHONG truy cap truc tiep Pitch DB).
     * - @Transactional bao dam toan ven trong pham vi Booking DB (bookings + booking_audit_logs).
     *   Luu y kien truc: @Transactional KHONG tao distributed transaction xuyen qua REST call.
     * - Tham so simulateRollback=true dung de demo Bai 4 Buoc 3 (chung minh rollback khi loi o buoc ghi log).
     */
    @Transactional
    public BookingRecord createBooking(CreateBookingRequest req, long simulateDelayMs, boolean simulateRollback) {
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "endTime phai sau startTime");
        }

        // Buoc 1: Goi Provider Pitch Service qua REST API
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

        return saveBookingTransaction(req, pitch, simulateRollback);
    }

    /**
     * Luu don dat san + audit log trong cung 1 local database transaction.
     */
    @Transactional
    public BookingRecord saveBookingTransaction(CreateBookingRequest req, PitchDTO pitch, boolean simulateRollback) {
        // Buoc 2: Kiem tra trung lich trong Booking DB
        long overlapping = bookingRepository.countOverlappingBookings(
                req.getPitchId(), req.getStartTime(), req.getEndTime());
        if (overlapping > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TIME_SLOT_CONFLICT",
                    "Khung gio nay da co nguoi dat");
        }

        long minutes = Duration.between(req.getStartTime(), req.getEndTime()).toMinutes();
        BigDecimal totalPrice = pitch.getPricePerHour()
                .multiply(BigDecimal.valueOf(minutes))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

        // Buoc 3a: Luu don dat san vao bang bookings
        BookingEntity entity = new BookingEntity();
        entity.setUserId(req.getUserId());
        entity.setPitchId(req.getPitchId());
        entity.setPitchName(pitch.getName());
        entity.setStartTime(req.getStartTime());
        entity.setEndTime(req.getEndTime());
        entity.setTotalPrice(totalPrice);
        entity.setStatus("cho_duyet");
        BookingEntity saved = bookingRepository.save(entity);

        // Buoc 3b (Demo Rollback TH4 Bai 4): Gia lap loi sau khi da save(booking)
        if (simulateRollback) {
            log.warn("[TH4 ROLLBACK DEMO] Gia lap loi sau khi luu booking id={} -> Spring se rollback toan bo transaction!",
                    saved.getId());
            throw new IllegalStateException("Simulated failure after saving booking (testing @Transactional rollback)");
        }

        // Buoc 3c: Luu lich su giao dich vao bang booking_audit_logs
        auditLogRepository.save(new BookingAuditLog(saved.getId(), "BOOKING_CREATED",
                "Tao don dat san pitchId=" + saved.getPitchId() + ", totalPrice=" + saved.getTotalPrice()));

        log.info("Luu booking thanh cong vao DB: id={}, pitchId={}, totalPrice={}",
                saved.getId(), saved.getPitchId(), saved.getTotalPrice());
        return toRecord(saved);
    }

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
                throw new ApiException(HttpStatus.NOT_FOUND, "PITCH_NOT_FOUND",
                        "Khong tim thay san bong id=" + pitchId + " tren Pitch Service");
            } catch (HttpClientErrorException e) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_CLIENT_ERROR",
                        "Pitch Service tra loi HTTP " + e.getStatusCode().value());
            } catch (ResourceAccessException e) {
                if (isTimeout(e)) {
                    log.error("[TIMEOUT] Pitch Service khong phan hoi trong thoi gian cho phep: {}", e.getMessage());
                    throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "GATEWAY_TIMEOUT",
                            "Pitch Service phan hoi qua thoi gian cho phep (Timeout 3s)");
                }
                log.warn("[RETRY {}/{}] Khong ket noi duoc Pitch Service: {}", attempt, maxRetries, e.getMessage());
                if (attempt == maxRetries) {
                    throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TEMPORARILY_UNAVAILABLE",
                            "Pitch service is temporarily unavailable");
                }
                sleepQuietly(retryDelayMs);
            }
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TEMPORARILY_UNAVAILABLE",
                "Pitch service is temporarily unavailable");
    }

    private BookingRecord toRecord(BookingEntity e) {
        BookingRecord r = new BookingRecord();
        r.setId(e.getId());
        r.setUserId(e.getUserId());
        r.setPitchId(e.getPitchId());
        r.setPitchName(e.getPitchName());
        r.setStartTime(e.getStartTime());
        r.setEndTime(e.getEndTime());
        r.setTotalPrice(e.getTotalPrice());
        r.setStatus(e.getStatus());
        r.setCreatedAt(e.getCreatedAt());
        return r;
    }

    private boolean isTimeout(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof SocketTimeoutException) return true;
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
