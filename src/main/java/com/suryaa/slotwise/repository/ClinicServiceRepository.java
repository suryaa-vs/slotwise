package com.suryaa.slotwise.repository;

import com.suryaa.slotwise.entity.ClinicService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClinicServiceRepository
        extends JpaRepository<ClinicService, Long> {

    List<ClinicService> findByActiveTrue();
}