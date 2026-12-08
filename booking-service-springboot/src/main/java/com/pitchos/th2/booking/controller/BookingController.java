package com.pitchos.th2.booking.controller;

import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.service.BookingWorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Booking API v1 (TH2 + TH3)", description = "Dat san, loc don dat san, cap nhat trang thai va Nested Resource")
public class BookingController {

    private final BookingWorkflowService bookingService;

    public BookingController(BookingWorkflowService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/bookings")
    @Operation(summary = "Lay danh sach don dat san (TH3 Challenge 2: loc theo userId, pitchId, status, date)")
    public List<BookingRecord> searchBookings(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long pitchId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingService.search(userId, pitchId, status, date);
    }

    @GetMapping("/bookings/{id}")
    @Operation(summary = "Lay chi tiet 1 don dat san theo ID (200 OK / 404 Not Found)")
    public ResponseEntity<BookingRecord> getById(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getByIdOrThrow(id));
    }

    @GetMapping("/pitches/{pitchId}/bookings")
    @Operation(summary = "TH3 Challenge 1 (Nested Resource): Lay tat ca don dat san cua 1 san bong")
    public List<BookingRecord> getBookingsByPitch(@PathVariable Long pitchId) {
        return bookingService.search(null, pitchId, null, null);
    }

    @PostMapping("/bookings")
    @Operation(summary = "Tao don dat san moi (201 Created + Location; ho tro ?delayMs= va ?simulateRollback=true)")
    public ResponseEntity<BookingRecord> create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs,
            @RequestParam(name = "simulateRollback", defaultValue = "false") boolean simulateRollback) {
        BookingRecord created = bookingService.createBooking(request, delayMs, simulateRollback);
        return ResponseEntity
                .created(URI.create("/api/v1/bookings/" + created.getId()))
                .body(created);
    }

    @PatchMapping("/bookings/{id}")
    @Operation(summary = "Cap nhat trang thai don dat san (da_duyet / tu_choi)")
    public ResponseEntity<BookingRecord> patchStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> payload) {
        String status = payload != null ? payload.get("status") : null;
        return ResponseEntity.ok(bookingService.updateStatus(id, status));
    }
}
