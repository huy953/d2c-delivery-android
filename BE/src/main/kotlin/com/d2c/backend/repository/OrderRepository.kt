package com.d2c.backend.repository

import com.d2c.backend.entity.OrderEntity
import org.springframework.data.jpa.repository.JpaRepository

interface OrderRepository : JpaRepository<OrderEntity, String> {
    fun findByUserIdOrderByCreatedAtDesc(userId: Long): List<OrderEntity>
    fun findAllByOrderByCreatedAtDesc(): List<OrderEntity>
    fun findByExternalShippingId(externalShippingId: String): OrderEntity?
}

