package com.d2c.backend.service

import com.d2c.backend.entity.*
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.FoodItemRepository
import com.d2c.backend.repository.VoucherRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import java.time.LocalDate
import java.util.Optional

class PricingServiceTest {

    private lateinit var foodItemRepository: FoodItemRepository
    private lateinit var voucherRepository: VoucherRepository
    private lateinit var voucherService: VoucherService
    private lateinit var pricingService: PricingService

    @BeforeEach
    fun setUp() {
        foodItemRepository = Mockito.mock(FoodItemRepository::class.java)
        voucherRepository = Mockito.mock(VoucherRepository::class.java)
        voucherService = VoucherService(voucherRepository)
        pricingService = PricingService(foodItemRepository, voucherService)

        val cappuccino = FoodItemEntity(
            id = "1",
            category = "Cà phê",
            name = "Cappuccino Nóng",
            description = "Test",
            basePrice = 45000,
            isAvailable = true
        ).apply {
            addOption(FoodOptionEntity(1L, this, OptionType.SIZE, "s1", "Size S (Nhỏ)", 0))
            addOption(FoodOptionEntity(2L, this, OptionType.SIZE, "s2", "Size M (Vừa)", 5000))
            addOption(FoodOptionEntity(3L, this, OptionType.TOPPING, "t1", "Thêm 1 Shot Espresso", 10000))
        }

        Mockito.`when`(foodItemRepository.findById("1")).thenReturn(Optional.of(cappuccino))
    }

    @Test
    fun `ma PERCENT co tran maxDiscount chi giam toi da theo tran`() {
        val voucher = VoucherEntity(
            code = "COFFEE10",
            description = "Giảm 10% tối đa 20k",
            discountType = DiscountType.PERCENT,
            discountValue = 10,
            minSubTotal = 80000,
            maxDiscount = 20000,
            maxUsage = 50,
            usedCount = 0,
            expiryDate = LocalDate.now().plusDays(10)
        )
        Mockito.`when`(voucherRepository.findById("COFFEE10")).thenReturn(Optional.of(voucher))

        // 1 ly = 45k + 5k (size) + 10k (topping) = 60k; 5 ly = 300k (10% = 30k > trần 20k)
        val result = pricingService.calculate(
            items = listOf(OrderItemInput(foodId = "1", sizeId = "s2", toppingIds = listOf("t1"), quantity = 5)),
            voucherCode = "coffee10",
            shippingFee = 15000
        )

        assertEquals(300000, result.subTotal)
        assertEquals(20000, result.discountAmount)
        assertEquals(15000, result.shippingFee)
        assertEquals(295000, result.totalPrice)
    }

    @Test
    fun `ma FIXED_AMOUNT giam dung so tien co dinh`() {
        val voucher = VoucherEntity(
            code = "GIAM15K",
            description = "Giảm 15k cho đơn từ 100k",
            discountType = DiscountType.FIXED_AMOUNT,
            discountValue = 15000,
            minSubTotal = 100000,
            maxDiscount = 0,
            maxUsage = 30,
            usedCount = 0,
            expiryDate = LocalDate.now().plusDays(10)
        )
        Mockito.`when`(voucherRepository.findById("GIAM15K")).thenReturn(Optional.of(voucher))

        // 2 ly * (45k + 5k) = 100k
        val result = pricingService.calculate(
            items = listOf(OrderItemInput(foodId = "1", sizeId = "s2", quantity = 2)),
            voucherCode = "GIAM15K",
            shippingFee = 20000
        )

        assertEquals(100000, result.subTotal)
        assertEquals(15000, result.discountAmount)
        assertEquals(105000, result.totalPrice)
    }

    @Test
    fun `chua du don toi thieu thi nem loi VOUCHER_MIN_SUBTOTAL`() {
        val voucher = VoucherEntity(
            code = "KHAO20K",
            description = "Giảm 20k cho đơn từ 120k",
            discountType = DiscountType.FIXED_AMOUNT,
            discountValue = 20000,
            minSubTotal = 120000,
            maxDiscount = 0,
            maxUsage = 20,
            usedCount = 0,
            expiryDate = LocalDate.now().plusDays(10)
        )
        Mockito.`when`(voucherRepository.findById("KHAO20K")).thenReturn(Optional.of(voucher))

        // 1 ly = 45k < 120k dù phí ship 100k cũng không được tính vào minSubTotal
        val ex = assertThrows(AppException::class.java) {
            pricingService.calculate(
                items = listOf(OrderItemInput(foodId = "1", sizeId = "s1", quantity = 1)),
                voucherCode = "KHAO20K",
                shippingFee = 100000
            )
        }

        assertEquals("VOUCHER_MIN_SUBTOTAL", ex.errorCode)
    }

    @Test
    fun `giam gia chi tru vao tien mon khong bao gio an vao phi ship`() {
        val voucher = VoucherEntity(
            code = "BIG60K",
            description = "Giảm 60k mọi đơn",
            discountType = DiscountType.FIXED_AMOUNT,
            discountValue = 60000,
            minSubTotal = 0,
            maxDiscount = 0,
            maxUsage = 10,
            usedCount = 0,
            expiryDate = LocalDate.now().plusDays(10)
        )
        Mockito.`when`(voucherRepository.findById("BIG60K")).thenReturn(Optional.of(voucher))

        // Tiền món 45k, voucher 60k -> giảm tối đa 45k tiền món, vẫn phải trả đủ 25k phí ship
        val result = pricingService.calculate(
            items = listOf(OrderItemInput(foodId = "1", sizeId = "s1", quantity = 1)),
            voucherCode = "BIG60K",
            shippingFee = 25000
        )

        assertEquals(45000, result.subTotal)
        assertEquals(45000, result.discountAmount)
        assertEquals(25000, result.shippingFee)
        assertEquals(25000, result.totalPrice)
    }
}

