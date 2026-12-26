package com.example.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_provider")
public class Provider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long shopUserId;

    private String name;

    private String fosterType;   // 家庭寄养 / 门店寄养

    private String address;

    @Column(length = 600)
    private String intro;

    private Double rating;

    private Integer reviewCount;

    private Integer dailyLimit;

    private Integer responseMin;

    private String contact;

    private String phone;

    private String coverText;

    private Double distanceKm;

    /** 店铺纬度，用于按宠主当前位置计算真实距离 */
    private Double latitude;

    /** 店铺经度 */
    private Double longitude;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CertStatus certStatus;

    private LocalDateTime submittedAt;

    private LocalDateTime auditedAt;

    public Provider() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getShopUserId() { return shopUserId; }
    public void setShopUserId(Long shopUserId) { this.shopUserId = shopUserId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getFosterType() { return fosterType; }
    public void setFosterType(String fosterType) { this.fosterType = fosterType; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getIntro() { return intro; }
    public void setIntro(String intro) { this.intro = intro; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }
    public Integer getDailyLimit() { return dailyLimit; }
    public void setDailyLimit(Integer dailyLimit) { this.dailyLimit = dailyLimit; }
    public Integer getResponseMin() { return responseMin; }
    public void setResponseMin(Integer responseMin) { this.responseMin = responseMin; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCoverText() { return coverText; }
    public void setCoverText(String coverText) { this.coverText = coverText; }
    public Double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Double distanceKm) { this.distanceKm = distanceKm; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public CertStatus getCertStatus() { return certStatus; }
    public void setCertStatus(CertStatus certStatus) { this.certStatus = certStatus; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getAuditedAt() { return auditedAt; }
    public void setAuditedAt(LocalDateTime auditedAt) { this.auditedAt = auditedAt; }

    public boolean isApproved() {
        return certStatus == CertStatus.PASS;
    }
}
