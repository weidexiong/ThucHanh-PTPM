package com.pitchos.th2.pitch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class PitchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void searchFilterSortPagination_shouldReturnMetadataAndSortedResult() throws Exception {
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
    void createPitch_withInvalidData_shouldReturn400UnifiedError() throws Exception {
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/v1/pitches"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.pitchType").exists())
                .andExpect(jsonPath("$.fieldErrors.pricePerHour").exists())
                .andExpect(jsonPath("$.fieldErrors.contactPhone").exists());
    }

    @Test
    void getPitch_notFound_shouldReturn404UnifiedError() throws Exception {
        mockMvc.perform(get("/api/v1/pitches/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/pitches/999999"));
    }

    @Test
    void patchPitch_shouldUpdatePartialFields() throws Exception {
        mockMvc.perform(patch("/api/v1/pitches/4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pricePerHour\": 260000.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.pricePerHour").value(260000.00))
                .andExpect(jsonPath("$.status").value("bao_tri"));
    }

    @Test
    void getPitchV2_shouldReturnPricingObjectAndHateoasLinks() throws Exception {
        mockMvc.perform(get("/api/v2/pitches/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricing.currency").value("VND"))
                .andExpect(jsonPath("$._links.self").value("/api/v2/pitches/1"))
                .andExpect(jsonPath("$._links.bookings").value("/api/v1/pitches/1/bookings"));
    }
}
