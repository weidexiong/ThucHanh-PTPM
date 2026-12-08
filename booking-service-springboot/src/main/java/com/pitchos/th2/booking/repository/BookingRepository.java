package com.pitchos.th2.booking.repository;

import com.pitchos.th2.booking.entity.BookingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<BookingEntity, Long> {

    Optional<BookingEntity> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT COUNT(b) FROM BookingEntity b
            WHERE b.pitchId = :pitchId
              AND b.status <> 'tu_choi'
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    long countOverlappingBookings(
            @Param("pitchId") Long pitchId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    List<BookingEntity> findByPitchIdOrderByIdAsc(Long pitchId);
}
