package com.pitchos.th2.payment.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);
    private final Map<Long, Map<String, Object>> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(7000);

    public record PaymentRequest(
            @NotNull Long bookingId,
            @NotNull Long userId,
            @NotNull @DecimalMin("1000.00") BigDecimal amount,
            @NotBlank String paymentMethod) {}

    /**
     * Thanh toan mo phong:
     * - paymentMethod = "FAIL" -> gia lap thanh toan that bai (status=FAILED).
     * - ?delayMs=5000 -> gia lap Payment Service phan hoi cham de test Timeout (504).
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> processPayment(
            @Valid @RequestBody PaymentRequest req,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs) {

        if (delayMs > 0) {
            long capped = Math.min(delayMs, 15000L);
            log.warn("[TH6 DEMO TIMEOUT] Payment Service gia lap cham {}ms cho bookingId={}", capped, req.bookingId());
            try {
                Thread.sleep(capped);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        long paymentId = seq.incrementAndGet();
        boolean failed = "FAIL".equalsIgnoreCase(req.paymentMethod().trim());
        String status = failed ? "FAILED" : "SUCCESS";
        String txCode = failed ? null : ("PITCHOS-PAY-" + paymentId);

        Map<String, Object> record = new LinkedHashMap<>();
        record.put("paymentId", paymentId);
        record.put("bookingId", req.bookingId());
        record.put("userId", req.userId());
        record.put("amount", req.amount());
        record.put("paymentMethod", req.paymentMethod());
        record.put("status", status);
        record.put("transactionCode", txCode);
        record.put("message", failed
                ? "Thanh toan bi tu choi (mo phong paymentMethod=FAIL)"
                : "Thanh toan thanh cong");
        record.put("createdAt", LocalDateTime.now().toString());

        store.put(paymentId, record);
        log.info("Xu ly thanh toan bookingId={} -> paymentId={} status={}", req.bookingId(), paymentId, status);
        return ResponseEntity.status(failed ? HttpStatus.PAYMENT_REQUIRED : HttpStatus.OK).body(record);
    }

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam(required = false) Long bookingId) {
        return store.values().stream()
                .filter(p -> bookingId == null || bookingId.equals(p.get("bookingId")))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getById(@PathVariable Long id) {
        Map<String, Object> rec = store.get(id);
        if (rec == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("status", 404, "message", "Payment with id " + id + " was not found"));
        }
        return ResponseEntity.ok(rec);
    }
}
