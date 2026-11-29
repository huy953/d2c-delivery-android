package com.d2c.backend.service

import com.d2c.backend.dto.StoreStatusCode
import com.d2c.backend.dto.StoreStatusResponse
import com.d2c.backend.entity.StoreState
import com.d2c.backend.entity.StoreStatusEntity
import com.d2c.backend.repository.StoreStatusRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class StoreService(
    private val storeStatusRepository: StoreStatusRepository
) {

    @Transactional(readOnly = true)
    fun getStatus(): StoreStatusResponse {
        val entity = storeStatusRepository.findById(1L).orElse(StoreStatusEntity())
        val effectiveCode = resolveEffectiveStatus(entity)
        val effectiveBusyUntil = if (effectiveCode == StoreStatusCode.OPEN || effectiveCode == StoreStatusCode.CLOSED) {
            null
        } else {
            entity.busyUntil
        }
        return StoreStatusResponse(
            status = effectiveCode,
            label = effectiveCode.label,
            busyUntil = effectiveBusyUntil
        )
    }

    @Transactional
    fun updateStatus(newStatus: StoreStatusCode): StoreStatusResponse {
        val entity = storeStatusRepository.findById(1L).orElse(StoreStatusEntity(id = 1L))
        val now = LocalDateTime.now()

        when (newStatus) {
            StoreStatusCode.OPEN -> {
                entity.status = StoreState.OPEN
                entity.busyUntil = null
                entity.busyMinutes = null
            }
            StoreStatusCode.CLOSED -> {
                entity.status = StoreState.CLOSED
                entity.busyUntil = null
                entity.busyMinutes = null
            }
            StoreStatusCode.BUSY_15, StoreStatusCode.BUSY_30, StoreStatusCode.BUSY_60 -> {
                val minutes = newStatus.busyMinutes ?: 15
                entity.status = StoreState.BUSY
                entity.busyMinutes = minutes
                entity.busyUntil = now.plusMinutes(minutes.toLong())
            }
        }

        storeStatusRepository.save(entity)
        return StoreStatusResponse(
            status = newStatus,
            label = newStatus.label,
            busyUntil = entity.busyUntil
        )
    }

    /**
     * Dùng khi khách hàng đặt đơn: trả false nếu quán ĐÃ ĐÓNG CỬA hoặc vẫn đang trong thời gian BẬN.
     */
    @Transactional(readOnly = true)
    fun canAcceptOrder(): Boolean {
        return getStatus().status == StoreStatusCode.OPEN
    }

    /**
     * Không dùng background timer: kiểm tra trực tiếp thời điểm hiện tại so với busyUntil.
     * Nếu now > busyUntil thì tự động coi như quán đã mở cửa lại (OPEN).
     */
    private fun resolveEffectiveStatus(entity: StoreStatusEntity): StoreStatusCode {
        return when (entity.status) {
            StoreState.OPEN -> StoreStatusCode.OPEN
            StoreState.CLOSED -> StoreStatusCode.CLOSED
            StoreState.BUSY -> {
                val until = entity.busyUntil
                if (until == null || LocalDateTime.now().isAfter(until)) {
                    StoreStatusCode.OPEN
                } else {
                    when (entity.busyMinutes) {
                        30 -> StoreStatusCode.BUSY_30
                        60 -> StoreStatusCode.BUSY_60
                        else -> StoreStatusCode.BUSY_15
                    }
                }
            }
        }
    }
}

