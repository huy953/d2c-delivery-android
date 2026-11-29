package com.d2c.backend.config

import com.d2c.backend.entity.*
import com.d2c.backend.repository.FoodItemRepository
import com.d2c.backend.repository.StoreStatusRepository
import com.d2c.backend.repository.UserRepository
import com.d2c.backend.repository.VoucherRepository
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/**
 * Khởi tạo dữ liệu mẫu khi database còn trống, khớp 100% với mock data bên Android FE.
 */
@Component
class DataSeeder(
    private val userRepository: UserRepository,
    private val foodItemRepository: FoodItemRepository,
    private val voucherRepository: VoucherRepository,
    private val storeStatusRepository: StoreStatusRepository,
    private val passwordEncoder: PasswordEncoder
) : ApplicationRunner {

    @Transactional
    override fun run(args: ApplicationArguments) {
        seedUsers()
        seedMenu()
        seedVouchers()
        seedStoreStatus()
    }

    private fun seedUsers() {
        if (userRepository.count() > 0L) return

        val barista = UserEntity(
            username = "barista",
            passwordHash = passwordEncoder.encode("123456"),
            fullName = "Barista Quán",
            phone = "0900000001",
            address = "Tại quán",
            role = UserRole.BARISTA
        )
        val customer = UserEntity(
            username = "khach",
            passwordHash = passwordEncoder.encode("123456"),
            fullName = "Khách Hàng",
            phone = "0900000002",
            address = "TP.HCM",
            role = UserRole.USER
        )
        userRepository.saveAll(listOf(barista, customer))
    }

    private fun seedMenu() {
        if (foodItemRepository.count() > 0L) return

        val items = listOf(
            createFoodItem(
                id = "1",
                category = "Cà phê",
                name = "Cappuccino Nóng",
                description = "Cà phê Espresso đậm vị pha cùng sữa tươi đánh bọt dày mịn.",
                basePrice = 45000,
                sizes = listOf(
                    Triple("s1", "Size S (Nhỏ)", 0),
                    Triple("s2", "Size M (Vừa)", 6000),
                    Triple("s3", "Size L (Lớn)", 12000)
                ),
                toppings = listOf(
                    Triple("t1", "Thêm 1 Shot Espresso", 10000),
                    Triple("t2", "Sốt Caramel", 8000),
                    Triple("t3", "Kem sữa béo (Macchiato)", 10000)
                )
            ),
            createFoodItem(
                id = "2",
                category = "Cà phê",
                name = "Bạc Xỉu Đá",
                description = "Cà phê phin nguyên chất pha với nhiều sữa tươi và sữa đặc béo ngọt.",
                basePrice = 35000,
                sizes = listOf(
                    Triple("s1", "Size M (Vừa)", 0),
                    Triple("s2", "Size L (Lớn)", 6000)
                ),
                toppings = listOf(
                    Triple("t1", "Thêm 1 Shot Espresso", 10000),
                    Triple("t4", "Thạch cà phê", 7000)
                )
            ),
            createFoodItem(
                id = "3",
                category = "Cà phê",
                name = "Americano Lạnh",
                description = "Cà phê Espresso pha loãng với nhiều nước, vị thanh nhẹ ít chua.",
                basePrice = 39000,
                sizes = listOf(
                    Triple("s1", "Size M (Vừa)", 0),
                    Triple("s2", "Size L (Lớn)", 6000)
                ),
                toppings = listOf(
                    Triple("t1", "Thêm 1 Shot Espresso", 10000)
                )
            ),
            createFoodItem(
                id = "4",
                category = "Cà phê",
                name = "Hot Latte",
                description = "Cà phê pha với nhiều sữa tươi nóng, vị béo dịu và lớp bọt mỏng.",
                basePrice = 45000,
                sizes = listOf(
                    Triple("s1", "Size M (Vừa)", 0),
                    Triple("s2", "Size L (Lớn)", 7000)
                ),
                toppings = listOf(
                    Triple("t1", "Thêm 1 Shot Espresso", 10000),
                    Triple("t2", "Sốt Caramel", 8000)
                )
            ),
            createFoodItem(
                id = "5",
                category = "Cà phê",
                name = "Cà Phê Đen Đá",
                description = "Cà phê rang xay nguyên chất pha phin truyền thống, đậm đắng hậu ngọt.",
                basePrice = 29000,
                sizes = listOf(
                    Triple("s1", "Size M (Vừa)", 0),
                    Triple("s2", "Size L (Lớn)", 5000)
                ),
                toppings = listOf(
                    Triple("t4", "Thạch cà phê", 7000)
                )
            ),
            createFoodItem(
                id = "6",
                category = "Bánh ngọt",
                name = "Bánh Sừng Bò (Croissant)",
                description = "Bánh ngàn lớp nướng giòn rụm thơm lừng hương bơ.",
                basePrice = 32000,
                sizes = listOf(
                    Triple("s1", "1 Bánh (Hâm nóng)", 0)
                ),
                toppings = listOf(
                    Triple("t7", "Sốt sô-cô-la chấm kèm", 8000)
                )
            ),
            createFoodItem(
                id = "7",
                category = "Bánh ngọt",
                name = "Tiramisu Cà Phê",
                description = "Bánh lạnh mềm mịn đậm vị cà phê Espresso và bột cacao.",
                basePrice = 42000,
                sizes = listOf(
                    Triple("s1", "1 Phần tiêu chuẩn", 0)
                ),
                toppings = emptyList()
            )
        )

        foodItemRepository.saveAll(items)
    }

    private fun createFoodItem(
        id: String,
        category: String,
        name: String,
        description: String,
        basePrice: Int,
        sizes: List<Triple<String, String, Int>>,
        toppings: List<Triple<String, String, Int>>
    ): FoodItemEntity {
        val food = FoodItemEntity(
            id = id,
            category = category,
            name = name,
            description = description,
            basePrice = basePrice
        )
        sizes.forEach { (code, optionName, extraPrice) ->
            food.addOption(
                FoodOptionEntity(
                    foodItem = food,
                    optionType = OptionType.SIZE,
                    code = code,
                    name = optionName,
                    extraPrice = extraPrice
                )
            )
        }
        toppings.forEach { (code, optionName, extraPrice) ->
            food.addOption(
                FoodOptionEntity(
                    foodItem = food,
                    optionType = OptionType.TOPPING,
                    code = code,
                    name = optionName,
                    extraPrice = extraPrice
                )
            )
        }
        return food
    }

    private fun seedVouchers() {
        if (voucherRepository.count() > 0L) return

        val expiry = LocalDate.of(2026, 12, 31)
        val vouchers = listOf(
            VoucherEntity(
                code = "COFFEE10",
                description = "Giảm 10% tối đa 20.000đ tiền món cho đơn từ 80.000đ",
                discountType = DiscountType.PERCENT,
                discountValue = 10,
                minSubTotal = 80000,
                maxDiscount = 20000,
                maxUsage = 50,
                usedCount = 0,
                expiryDate = expiry
            ),
            VoucherEntity(
                code = "GIAM15K",
                description = "Giảm 15.000đ tiền món cho đơn từ 100.000đ",
                discountType = DiscountType.FIXED_AMOUNT,
                discountValue = 15000,
                minSubTotal = 100000,
                maxDiscount = 0,
                maxUsage = 30,
                usedCount = 0,
                expiryDate = expiry
            ),
            VoucherEntity(
                code = "KHAO20K",
                description = "Giảm 20.000đ tiền món cho đơn từ 120.000đ",
                discountType = DiscountType.FIXED_AMOUNT,
                discountValue = 20000,
                minSubTotal = 120000,
                maxDiscount = 0,
                maxUsage = 20,
                usedCount = 0,
                expiryDate = expiry
            )
        )
        voucherRepository.saveAll(vouchers)
    }

    private fun seedStoreStatus() {
        if (storeStatusRepository.count() > 0L) return
        storeStatusRepository.save(StoreStatusEntity(id = 1L, status = StoreState.OPEN, busyUntil = null))
    }
}

