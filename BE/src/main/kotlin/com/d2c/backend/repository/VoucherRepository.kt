package com.d2c.backend.repository

import com.d2c.backend.entity.VoucherEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface VoucherRepository : JpaRepository<VoucherEntity, String> {

    @Query("SELECT v FROM VoucherEntity v WHERE v.expiryDate >= :today AND v.usedCount < v.maxUsage")
    fun findAvailableVouchers(@Param("today") today: LocalDate): List<VoucherEntity>

    /**
     * Trừ lượt sử dụng voucher nguyên tử (atomic) ngay trong câu UPDATE SQL,
     * tránh race condition khi nhiều khách đặt đơn cùng lúc với mã cuối cùng.
     */
    @Modifying
    @Query(
        """
        UPDATE VoucherEntity v
        SET v.usedCount = v.usedCount + 1
        WHERE v.code = :code
          AND v.usedCount < v.maxUsage
          AND v.expiryDate >= CURRENT_DATE
        """
    )
    fun consumeVoucherAtomically(@Param("code") code: String): Int

    /**
     * Hoàn lại 1 lượt sử dụng voucher khi đơn hàng bị hủy (đảm bảo usedCount không âm).
     */
    @Modifying
    @Query("UPDATE VoucherEntity v SET v.usedCount = v.usedCount - 1 WHERE v.code = :code AND v.usedCount > 0")
    fun refundVoucherAtomically(@Param("code") code: String): Int
}
