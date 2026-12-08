package com.pitchos.th2.pitch.service;

import com.pitchos.th2.pitch.model.Pitch;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class PitchStoreService {
    private final Map<Long, Pitch> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(0);

    public PitchStoreService() {
        create(new Pitch(null, "San Bong Dai Hoc The Thao (San 5)", "san_5",
                new BigDecimal("300000.00"), "So 123 Duong Cau Giay, Ha Noi", "hoat_dong"));
        create(new Pitch(null, "San Bong My Dinh Stadium (San 7)", "san_7",
                new BigDecimal("500000.00"), "So 1 Le Duc Tho, Nam Tu Liem, Ha Noi", "hoat_dong"));
        create(new Pitch(null, "San Van Dong Trung Tam (San 10)", "san_10",
                new BigDecimal("800000.00"), "Khu Lien Hop The Thao Tay Ho, Ha Noi", "hoat_dong"));
        create(new Pitch(null, "San Mini Phuc Dien (San 5 - Dang sua)", "san_5",
                new BigDecimal("250000.00"), "Phuong Phuc Dien, Bac Tu Liem, Ha Noi", "bao_tri"));
    }

    public List<Pitch> findAll() {
        List<Pitch> list = new ArrayList<>(store.values());
        list.sort(Comparator.comparing(Pitch::getId));
        return list;
    }

    public Optional<Pitch> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    public Pitch create(Pitch pitch) {
        long id = seq.incrementAndGet();
        pitch.setId(id);
        store.put(id, pitch);
        return pitch;
    }

    public Optional<Pitch> update(Long id, Pitch updated) {
        if (!store.containsKey(id)) {
            return Optional.empty();
        }
        updated.setId(id);
        store.put(id, updated);
        return Optional.of(updated);
    }

    public boolean delete(Long id) {
        return store.remove(id) != null;
    }
}
