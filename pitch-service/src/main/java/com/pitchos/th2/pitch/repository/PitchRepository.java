package com.pitchos.th2.pitch.repository;

import com.pitchos.th2.pitch.model.Pitch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PitchRepository extends JpaRepository<Pitch, Long>, JpaSpecificationExecutor<Pitch> {

    // TH4 Bai 3: Spring Data JPA Derived Query Methods
    List<Pitch> findByNameContainingIgnoreCase(String name);

    Page<Pitch> findByPitchTypeIgnoreCase(String pitchType, Pageable pageable);

    Page<Pitch> findByStatusIgnoreCase(String status, Pageable pageable);

    boolean existsByNameIgnoreCase(String name);
}
