package com.example.demo.model;

public enum Role {
    OWNER("宠主"), SHOP("服务商"), ADMIN("平台管理员");

    private final String label;

    Role(String label) { this.label = label; }

    public String getLabel() { return label; }
}
