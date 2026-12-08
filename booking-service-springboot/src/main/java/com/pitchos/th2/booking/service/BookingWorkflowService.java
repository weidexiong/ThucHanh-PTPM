package com.pitchos.th2.booking.service;

import com.pitchos.th2.booking.entity.BookingAuditLog;
import com.pitchos.th2.booking.entity.BookingEntity;
import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.model.BookingModels.PaymentResponseDTO;
import com.pitchos.th2.booking.model.BookingModels.PitchDTO;
import com.pitchos.th2.booking.repository.BookingAuditLogRepository;
import com.pitchos.th2.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import java.util.Map;
import java.util.Optional;

@Service
public class BookingWorkflowService {
    private static final Logger log = LoggerFactory.getLogger(BookingWorkflowService.class);
    private static final String PITCH_ACTIVE = "hoat_dong";

    private final RestClient pitchRestClient;
    private final RestClient paymentRestClient;
    private final BookingRepository bookingRepository;
    private final BookingAuditLogRepository auditLogRepository;
    private final int maxRetries;
    private final long retryDelayMs;

    public record CreateBookingOutcome(BookingRecord record, boolean replayed) {}

    public BookingWorkflowService(
            @Qualifier("pitchRestClient") RestClient pitchRestClient,
            @Qualifier("paymentRestClient") RestClient paymentRestClient,
            BookingRepository bookingRepository,
            BookingAuditLogRepository auditLogRepository,
            @Value("${pitch.service.max-retries:3}") int maxRetries,
            @Value("${pitch.service.retry-delay-ms:300}") long retryDelayMs) {
        this.pitchRestClient = pitchRestClient;
        this.paymentRestClient = paymentRestClient;
        this.bookingRepository = bookingRepository;
        this.auditLogRepository = auditLogRepository;
        this.maxRetries = Math.max(1, maxRetries);
        this.retryDelayMs = Math.max(0, retryDelayMs);
    }

    /**
     * TH7 Yeu cau 4: Goi sang http://th2-pitch-service/api/v1/instance-info qua LoadBalancer
     * de kiem chung phan phoi tai (20 requests) giua 2 instance Pitch Service (:8082 & :8086).
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getServingPitchInstance() {
        try {
            return pitchRestClient.get()
                    .uri("/api/v1/instance-info")
                    .retrieve()
                    .body(Map.class);
        } catch (ResourceAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PITCH_NO_INSTANCE",
                    "Khong tim thay instance nao cua th2-pitch-service tren Eureka Registry");
        }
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
        if (!isAdmin && !entity.getUserId().equals(requesterUserId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "Ban khong co quyen huy don dat san cua nguoi dung khac");
        }
        if (!"cho_duyet".equalsIgnoreCase(entity.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BOOKING_CANNOT_CANCEL",
                    "Chi co the huy don dang o trang thai cho_duyet (hien tai: " + entity.getStatus() + ")");
        }
        auditLogRepository.save(new BookingAuditLog(entity.getId(), "BOOKING_CANCELLED",
                "Huy don dat san boi userId=" + requesterUserId));
        bookingRepository.delete(entity);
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
     * TH6: Dat san co ho tro Idempotency-Key chong tao trung don khi client gui lap.
     */
    public CreateBookingOutcome createBookingWithIdempotency(
            CreateBookingRequest req, String idempotencyKey, long simulateDelayMs, boolean simulateRollback) {

        String cleanKey = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : null;
        if (cleanKey != null) {
            Optional<BookingEntity> existingOpt = bookingRepository.findByIdempotencyKey(cleanKey);
            if (existingOpt.isPresent()) {
                BookingEntity existing = existingOpt.get();
                boolean samePayload = existing.getUserId().equals(req.getUserId())
                        && existing.getPitchId().equals(req.getPitchId())
                        && existing.getStartTime().equals(req.getStartTime())
                        && existing.getEndTime().equals(req.getEndTime());
                if (!samePayload) {
                    throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                            "Idempotency-Key da duoc su dung cho mot yeu cau dat san khac");
                }
                log.info("[TH6 IDEMPOTENCY] Replay don dat san id={} cho key={}", existing.getId(), cleanKey);
                return new CreateBookingOutcome(toRecord(existing), true);
            }
        }

        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "endTime phai sau startTime");
        }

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

        BookingRecord created = saveBookingTransaction(req, pitch, cleanKey, simulateRollback);
        return new CreateBookingOutcome(created, false);
    }

    @Transactional
    public BookingRecord saveBookingTransaction(CreateBookingRequest req, PitchDTO pitch, boolean simulateRollback) {
        return saveBookingTransaction(req, pitch, null, simulateRollback);
    }

    @Transactional
    public BookingRecord saveBookingTransaction(
            CreateBookingRequest req, PitchDTO pitch, String idempotencyKey, boolean simulateRollback) {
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

        BookingEntity entity = new BookingEntity();
        entity.setUserId(req.getUserId());
        entity.setPitchId(req.getPitchId());
        entity.setPitchName(pitch.getName());
        entity.setStartTime(req.getStartTime());
        entity.setEndTime(req.getEndTime());
        entity.setTotalPrice(totalPrice);
        entity.setStatus("cho_duyet");
        entity.setIdempotencyKey(idempotencyKey);
        BookingEntity saved = bookingRepository.save(entity);

        if (simulateRollback) {
            log.warn("[TH4 ROLLBACK DEMO] Gia lap loi sau khi luu booking id={} -> Spring se rollback toan bo transaction!",
                    saved.getId());
            throw new IllegalStateException("Simulated failure after saving booking (testing @Transactional rollback)");
        }

        auditLogRepository.save(new BookingAuditLog(saved.getId(), "BOOKING_CREATED",
                "Tao don dat san pitchId=" + saved.getPitchId() + ", totalPrice=" + saved.getTotalPrice()));

        log.info("Luu booking thanh cong vao DB: id={}, pitchId={}, totalPrice={}",
                saved.getId(), saved.getPitchId(), saved.getTotalPrice());
        return toRecord(saved);
    }

    /**
     * TH6 Yeu cau 3: Tich hop thanh toan mo phong voi Payment Service (:8085).
     * - Thanh cong (SUCCESS) -> xac nhan don (da_duyet) va luu paymentId, transactionCode.
     * - That bai (FAILED) hoac Payment Service loi/timeout -> chuyen don sang tu_choi (giai phong khung gio!).
     */
    public BookingRecord payForBooking(
            Long bookingId, Long requesterUserId, boolean isAdmin, String paymentMethod, long delayMs) {

        BookingEntity entity = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking with id " + bookingId + " was not found"));
        if (!isAdmin && !entity.getUserId().equals(requesterUserId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "Ban khong co quyen thanh toan don dat san cua nguoi khac");
        }
        if (!"cho_duyet".equalsIgnoreCase(entity.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BOOKING_STATUS",
                    "Chi co the thanh toan don o trang thai cho_duyet (hien tai: " + entity.getStatus() + ")");
        }

        String method = (paymentMethod != null && !paymentMethod.isBlank()) ? paymentMethod.trim() : "MOCK";
        String uri = delayMs > 0 ? "/api/v1/payments?delayMs=" + delayMs : "/api/v1/payments";

        try {
            PaymentResponseDTO payResp = paymentRestClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "bookingId", entity.getId(),
                            "userId", entity.getUserId(),
                            "amount", entity.getTotalPrice(),
                            "paymentMethod", method))
                    .retrieve()
                    .body(PaymentResponseDTO.class);

            if (payResp != null && "SUCCESS".equalsIgnoreCase(payResp.getStatus())) {
                return markPaymentConfirmed(entity.getId(), payResp.getPaymentId(), payResp.getTransactionCode());
            }
            markPaymentFailed(entity.getId(), "Payment Service tra trang thai FAILED");
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED",
                    "Thanh toan that bai -> don dat san da duoc chuyen sang tu_choi va giai phong khung gio");
        } catch (HttpClientErrorException e) {
            // 402 Payment Required tu Payment Service -> bu tru giai phong khung gio
            markPaymentFailed(entity.getId(), "Payment bi tu choi (HTTP " + e.getStatusCode().value() + ")");
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED",
                    "Thanh toan bi tu choi -> don dat san da duoc chuyen sang tu_choi va giai phong khung gio");
        } catch (ResourceAccessException e) {
            if (isTimeout(e)) {
                markPaymentFailed(entity.getId(), "Payment Service timeout (3s)");
                throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "PAYMENT_TIMEOUT",
                        "Payment Service phan hoi qua 3s -> don dat san duoc chuyen sang tu_choi");
            }
            markPaymentFailed(entity.getId(), "Payment Service khong kha dung");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_UNAVAILABLE",
                    "Payment service is currently unavailable -> don dat san duoc chuyen sang tu_choi");
        }
    }

    @Transactional
    public BookingRecord markPaymentConfirmed(Long bookingId, Long paymentId, String transactionCode) {
        BookingEntity entity = bookingRepository.findById(bookingId).orElseThrow();
        entity.setStatus("da_duyet");
        entity.setPaymentId(paymentId);
        entity.setTransactionCode(transactionCode);
        BookingEntity saved = bookingRepository.save(entity);
        auditLogRepository.save(new BookingAuditLog(saved.getId(), "PAYMENT_CONFIRMED",
                "Thanh toan thanh cong paymentId=" + paymentId + ", tx=" + transactionCode));
        return toRecord(saved);
    }

    @Transactional
    public void markPaymentFailed(Long bookingId, String reason) {
        BookingEntity entity = bookingRepository.findById(bookingId).orElseThrow();
        entity.setStatus("tu_choi");
        bookingRepository.save(entity);
        auditLogRepository.save(new BookingAuditLog(entity.getId(), "PAYMENT_FAILED", reason));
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
        r.setIdempotencyKey(e.getIdempotencyKey());
        r.setPaymentId(e.getPaymentId());
        r.setTransactionCode(e.getTransactionCode());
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
