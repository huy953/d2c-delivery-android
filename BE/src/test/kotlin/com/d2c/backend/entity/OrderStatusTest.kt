package com.d2c.backend.entity

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OrderStatusTest {

    @Test
    fun `NEW chi duoc chuyen sang PREPARING hoac CANCELLED`() {
        assertTrue(OrderStatus.NEW.canTransitionTo(OrderStatus.PREPARING))
        assertTrue(OrderStatus.NEW.canTransitionTo(OrderStatus.CANCELLED))

        assertFalse(OrderStatus.NEW.canTransitionTo(OrderStatus.READY))
        assertFalse(OrderStatus.NEW.canTransitionTo(OrderStatus.NEW))
    }

    @Test
    fun `PREPARING chi duoc chuyen sang READY hoac CANCELLED`() {
        assertTrue(OrderStatus.PREPARING.canTransitionTo(OrderStatus.READY))
        assertTrue(OrderStatus.PREPARING.canTransitionTo(OrderStatus.CANCELLED))

        assertFalse(OrderStatus.PREPARING.canTransitionTo(OrderStatus.NEW))
        assertFalse(OrderStatus.PREPARING.canTransitionTo(OrderStatus.PREPARING))
    }

    @Test
    fun `READY va CANCELLED la trang thai cuoi khong the chuyen tiep`() {
        OrderStatus.entries.forEach { target ->
            assertFalse(OrderStatus.READY.canTransitionTo(target))
            assertFalse(OrderStatus.CANCELLED.canTransitionTo(target))
        }
    }
}

