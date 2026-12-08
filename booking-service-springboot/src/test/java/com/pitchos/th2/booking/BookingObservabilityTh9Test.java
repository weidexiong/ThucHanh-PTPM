package com.pitchos.th2.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class BookingObservabilityTh9Test {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthProbes_livenessReadinessMetrics_shouldReturn200_andEnvBlocked() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void correlationId_shouldEchoProvidedId_andAutoGenerateWhenMissing() throws Exception {
        // Kich ban 7: giu nguyen X-Correlation-ID client gui len
        mockMvc.perform(get("/actuator/health")
                        .header("X-Correlation-ID", "trace-th9-booking-01"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "trace-th9-booking-01"));

        // Tu sinh UUID khi client khong gui header
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", not(emptyOrNullString())));
    }
}
