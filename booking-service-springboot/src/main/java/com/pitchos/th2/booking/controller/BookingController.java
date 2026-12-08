package com.pitchos.th2.booking.controller;

import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.security.BookingSecurityConfig.AuthenticatedUser;
import com.pitchos.th2.booking.service.BookingWorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Booking API v1 (TH2–TH5)", description = "Dat san, loc don, RBAC, kiem tra quyen so huu va dieu kien huy don")
public class BookingController {

    private final BookingWorkflowService bookingService;

    public BookingController(BookingWorkflowService bookingService) {
        this.bookingService = bookingService;
    }

    private AuthenticatedUser currentUser(Authentication auth) {
        return (AuthenticatedUser) auth.getPrincipal();
    }

    @GetMapping("/bookings/pitch-instance")
    @Operation(summary = "TH7: Kiem tra instance Pitch Service duoc LoadBalancer chon (gui 20 request de thong ke)")
    public Map<String, Object> getServingPitchInstance() {
        return bookingService.getServingPitchInstance();
    }

    @GetMapping("/bookings")
    @Operation(summary = "Lay danh sach don dat san (USER chi thay don cua minh; CHUSAN/ADMIN thay toan bo)")
    public List<BookingRecord> searchBookings(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long pitchId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        Long effectiveUserId = user.isStaffOrAdmin() ? userId : user.userId();
        return bookingService.search(effectiveUserId, pitchId, status, date);
    }

    @GetMapping("/bookings/{id}")
    @Operation(summary = "Lay chi tiet 1 don dat san (TH5 Ownership Check: USER chi xem duoc don cua chinh minh)")
    public ResponseEntity<BookingRecord> getById(@PathVariable Long id, Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        return ResponseEntity.ok(bookingService.getByIdForUser(id, user.userId(), user.isStaffOrAdmin()));
    }

    @GetMapping("/pitches/{pitchId}/bookings")
    @Operation(summary = "Nested Resource: Lay don dat san cua 1 san bong (USER chi thay don cua minh)")
    public List<BookingRecord> getBookingsByPitch(@PathVariable Long pitchId, Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        Long effectiveUserId = user.isStaffOrAdmin() ? null : user.userId();
        return bookingService.search(effectiveUserId, pitchId, null, null);
    }

    @PostMapping("/bookings")
    @Operation(summary = "Tao don dat san moi (ho tro Idempotency-Key chong trung, ?delayMs=, ?simulateRollback=true)")
    public ResponseEntity<BookingRecord> create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs,
            @RequestParam(name = "simulateRollback", defaultValue = "false") boolean simulateRollback,
            Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        request.setUserId(user.userId());
        var outcome = bookingService.createBookingWithIdempotency(
                request, idempotencyKey, delayMs, simulateRollback);
        if (outcome.replayed()) {
            return ResponseEntity.ok()
                    .header("X-Idempotency-Replayed", "true")
                    .body(outcome.record());
        }
        return ResponseEntity
                .created(URI.create("/api/v1/bookings/" + outcome.record().getId()))
                .body(outcome.record());
    }

    @PostMapping("/bookings/{id}/pay")
    @Operation(summary = "TH6: Thanh toan mo phong qua Payment Service (:8085) -> SUCCESS: da_duyet | FAILED: tu_choi")
    public ResponseEntity<BookingRecord> payBooking(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> payload,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs,
            Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.role());
        String paymentMethod = payload != null ? payload.getOrDefault("paymentMethod", "MOCK") : "MOCK";
        return ResponseEntity.ok(
                bookingService.payForBooking(id, user.userId(), isAdmin, paymentMethod, delayMs));
    }

    @PatchMapping("/bookings/{id}")
    @PreAuthorize("hasAnyRole('CHUSAN', 'ADMIN')")
    @Operation(summary = "Duyet / tu choi don dat san (Chi CHUSAN hoac ADMIN)")
    public ResponseEntity<BookingRecord> patchStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> payload) {
        String status = payload != null ? payload.get("status") : null;
        return ResponseEntity.ok(bookingService.updateStatus(id, status));
    }

    @DeleteMapping("/bookings/{id}")
    @Operation(summary = "Huy don dat san (Ownership 403 + Dieu kien nghiep vu cho_duyet 400)")
    public ResponseEntity<Void> cancel(@PathVariable Long id, Authentication auth) {
        AuthenticatedUser user = currentUser(auth);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.role());
        bookingService.cancelBooking(id, user.userId(), isAdmin);
        return ResponseEntity.noContent().build();
    }
}
