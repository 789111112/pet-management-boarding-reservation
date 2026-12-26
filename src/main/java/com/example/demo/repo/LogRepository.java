package com.example.demo.repo;

import com.example.demo.model.FosterLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LogRepository extends JpaRepository<FosterLog, Long> {
    List<FosterLog> findByOrderIdOrderByLogDateDesc(Long orderId);
}
