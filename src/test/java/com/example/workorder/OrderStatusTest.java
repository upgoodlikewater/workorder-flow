package com.example.workorder;

import com.example.workorder.common.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 状态流转规则单元测试。
 */
class OrderStatusTest {

    @Test
    void pendingCanOnlyStartOrClose() {
        assertTrue(OrderStatus.PENDING.canTransitTo(OrderStatus.PROCESSING));
        assertTrue(OrderStatus.PENDING.canTransitTo(OrderStatus.CLOSED));
        assertFalse(OrderStatus.PENDING.canTransitTo(OrderStatus.RESOLVED));
        assertFalse(OrderStatus.PENDING.canTransitTo(OrderStatus.PENDING));
    }

    @Test
    void processingCanResolveOrClose() {
        assertTrue(OrderStatus.PROCESSING.canTransitTo(OrderStatus.RESOLVED));
        assertTrue(OrderStatus.PROCESSING.canTransitTo(OrderStatus.CLOSED));
        assertFalse(OrderStatus.PROCESSING.canTransitTo(OrderStatus.PENDING));
    }

    @Test
    void resolvedCanOnlyCloseAndClosedIsFinal() {
        assertTrue(OrderStatus.RESOLVED.canTransitTo(OrderStatus.CLOSED));
        assertFalse(OrderStatus.RESOLVED.canTransitTo(OrderStatus.PROCESSING));
        for (OrderStatus target : OrderStatus.values()) {
            assertFalse(OrderStatus.CLOSED.canTransitTo(target));
        }
    }
}
