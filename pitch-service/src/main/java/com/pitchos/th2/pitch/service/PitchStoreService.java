package com.pitchos.th2.pitch.service;

import com.pitchos.th2.pitch.exception.GlobalExceptionHandler.DuplicatePitchException;
import com.pitchos.th2.pitch.exception.GlobalExceptionHandler.PitchNotFoundException;
import com.pitchos.th2.pitch.model.Pitch;
import com.pitchos.th2.pitch.model.PitchDtos.PageResponse;
import com.pitchos.th2.pitch.model.PitchDtos.PitchPatchRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class PitchStoreService {
    private final Map<Long, Pitch> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(0);

    public PitchStoreService() {
        // Nap 8 san bong mau PitchOS de minh hoa Search, Filter, Sort va Pagination (page=0&size=5 -> 2 trang)
        seed("San Bong Dai Hoc The Thao (San 5)", "san_5", "300000.00", "So 123 Duong Cau Giay, Ha Noi", "hoat_dong", "0901234561");
        seed("San Bong My Dinh Stadium (San 7)", "san_7", "500000.00", "So 1 Le Duc Tho, Nam Tu Liem, Ha Noi", "hoat_dong", "0901234562");
        seed("San Van Dong Trung Tam (San 10)", "san_10", "800000.00", "Khu Lien Hop The Thao Tay Ho, Ha Noi", "hoat_dong", "0901234563");
        seed("San Mini Phuc Dien (San 5 - Dang sua)", "san_5", "250000.00", "Phuong Phuc Dien, Bac Tu Liem, Ha Noi", "bao_tri", "0901234564");
        seed("San Bong Bach Khoa Arena (San 5)", "san_5", "320000.00", "So 1 Dai Co Viet, Hai Ba Trung, Ha Noi", "hoat_dong", "0901234565");
        seed("San Bong Hoang Mai Park (San 7)", "san_7", "480000.00", "Duong Giai Phong, Hoang Mai, Ha Noi", "hoat_dong", "0901234566");
        seed("San Bong Cau Giay Pro (San 5)", "san_5", "280000.00", "Dich Vong Hau, Cau Giay, Ha Noi", "hoat_dong", "0901234567");
        seed("San Bong Long Bien Riverside (San 10)", "san_10", "750000.00", "Duong Nguyen Van Cu, Long Bien, Ha Noi", "bao_tri", "0901234568");
    }

    private void seed(String name, String type, String price, String address, String status, String phone) {
        long id = seq.incrementAndGet();
        store.put(id, new Pitch(id, name, type, new BigDecimal(price), address, status, phone));
    }

    /**
     * TH3 Giai doan 4: Search (name) + Filter (pitchType, status, minPrice, maxPrice) + Sort + Pagination.
     */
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

        List<Pitch> filtered = store.values().stream()
                .filter(p -> name == null || name.isBlank()
                        || p.getName().toLowerCase().contains(name.trim().toLowerCase()))
                .filter(p -> pitchType == null || pitchType.isBlank()
                        || p.getPitchType().equalsIgnoreCase(pitchType.trim()))
                .filter(p -> status == null || status.isBlank()
                        || p.getStatus().equalsIgnoreCase(status.trim()))
                .filter(p -> minPrice == null || p.getPricePerHour().compareTo(minPrice) >= 0)
                .filter(p -> maxPrice == null || p.getPricePerHour().compareTo(maxPrice) <= 0)
                .sorted(buildComparator(sort))
                .collect(Collectors.toList());

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        int fromIndex = page * size;
        List<Pitch> pageContent = fromIndex >= filtered.size()
                ? Collections.emptyList()
                : filtered.subList(fromIndex, Math.min(fromIndex + size, filtered.size()));

        return new PageResponse<>(pageContent, page, size, totalElements, totalPages);
    }

    private Comparator<Pitch> buildComparator(String sort) {
        String field = "id";
        boolean desc = false;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            field = parts[0].trim();
            if (parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())) {
                desc = true;
            }
        }

        Comparator<Pitch> comparator = switch (field) {
            case "name" -> Comparator.comparing(Pitch::getName, String.CASE_INSENSITIVE_ORDER);
            case "pricePerHour" -> Comparator.comparing(Pitch::getPricePerHour);
            case "pitchType" -> Comparator.comparing(Pitch::getPitchType, String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparing(Pitch::getStatus, String.CASE_INSENSITIVE_ORDER);
            case "id" -> Comparator.comparing(Pitch::getId);
            default -> throw new IllegalArgumentException(
                    "Truong sort khong hop le: " + field + " (ho tro: id, name, pricePerHour, pitchType, status)");
        };

        return desc ? comparator.reversed() : comparator;
    }

    public Pitch getByIdOrThrow(Long id) {
        Pitch pitch = store.get(id);
        if (pitch == null) {
            throw new PitchNotFoundException(id);
        }
        return pitch;
    }

    public Pitch create(Pitch pitch) {
        boolean duplicate = store.values().stream()
                .anyMatch(p -> p.getName().equalsIgnoreCase(pitch.getName().trim()));
        if (duplicate) {
            throw new DuplicatePitchException(pitch.getName());
        }
        long id = seq.incrementAndGet();
        pitch.setId(id);
        store.put(id, pitch);
        return pitch;
    }

    public Pitch update(Long id, Pitch updated) {
        if (!store.containsKey(id)) {
            throw new PitchNotFoundException(id);
        }
        updated.setId(id);
        store.put(id, updated);
        return updated;
    }

    public Pitch patch(Long id, PitchPatchRequest req) {
        Pitch existing = getByIdOrThrow(id);
        if (req.getName() != null) existing.setName(req.getName());
        if (req.getPitchType() != null) existing.setPitchType(req.getPitchType());
        if (req.getPricePerHour() != null) existing.setPricePerHour(req.getPricePerHour());
        if (req.getAddress() != null) existing.setAddress(req.getAddress());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        if (req.getContactPhone() != null) existing.setContactPhone(req.getContactPhone());
        return existing;
    }

    public void delete(Long id) {
        if (store.remove(id) == null) {
            throw new PitchNotFoundException(id);
        }
    }
}
