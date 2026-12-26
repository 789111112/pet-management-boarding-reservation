package com.example.demo.repo;

import com.example.demo.model.Sku;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkuRepository extends JpaRepository<Sku, Long> {
    List<Sku> findByProviderIdOrderByIdAsc(Long providerId);
    List<Sku> findByProviderIdAndEnabledTrueOrderByPriceAsc(Long providerId);
}
