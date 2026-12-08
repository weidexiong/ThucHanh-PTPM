package com.pitchos.th2.pitch.service;

import com.pitchos.th2.pitch.exception.GlobalExceptionHandler.DuplicatePitchException;
import com.pitchos.th2.pitch.exception.GlobalExceptionHandler.PitchNotFoundException;
import com.pitchos.th2.pitch.model.Pitch;
import com.pitchos.th2.pitch.model.PitchDtos.PageResponse;
import com.pitchos.th2.pitch.model.PitchDtos.PitchPatchRequest;
import com.pitchos.th2.pitch.repository.PitchRepository;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class PitchStoreService {
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name", "pricePerHour", "pitchType", "status");
    private final PitchRepository pitchRepository;

    public PitchStoreService(PitchRepository pitchRepository) {
        this.pitchRepository = pitchRepository;
    }

    @PostConstruct
    public void seedInitialPitchesIfEmpty() {
        if (pitchRepository.count() > 0) {
            return;
        }
        List<Pitch> seeds = List.of(
                new Pitch(null, "San Bong Dai Hoc The Thao (San 5)", "san_5", new BigDecimal("300000.00"), "So 123 Duong Cau Giay, Ha Noi", "hoat_dong", "0901234561"),
                new Pitch(null, "San Bong My Dinh Stadium (San 7)", "san_7", new BigDecimal("500000.00"), "So 1 Le Duc Tho, Nam Tu Liem, Ha Noi", "hoat_dong", "0901234562"),
                new Pitch(null, "San Van Dong Trung Tam (San 10)", "san_10", new BigDecimal("800000.00"), "Khu Lien Hop The Thao Tay Ho, Ha Noi", "hoat_dong", "0901234563"),
                new Pitch(null, "San Mini Phuc Dien (San 5 - Dang sua)", "san_5", new BigDecimal("250000.00"), "Phuong Phuc Dien, Bac Tu Liem, Ha Noi", "bao_tri", "0901234564"),
                new Pitch(null, "San Bong Bach Khoa Arena (San 5)", "san_5", new BigDecimal("320000.00"), "So 1 Dai Co Viet, Hai Ba Trung, Ha Noi", "hoat_dong", "0901234565"),
                new Pitch(null, "San Bong Hoang Mai Park (San 7)", "san_7", new BigDecimal("480000.00"), "Duong Giai Phong, Hoang Mai, Ha Noi", "hoat_dong", "0901234566"),
                new Pitch(null, "San Bong Cau Giay Pro (San 5)", "san_5", new BigDecimal("280000.00"), "Dich Vong Hau, Cau Giay, Ha Noi", "hoat_dong", "0901234567"),
                new Pitch(null, "San Bong Long Bien Riverside (San 10)", "san_10", new BigDecimal("750000.00"), "Duong Nguyen Van Cu, Long Bien, Ha Noi", "bao_tri", "0901234568")
        );
        pitchRepository.saveAll(seeds);
    }

    /**
     * TH4 Bai 3: Truy van Database that bang Spring Data JPA (Specification + Pageable + Sort).
     */
    @Transactional(readOnly = true)
    public PageResponse<Pitch> search(
            String name,
            String pitchType,
            String status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Tham so page phai >= 0");
        }
        if (size <= 0 || size > 100) {
            throw new IllegalArgumentException("Tham so size phai nam trong khoang 1..100");
        }

        Pageable pageable = PageRequest.of(page, size, parseSort(sort));
        Specification<Pitch> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (name != null && !name.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + name.trim().toLowerCase() + "%"));
            }
            if (pitchType != null && !pitchType.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("pitchType")), pitchType.trim().toLowerCase()));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("status")), status.trim().toLowerCase()));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("pricePerHour"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("pricePerHour"), maxPrice));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Pitch> result = pitchRepository.findAll(spec, pageable);
        return new PageResponse<>(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    private Sort parseSort(String sort) {
        String field = "id";
        Sort.Direction direction = Sort.Direction.ASC;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            field = parts[0].trim();
            if (parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())) {
                direction = Sort.Direction.DESC;
            }
        }
        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new IllegalArgumentException(
                    "Truong sort khong hop le: " + field + " (ho tro: id, name, pricePerHour, pitchType, status)");
        }
        return Sort.by(direction, field);
    }

    @Transactional(readOnly = true)
    public Pitch getByIdOrThrow(Long id) {
        return pitchRepository.findById(id)
                .orElseThrow(() -> new PitchNotFoundException(id));
    }

    @Transactional
    public Pitch create(Pitch pitch) {
        if (pitchRepository.existsByNameIgnoreCase(pitch.getName().trim())) {
            throw new DuplicatePitchException(pitch.getName());
        }
        pitch.setId(null);
        return pitchRepository.save(pitch);
    }

    @Transactional
    public Pitch update(Long id, Pitch updated) {
        Pitch existing = getByIdOrThrow(id);
        existing.setName(updated.getName());
        existing.setPitchType(updated.getPitchType());
        existing.setPricePerHour(updated.getPricePerHour());
        existing.setAddress(updated.getAddress());
        existing.setStatus(updated.getStatus());
        existing.setContactPhone(updated.getContactPhone());
        return pitchRepository.save(existing);
    }

    @Transactional
    public Pitch patch(Long id, PitchPatchRequest req) {
        Pitch existing = getByIdOrThrow(id);
        if (req.getName() != null) existing.setName(req.getName());
        if (req.getPitchType() != null) existing.setPitchType(req.getPitchType());
        if (req.getPricePerHour() != null) existing.setPricePerHour(req.getPricePerHour());
        if (req.getAddress() != null) existing.setAddress(req.getAddress());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        if (req.getContactPhone() != null) existing.setContactPhone(req.getContactPhone());
        return pitchRepository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        if (!pitchRepository.existsById(id)) {
            throw new PitchNotFoundException(id);
        }
        pitchRepository.deleteById(id);
    }
}
