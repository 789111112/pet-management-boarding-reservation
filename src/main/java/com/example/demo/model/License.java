package com.example.demo.model;

import jakarta.persistence.*;

@Entity
@Table(name = "t_license")
public class License {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long providerId;

    private String type;    // BIZ / EPI / VET / SITE / FIRE

    private String name;

    private String issuer;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CertStatus status;

    private String fileUrl;

    @Column(length = 300)
    private String note;

    public License() {
    }

    public License(Long providerId, String type, String name, String issuer, CertStatus status) {
        this.providerId = providerId;
        this.type = type;
        this.name = name;
        this.issuer = issuer;
        this.status = status;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }
    public CertStatus getStatus() { return status; }
    public void setStatus(CertStatus status) { this.status = status; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
