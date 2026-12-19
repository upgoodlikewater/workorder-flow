package com.example.workorder.common;

/**
 * 工单状态 + 合法流转规则。
 *
 * <pre>
 * PENDING 待处理  -> PROCESSING 处理中 / CLOSED 已关闭
 * PROCESSING 处理中 -> RESOLVED 已解决 / CLOSED 已关闭
 * RESOLVED 已解决 -> CLOSED 已关闭
 * CLOSED 已关闭   -> 无（终态）
 * </pre>
 *
 * <p>状态机的合法性集中在这个枚举里判断，业务代码不再散落 if/else。</p>
 */
public enum OrderStatus {

    PENDING("待处理"),
    PROCESSING("处理中"),
    RESOLVED("已解决"),
    CLOSED("已关闭");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 当前状态是否允许流转到目标状态。
     */
    public boolean canTransitTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == PROCESSING || target == CLOSED;
            case PROCESSING -> target == RESOLVED || target == CLOSED;
            case RESOLVED -> target == CLOSED;
            case CLOSED -> false;
        };
    }
}
