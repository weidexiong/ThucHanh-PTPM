package com.pitchos.th2.pitch.controller;

import com.pitchos.th2.pitch.model.Pitch;
import com.pitchos.th2.pitch.service.PitchStoreService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/pitches")
public class PitchController {
    private static final Logger log = LoggerFactory.getLogger(PitchController.class);
    private final PitchStoreService pitchStoreService;

    public PitchController(PitchStoreService pitchStoreService) {
        this.pitchStoreService = pitchStoreService;
    }

    @GetMapping
    public List<Pitch> getAll() {
        return pitchStoreService.findAll();
    }

    /**
     * Lay thong tin san theo ID.
     * Ho tro query param delayMs (chi dung de demo Bai 4.2 - Timeout, vi du ?delayMs=5000).
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getById(
            @PathVariable Long id,
            @RequestParam(name = "delayMs", defaultValue = "0") long delayMs) {

        if (delayMs > 0) {
            long capped = Math.min(delayMs, 15000L);
            log.warn("[TH2 DEMO TIMEOUT] Pitch Service gia lap phan hoi cham {} ms cho pitchId={}", capped, id);
            try {
                Thread.sleep(capped);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        return pitchStoreService.findById(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> {
                    Map<String, Object> err = new LinkedHashMap<>();
                    err.put("timestamp", Instant.now().toString());
                    err.put("status", 404);
                    err.put("error", "Not Found");
                    err.put("message", "Khong tim thay san bong voi id = " + id);
                    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
                });
    }

    @PostMapping
    public ResponseEntity<Pitch> create(@Valid @RequestBody Pitch pitch) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pitchStoreService.create(pitch));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @Valid @RequestBody Pitch pitch) {
        return pitchStoreService.update(id, pitch)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("status", 404, "message", "Khong tim thay san bong voi id = " + id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        if (!pitchStoreService.delete(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("status", 404, "message", "Khong tim thay san bong voi id = " + id));
        }
        return ResponseEntity.noContent().build();
    }
}
