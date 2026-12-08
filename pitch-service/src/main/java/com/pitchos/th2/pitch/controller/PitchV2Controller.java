package com.pitchos.th2.pitch.controller;

import com.pitchos.th2.pitch.model.Pitch;
import com.pitchos.th2.pitch.model.PitchDtos.PageResponse;
import com.pitchos.th2.pitch.model.PitchDtos.PitchV2Response;
import com.pitchos.th2.pitch.service.PitchStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * TH3 Giai doan 5 (API Versioning) + Challenge 4 (HATEOAS _links).
 * Giu nguyen /api/v1/pitches cho client cu; /api/v2/pitches tien hoa cau truc pricing va _links.
 */
@RestController
@RequestMapping("/api/v2/pitches")
@Tag(name = "Pitch API v2 (Versioning + HATEOAS)", description = "Phien ban v2 minh hoa API Evolution & Backward Compatibility")
public class PitchV2Controller {
    private final PitchStoreService pitchStoreService;

    public PitchV2Controller(PitchStoreService pitchStoreService) {
        this.pitchStoreService = pitchStoreService;
    }

    @GetMapping
    @Operation(summary = "Lay danh sach san bong phien ban v2 (kem pricing object va _links HATEOAS)")
    public ResponseEntity<PageResponse<PitchV2Response>> getAllV2(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String pitchType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "id,asc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        PageResponse<Pitch> v1Page = pitchStoreService.search(
                name, pitchType, status, minPrice, maxPrice, sort, page, size);
        List<PitchV2Response> v2Content = v1Page.getContent().stream()
                .map(PitchV2Response::from)
                .toList();

        return ResponseEntity.ok(new PageResponse<>(
                v2Content, v1Page.getPage(), v1Page.getSize(),
                v1Page.getTotalElements(), v1Page.getTotalPages()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lay chi tiet 1 san bong phien ban v2 (kem pricing object va _links HATEOAS)")
    public ResponseEntity<PitchV2Response> getByIdV2(@PathVariable Long id) {
        return ResponseEntity.ok(PitchV2Response.from(pitchStoreService.getByIdOrThrow(id)));
    }
}
