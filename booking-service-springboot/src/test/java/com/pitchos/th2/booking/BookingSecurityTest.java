package com.pitchos.th2.booking;

import com.pitchos.th2.booking.entity.BookingEntity;
import com.pitchos.th2.booking.repository.BookingAuditLogRepository;
import com.pitchos.th2.booking.repository.BookingRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class BookingSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingAuditLogRepository auditLogRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.issuer:pitchos-auth-service}")
    private String jwtIssuer;

    private BookingEntity bookingOfUser1;
    private BookingEntity bookingOfUser2;
    private BookingEntity approvedBookingOfUser1;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        bookingRepository.deleteAll();

        bookingOfUser1 = saveSample(1L, 1L, "cho_duyet", 18);
        bookingOfUser2 = saveSample(2L, 2L, "cho_duyet", 18);
        approvedBookingOfUser1 = saveSample(1L, 3L, "da_duyet", 20);
    }

    private BookingEntity saveSample(Long userId, Long pitchId, String status, int hour) {
        BookingEntity b = new BookingEntity();
        b.setUserId(userId);
        b.setPitchId(pitchId);
        b.setPitchName("San Mau " + pitchId);
        b.setStartTime(LocalDateTime.of(2026, 11, 1, hour, 0));
        b.setEndTime(LocalDateTime.of(2026, 11, 1, hour + 1, 0));
        b.setTotalPrice(new BigDecimal("300000.00"));
        b.setStatus(status);
        return bookingRepository.save(b);
    }

    private String makeToken(Long userId, String username, String role, long ttlMs) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setSubject(username)
                .setIssuer(jwtIssuer)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + ttlMs))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void noToken_andExpiredToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/" + bookingOfUser1.getId()))
                .andExpect(status().isUnauthorized());

        String expiredToken = makeToken(1L, "user01", "USER", -10_000L);
        mockMvc.perform(get("/api/v1/bookings/" + bookingOfUser1.getId())
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownershipCheck_user1CanViewOwnBooking_cannotViewOrCancelUser2Booking() throws Exception {
        String user1Token = makeToken(1L, "user01", "USER", 900_000L);

        // Xem don cua chinh minh -> 200 OK
        mockMvc.perform(get("/api/v1/bookings/" + bookingOfUser1.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1));

        // Xem don cua user02 -> 403 Forbidden (Ownership Check)
        mockMvc.perform(get("/api/v1/bookings/" + bookingOfUser2.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

        // Huy don cua user02 -> 403 Forbidden
        mockMvc.perform(delete("/api/v1/bookings/" + bookingOfUser2.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isForbidden());
    }

    @Test
    void cancelBusinessRule_vs_Authorization() throws Exception {
        String user1Token = makeToken(1L, "user01", "USER", 900_000L);

        // Huy don cua minh dang cho_duyet -> 204 No Content
        mockMvc.perform(delete("/api/v1/bookings/" + bookingOfUser1.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isNoContent());

        // Huy don cua minh nhung da da_duyet -> 400 Bad Request (Dieu kien nghiep vu, khong phai 403)
        mockMvc.perform(delete("/api/v1/bookings/" + approvedBookingOfUser1.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BOOKING_CANNOT_CANCEL"));
    }

    @Test
    void rbacApproveBooking_userForbidden403_chusanAllowed200() throws Exception {
        String user1Token = makeToken(1L, "user01", "USER", 900_000L);
        String chusanToken = makeToken(3L, "chusan01", "CHUSAN", 900_000L);

        // USER thu duyet don -> 403 Forbidden
        mockMvc.perform(patch("/api/v1/bookings/" + bookingOfUser1.getId())
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"da_duyet\"}"))
                .andExpect(status().isForbidden());

        // CHUSAN duyet don -> 200 OK
        mockMvc.perform(patch("/api/v1/bookings/" + bookingOfUser1.getId())
                        .header("Authorization", "Bearer " + chusanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"da_duyet\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("da_duyet"));
    }
}
