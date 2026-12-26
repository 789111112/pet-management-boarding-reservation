package com.example.demo.repo;

import com.example.demo.model.License;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LicenseRepository extends JpaRepository<License, Long> {
    List<License> findByProviderIdOrderByIdAsc(Long providerId);
    List<License> findByProviderIdAndType(Long providerId, String type);
}
