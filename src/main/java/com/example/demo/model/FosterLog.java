package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_log")
public class FosterLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;

    private LocalDate logDate;

    @Column(length = 600)
    private String content;

    @Column(length = 900)
    private String images;

    private LocalDateTime createdAt;

    public FosterLog() {
    }

    public FosterLog(Long orderId, LocalDate logDate, String content, String images) {
        this.orderId = orderId;
        this.logDate = logDate;
        this.content = content;
        this.images = images;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public LocalDate getLogDate() { return logDate; }
    public void setLogDate(LocalDate logDate) { this.logDate = logDate; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getImages() { return images; }
    public void setImages(String images) { this.images = images; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String[] getImageList() {
        if (images == null || images.isBlank()) {
            return new String[0];
        }
        return images.split(",");
    }
}
