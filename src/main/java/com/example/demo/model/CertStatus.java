package com.example.demo.model;

public enum CertStatus {
    MISSING("待补充", "err"),
    UPLOADED("已上传", "ok"),
    PENDING("审核中", "warn"),
    PASS("已通过", "ok"),
    REJECT("已驳回", "err");

    private final String label;
    private final String badge;

    CertStatus(String label, String badge) {
        this.label = label;
        this.badge = badge;
    }

    public String getLabel() { return label; }
    public String getBadge() { return badge; }
}
