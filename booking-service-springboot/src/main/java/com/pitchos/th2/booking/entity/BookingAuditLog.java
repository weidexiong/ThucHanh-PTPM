package com.pitchos.th2.booking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Bang log nghiep vu cung nam trong Booking DB de minh hoa @Transactional (TH4 Bai 4):
 * Khi ghi bookings va booking_audit_logs trong 1 giao dich, neu buoc sau loi thi ca 2 bang deu rollback.
 */
@Entity
@Table(name = "booking_audit_logs")
public class BookingAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(length = 255)
    private String detail;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public BookingAuditLog() {
    }

    public BookingAuditLog(Long bookingId, String action, String detail) {
        this.bookingId = bookingId;
        this.action = action;
        this.detail = detail;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getBookingId() { return bookingId; }
    public String getAction() { return action; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
