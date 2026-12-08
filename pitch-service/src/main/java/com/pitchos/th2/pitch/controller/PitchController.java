package com.pitchos.th2.pitch.controller;

import com.pitchos.th2.pitch.model.Pitch;
import com.pitchos.th2.pitch.model.PitchDtos.PageResponse;
import com.pitchos.th2.pitch.model.PitchDtos.PitchPatchRequest;
import com.pitchos.th2.pitch.service.PitchStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/pitches")
@Tag(name = "Pitch API v1", description = "CRUD, PATCH, Search, Filter, Sort, Pagination cho san bong PitchOS")
public class PitchController {
    private static final Logger log = LoggerFactory.getLogger(PitchController.class);
    private final PitchStoreService pitchStoreService;

    @Value("${pitchos.test.delay.enabled:false}")
    private boolean testDelayEnabled;

    @Value("${pitchos.test.delay.ms:0}")
    private long testDelayMs;

    public PitchController(PitchStoreService pitchStoreService) {
        this.pitchStoreService = pitchStoreService;
    }

    @GetMapping
    @Operation(summary = "Lay danh sach san bong (ho tro Search, Filter, Sort, Pagination)")
    public ResponseEntity<PageResponse<Pitch>> searchPitches(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String pitchType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "id,asc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(
                pitchStoreService.search(name, pitchType, status, minPrice, maxPrice, sort, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lay chi tiet 1 san bong theo ID (co ?delayMs= cho demo Timeout TH2)")
    public ResponseEntity<Pitch> getById(
            @PathVariable Long id,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs) {

        long effectiveDelay = delayMs > 0 ? delayMs : (testDelayEnabled ? testDelayMs : 0L);
        if (effectiveDelay > 0) {
            long capped = Math.min(effectiveDelay, 15000L);
            log.warn("[TH9-10 TEST-ONLY DELAY] Pitch Service gia lap cham {} ms cho pitchId={}", capped, id);
            try {
                Thread.sleep(capped);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return ResponseEntity.ok(pitchStoreService.getByIdOrThrow(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CHUSAN', 'ADMIN')")
    @Operation(summary = "Tao moi san bong (Chi CHUSAN/ADMIN; 201 Created + Location)")
    public ResponseEntity<Pitch> create(@Valid @RequestBody Pitch pitch) {
        Pitch created = pitchStoreService.create(pitch);
        return ResponseEntity
                .created(URI.create("/api/v1/pitches/" + created.getId()))
                .body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CHUSAN', 'ADMIN')")
    @Operation(summary = "Cap nhat toan bo thong tin san bong (Chi CHUSAN/ADMIN; PUT - idempotent)")
    public ResponseEntity<Pitch> update(@PathVariable Long id, @Valid @RequestBody Pitch pitch) {
        return ResponseEntity.ok(pitchStoreService.update(id, pitch));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('CHUSAN', 'ADMIN')")
    @Operation(summary = "Cap nhat mot phan thong tin san bong (Chi CHUSAN/ADMIN; PATCH)")
    public ResponseEntity<Pitch> patch(@PathVariable Long id, @Valid @RequestBody PitchPatchRequest request) {
        return ResponseEntity.ok(pitchStoreService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CHUSAN', 'ADMIN')")
    @Operation(summary = "Xoa san bong (Chi CHUSAN/ADMIN; 204 No Content)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        pitchStoreService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
