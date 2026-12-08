package com.pitchos.th2.booking;

import com.pitchos.th2.booking.entity.BookingEntity;
import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.model.BookingModels.PitchDTO;
import com.pitchos.th2.booking.repository.BookingAuditLogRepository;
import com.pitchos.th2.booking.repository.BookingRepository;
import com.pitchos.th2.booking.service.BookingWorkflowService;
import com.pitchos.th2.booking.service.BookingWorkflowService.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("h2")
class BookingIntegrationTh6Test {

    @Autowired
    private BookingWorkflowService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingAuditLogRepository auditLogRepository;

    @BeforeEach
    void clean() {
        auditLogRepository.deleteAll();
        bookingRepository.deleteAll();
    }

    @Test
    void idempotencyKey_duplicateRequestShouldReplaySameBookingWithoutCreatingDuplicate() {
        CreateBookingRequest req = makeReq(1L, 1L, 18);
        PitchDTO pitch = makePitch(1L, "300000.00");

        BookingRecord first = bookingService.saveBookingTransaction(req, pitch, "idem-th6-001", false);
        var replay = bookingService.createBookingWithIdempotency(req, "idem-th6-001", 0, false);

        assertTrue(replay.replayed());
        assertEquals(first.getId(), replay.record().getId());
        assertEquals(1, bookingRepository.count());
    }

    @Test
    void idempotencyKey_sameKeyDifferentPayloadShouldReturn409Conflict() {
        CreateBookingRequest req1 = makeReq(1L, 1L, 18);
        CreateBookingRequest req2 = makeReq(1L, 2L, 18);
        PitchDTO pitch = makePitch(1L, "300000.00");

        bookingService.saveBookingTransaction(req1, pitch, "idem-th6-002", false);
        ApiException ex = assertThrows(ApiException.class,
                () -> bookingService.createBookingWithIdempotency(req2, "idem-th6-002", 0, false));
        assertEquals(HttpStatus.CONFLICT, ex.getHttpStatus());
    }

    @Test
    void paymentConfirmed_and_paymentFailedCompensatingSlotRelease() {
        CreateBookingRequest req = makeReq(1L, 1L, 19);
        PitchDTO pitch = makePitch(1L, "300000.00");
        BookingRecord created = bookingService.saveBookingTransaction(req, pitch, "idem-th6-003", false);

        // 1. Thanh toan that bai -> chuyen trang thai tu_choi va giai phong khung gio!
        bookingService.markPaymentFailed(created.getId(), "Simulated FAILED");
        BookingEntity afterFail = bookingRepository.findById(created.getId()).orElseThrow();
        assertEquals("tu_choi", afterFail.getStatus());

        // Khung gio da duoc giai phong -> khach hang khac dat lai duoc cung khung gio 19:00!
        CreateBookingRequest req2 = makeReq(2L, 1L, 19);
        BookingRecord rebooked = bookingService.saveBookingTransaction(req2, pitch, "idem-th6-004", false);

        // 2. Thanh toan thanh cong -> chuyen da_duyet va luu transactionCode
        BookingRecord confirmed = bookingService.markPaymentConfirmed(rebooked.getId(), 7001L, "PITCHOS-PAY-7001");
        assertEquals("da_duyet", confirmed.getStatus());
        assertEquals("PITCHOS-PAY-7001", confirmed.getTransactionCode());
    }

    private CreateBookingRequest makeReq(Long userId, Long pitchId, int startHour) {
        CreateBookingRequest req = new CreateBookingRequest();
        req.setUserId(userId);
        req.setPitchId(pitchId);
        req.setStartTime(LocalDateTime.of(2026, 11, 10, startHour, 0));
        req.setEndTime(LocalDateTime.of(2026, 11, 10, startHour + 1, 0));
        return req;
    }

    private PitchDTO makePitch(Long id, String price) {
        PitchDTO dto = new PitchDTO();
        dto.setId(id);
        dto.setName("San Mau " + id);
        dto.setPitchType("san_5");
        dto.setPricePerHour(new BigDecimal(price));
        dto.setStatus("hoat_dong");
        return dto;
    }
}
