package com.example.demo.repo;

import com.example.demo.model.CertStatus;
import com.example.demo.model.Provider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProviderRepository extends JpaRepository<Provider, Long> {
    List<Provider> findByCertStatusOrderByRatingDesc(CertStatus status);
    Optional<Provider> findByShopUserId(Long shopUserId);
    List<Provider> findByCertStatusInOrderBySubmittedAtAsc(List<CertStatus> statuses);
    Optional<Provider> findByName(String name);
}
