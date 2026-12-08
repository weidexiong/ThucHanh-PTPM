package com.pitchos.th2.booking.repository;

import com.pitchos.th2.booking.entity.BookingAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BookingAuditLogRepository extends JpaRepository<BookingAuditLog, Long> {
}
