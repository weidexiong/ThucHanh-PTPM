package com.pitchos.th2.booking.controller;

import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.service.BookingWorkflowService;
import com.pitchos.th2.booking.service.BookingWorkflowService.ApiException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingWorkflowService bookingService;

    public BookingController(BookingWorkflowService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<BookingRecord> getAll() {
        return bookingService.findAll();
    }

    /**
     * Dat san bong: Booking Service (Consumer) -> goi REST sang Pitch Service (Provider).
     * Tham so tuy chon ?delayMs=5000 dung de demo Bai 4.2 (Timeout 3s -> 504 Gateway Timeout).
     */
    @PostMapping
    public ResponseEntity<BookingRecord> create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs) {
        BookingRecord created = bookingService.createBooking(request, delayMs);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("httpStatus", ex.getHttpStatus().value());
        body.put("status", ex.getErrorCode());
        body.put("message", ex.getMessage());
        return ResponseEntity.status(ex.getHttpStatus()).body(body);
    }
}
