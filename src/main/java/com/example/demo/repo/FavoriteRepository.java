package com.example.demo.repo;

import com.example.demo.model.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {
    List<Favorite> findByOwnerId(Long ownerId);
    Optional<Favorite> findByOwnerIdAndProviderId(Long ownerId, Long providerId);
}
