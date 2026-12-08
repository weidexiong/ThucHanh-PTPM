package com.pitchos.th2.booking;

import com.pitchos.th2.booking.model.BookingModels.BookingRecord;
import com.pitchos.th2.booking.model.BookingModels.CreateBookingRequest;
import com.pitchos.th2.booking.model.BookingModels.PitchDTO;
import com.pitchos.th2.booking.repository.BookingAuditLogRepository;
import com.pitchos.th2.booking.repository.BookingRepository;
import com.pitchos.th2.booking.service.BookingWorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("h2")
class BookingTransactionTest {

    @Autowired
    private BookingWorkflowService bookingWorkflowService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingAuditLogRepository auditLogRepository;

    @BeforeEach
    void cleanDb() {
        auditLogRepository.deleteAll();
        bookingRepository.deleteAll();
    }

    @Test
    void saveBookingTransaction_whenSuccess_shouldCommitBookingAndAuditLog() {
        CreateBookingRequest req = sampleRequest(1L, 18);
        PitchDTO pitch = samplePitch(1L, "300000.00");

        BookingRecord saved = bookingWorkflowService.saveBookingTransaction(req, pitch, false);

        assertNotNull(saved.getId());
        assertEquals(new BigDecimal("450000.00"), saved.getTotalPrice());
        assertEquals(1, bookingRepository.count());
        assertEquals(1, auditLogRepository.count());
    }

    @Test
    void saveBookingTransaction_whenFailureAfterSave_shouldRollbackEntireTransaction() {
        CreateBookingRequest req = sampleRequest(1L, 20);
        PitchDTO pitch = samplePitch(1L, "300000.00");

        assertThrows(IllegalStateException.class,
                () -> bookingWorkflowService.saveBookingTransaction(req, pitch, true));

        // Chung minh @Transactional da rollback: bang bookings va booking_audit_logs deu 0 dong!
        assertEquals(0, bookingRepository.count());
        assertEquals(0, auditLogRepository.count());
    }

    private CreateBookingRequest sampleRequest(Long pitchId, int startHour) {
        CreateBookingRequest req = new CreateBookingRequest();
        req.setUserId(3L);
        req.setPitchId(pitchId);
        req.setStartTime(LocalDateTime.of(2026, 10, 27, startHour, 0));
        req.setEndTime(LocalDateTime.of(2026, 10, 27, startHour + 1, 30));
        return req;
    }

    private PitchDTO samplePitch(Long id, String price) {
        PitchDTO dto = new PitchDTO();
        dto.setId(id);
        dto.setName("San Bong Dai Hoc The Thao (San 5)");
        dto.setPitchType("san_5");
        dto.setPricePerHour(new BigDecimal(price));
        dto.setStatus("hoat_dong");
        return dto;
    }
}
