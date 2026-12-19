package com.example.workorder.common;

/**
 * 工单优先级（存的是枚举名）。
 */
public enum OrderPriority {

    LOW("低"),
    MEDIUM("中"),
    HIGH("高");

    private final String label;

    OrderPriority(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (OrderPriority p : values()) {
            if (p.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
