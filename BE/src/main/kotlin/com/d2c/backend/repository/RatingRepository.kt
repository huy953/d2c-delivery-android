package com.d2c.backend.repository

import com.d2c.backend.entity.RatingEntity
import org.springframework.data.jpa.repository.JpaRepository

interface RatingRepository : JpaRepository<RatingEntity, Long> {
    fun existsByOrderOrderId(orderId: String): Boolean
    fun findByOrderOrderId(orderId: String): RatingEntity?
}

