package com.pitchos.th2.pitch;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class PitchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.issuer:pitchos-auth-service}")
    private String jwtIssuer;

    private String makeToken(Long userId, String username, String role) {
        return Jwts.builder()
                .setSubject(username)
                .setIssuer(jwtIssuer)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 900_000L))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void publicSearchFilterSortPagination_withoutToken_shouldReturn200() throws Exception {
        mockMvc.perform(get("/api/v1/pitches")
                        .param("pitchType", "san_5")
                        .param("status", "hoat_dong")
                        .param("sort", "pricePerHour,asc")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].pricePerHour").value(280000.00));
    }

    @Test
    void createPitch_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/pitches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"San Test\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createPitch_asCustomerUser_shouldReturn403Forbidden() throws Exception {
        String userToken = makeToken(1L, "user01", "USER");
        String validJson = """
                {
                  "name": "San Khach Tu Tao (San 5)",
                  "pitchType": "san_5",
                  "pricePerHour": 300000.00,
                  "address": "So 10 Cau Giay, Ha Noi",
                  "status": "hoat_dong",
                  "contactPhone": "0912345678"
                }
                """;
        mockMvc.perform(post("/api/v1/pitches")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isForbidden());
    }

    @Test
    void createPitch_asChusanWithInvalidData_shouldReturn400UnifiedError() throws Exception {
        String chusanToken = makeToken(3L, "chusan01", "CHUSAN");
        String invalidJson = """
                {
                  "name": "",
                  "pitchType": "san_11",
                  "pricePerHour": 1000,
                  "address": "HN",
                  "status": "invalid",
                  "contactPhone": "123"
                }
                """;
        mockMvc.perform(post("/api/v1/pitches")
                        .header("Authorization", "Bearer " + chusanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.contactPhone").exists());
    }

    @Test
    void getPitch_notFound_shouldReturn404UnifiedError() throws Exception {
        mockMvc.perform(get("/api/v1/pitches/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void patchPitch_asChusan_shouldUpdatePartialFields() throws Exception {
        String chusanToken = makeToken(3L, "chusan01", "CHUSAN");
        mockMvc.perform(patch("/api/v1/pitches/4")
                        .header("Authorization", "Bearer " + chusanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pricePerHour\": 260000.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.pricePerHour").value(260000.00));
    }

    @Test
    void getPitchV2_shouldReturnPricingObjectAndHateoasLinks() throws Exception {
        mockMvc.perform(get("/api/v2/pitches/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricing.currency").value("VND"))
                .andExpect(jsonPath("$._links.self").value("/api/v2/pitches/1"));
    }

    @Test
    void th9Observability_correlationIdAndActuatorProbesAndBlockedEnv() throws Exception {
        mockMvc.perform(get("/api/v1/pitches/1")
                        .header("X-Correlation-ID", "trace-th9-pitch-01"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "trace-th9-pitch-01"));

        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk());

        // Endpoint nhay cam /actuator/env PHAI bi khoa (401/404, tuyet doi khong tra 200)
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().is4xxClientError());
    }
}
