package com.example.demo.model;

public enum OrderStatus {
    PENDING_CONFIRM("待确认"),
    PENDING_PAY("待支付"),
    ONGOING("寄养进行中"),
    COMPLETED("已完成"),
    REJECTED("已拒绝"),
    CANCELLED("已取消"),
    AFTERSALE("售后中");

    private final String label;

    OrderStatus(String label) { this.label = label; }

    public String getLabel() { return label; }

    public String getBadge() {
        return switch (this) {
            case PENDING_CONFIRM -> "warn";
            case PENDING_PAY -> "warn";
            case ONGOING -> "ok";
            case COMPLETED -> "info";
            case REJECTED, CANCELLED -> "err";
            case AFTERSALE -> "err";
        };
    }
}
