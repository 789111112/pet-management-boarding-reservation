package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_review")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;

    private Long providerId;

    private Long ownerId;

    private Integer rating;

    @Column(length = 400)
    private String content;

    @Column(length = 400)
    private String reply;

    private LocalDateTime createdAt;

    public Review() {
    }

    public Review(Long orderId, Long providerId, Long ownerId, Integer rating, String content, String reply) {
        this.orderId = orderId;
        this.providerId = providerId;
        this.ownerId = ownerId;
        this.rating = rating;
        this.content = content;
        this.reply = reply;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getStars() {
        int r = rating == null ? 0 : rating;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            sb.append(i < r ? "★" : "☆");
        }
        return sb.toString();
    }
}
