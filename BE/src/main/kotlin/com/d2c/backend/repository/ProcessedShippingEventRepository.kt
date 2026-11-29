package com.d2c.backend.repository

import com.d2c.backend.entity.ProcessedShippingEventEntity
import org.springframework.data.jpa.repository.JpaRepository

interface ProcessedShippingEventRepository : JpaRepository<ProcessedShippingEventEntity, String>

