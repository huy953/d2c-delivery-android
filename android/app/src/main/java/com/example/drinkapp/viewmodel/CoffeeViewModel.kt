package com.example.drinkapp.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkapp.data.CoffeeRepository
import com.example.drinkapp.data.FoodItemUpsertRequest
import com.example.drinkapp.data.FoodOptionDto
import com.example.drinkapp.model.*
import kotlinx.coroutines.launch

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CoffeeRepository(application)

    // 1. Danh sách thực đơn (tải từ GET /menu)
    val menuList = mutableStateListOf<DrinkItem>()
    var isMenuLoading by mutableStateOf(false)
    var isRefreshing by mutableStateOf(false)
    var menuError by mutableStateOf<String?>(null)

    // 2. Giỏ hàng & Danh sách ID món yêu thích
    val cartItems = mutableStateListOf<CartItem>()
    val favoriteDrinkIds = mutableStateListOf<String>()

    // 3. Lịch sử đơn hàng đã đặt (đồng bộ với Barista)
    val baristaOrders = mutableStateListOf<BaristaOrder>().apply {
        addAll(sampleBaristaOrders)
    }

    // 4. Danh sách mã khuyến mãi (Vouchers)
    val voucherList = mutableStateListOf<Voucher>().apply {
        addAll(sampleVouchers)
    }

    // 5. Quản lý màn hình, Xác thực & Vai trò đăng nhập
    var currentScreen by mutableStateOf("LOGIN") // "LOGIN", "MAIN_TABS", "DETAIL", "CART", "CHECKOUT", "BARISTA", "SEARCH"
    var userRole by mutableStateOf("") // "USER" hoặc "BARISTA"
    var userFullName by mutableStateOf("")
    var userPhone by mutableStateOf("")
    var userAddress by mutableStateOf("")
    var isAuthLoading by mutableStateOf(false)
    var authError by mutableStateOf<String?>(null)
    var selectedNavTab by mutableIntStateOf(0)
    var selectedDrink by mutableStateOf<DrinkItem?>(null)

    // 6. Quản lý trạng thái hoạt động của Quán (mã chuẩn từ BE: OPEN, BUSY_15, BUSY_30, BUSY_60, CLOSED)
    var storeStatus by mutableStateOf("OPEN")
    var storeStatusLabel by mutableStateOf("Đang mở cửa")
    val canPlaceOrder: Boolean
        get() = storeStatus == "OPEN"

    init {
        // Nếu còn token trong SharedPreferences thì tự động vào thẳng màn hình theo role và tải dữ liệu
        val savedToken = repository.tokenStore.getToken()
        val savedRole = repository.tokenStore.getRole()
        if (savedToken != null && savedRole != null) {
            userRole = savedRole
            userFullName = repository.tokenStore.getFullName()
            userPhone = repository.tokenStore.getPhone()
            userAddress = repository.tokenStore.getAddress()
            currentScreen = if (savedRole == "BARISTA") "BARISTA" else "MAIN_TABS"
            loadMenuAndStoreStatus()
        }
    }

    fun loadMenuAndStoreStatus(
        category: String? = null,
        q: String? = null,
        isRefresh: Boolean = false
    ) {
        viewModelScope.launch {
            if (isRefresh) {
                isRefreshing = true
            } else {
                isMenuLoading = true
            }
            menuError = null

            repository.getMenu(category = category, q = q)
                .onSuccess { items ->
                    menuList.clear()
                    menuList.addAll(items.map { it.toModel() })
                }
                .onFailure { err ->
                    menuError = err.message ?: "Không thể tải thực đơn"
                }

            repository.getStoreStatus()
                .onSuccess { status ->
                    storeStatus = status.status
                    storeStatusLabel = status.label
                }

            isMenuLoading = false
            isRefreshing = false
        }
    }

    fun updateStoreStatus(statusCode: String) {
        viewModelScope.launch {
            repository.updateStoreStatus(statusCode)
                .onSuccess { resp ->
                    storeStatus = resp.status
                    storeStatusLabel = resp.label
                }
        }
    }

    fun clearAuthError() {
        authError = null
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            isAuthLoading = true
            authError = null
            repository.login(username.trim(), password)
                .onSuccess { auth ->
                    userRole = auth.role
                    userFullName = auth.fullName
                    userPhone = auth.phone
                    userAddress = auth.address
                    if (auth.role == "BARISTA") {
                        currentScreen = "BARISTA"
                    } else {
                        selectedNavTab = 0
                        currentScreen = "MAIN_TABS"
                    }
                    loadMenuAndStoreStatus()
                }
                .onFailure { err ->
                    authError = err.message ?: "Đăng nhập thất bại"
                }
            isAuthLoading = false
        }
    }

    fun register(
        username: String,
        password: String,
        fullName: String,
        phone: String,
        address: String
    ) {
        viewModelScope.launch {
            isAuthLoading = true
            authError = null
            repository.register(
                username = username.trim(),
                password = password,
                fullName = fullName.trim(),
                phone = phone.trim(),
                address = address.trim()
            )
                .onSuccess { auth ->
                    userRole = auth.role
                    userFullName = auth.fullName
                    userPhone = auth.phone
                    userAddress = auth.address
                    selectedNavTab = 0
                    currentScreen = "MAIN_TABS"
                    loadMenuAndStoreStatus()
                }
                .onFailure { err ->
                    authError = err.message ?: "Đăng ký thất bại"
                }
            isAuthLoading = false
        }
    }

    fun logout() {
        repository.logout()
        userRole = ""
        userFullName = ""
        userPhone = ""
        userAddress = ""
        authError = null
        currentScreen = "LOGIN"
    }

    fun openDrinkDetail(drink: DrinkItem) {
        selectedDrink = drink
        currentScreen = "DETAIL"
    }

    fun toggleFavorite(drinkId: String) {
        if (drinkId in favoriteDrinkIds) {
            favoriteDrinkIds.remove(drinkId)
        } else {
            favoriteDrinkIds.add(drinkId)
        }
    }

    fun addToCart(
        drink: DrinkItem,
        selectedSize: DrinkOption?,
        selectedToppings: List<DrinkOption>,
        quantity: Int,
        note: String
    ) {
        cartItems.add(
            CartItem(
                id = "cart_${System.currentTimeMillis()}",
                drink = drink,
                selectedSize = selectedSize,
                selectedToppings = selectedToppings,
                note = note,
                quantity = quantity
            )
        )
        currentScreen = "MAIN_TABS"
    }

    fun placeDeliveryOrder(
        customerName: String,
        phoneNumber: String,
        deliveryAddress: String,
        totalAmount: Int,
        appliedVoucherCode: String? = null
    ) {
        val orderDetails = cartItems.map { item ->
            OrderItemDetail(
                drinkName = item.drink.name,
                quantity = item.quantity,
                sizeAndToppings = item.optionsSummary.ifBlank { "Tiêu chuẩn" },
                note = item.note
            )
        }

        val newOrder = BaristaOrder(
            orderId = "#CF-${105 + baristaOrders.size}",
            customerName = customerName,
            customerPhone = phoneNumber,
            deliveryAddress = deliveryAddress,
            orderTime = "Vừa xong",
            status = OrderStatus.NEW,
            items = orderDetails,
            totalPrice = totalAmount
        )

        baristaOrders.add(0, newOrder)
        cartItems.clear()

        // Trừ 1 lượt sử dụng voucher nếu có
        appliedVoucherCode?.let { consumeVoucher(it) }
    }
    
    // Giả lập API gọi Shipper sang Backend / Lalamove
    fun callShipper(orderId: String) {
        val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
        if (idx != -1) {
            val currentOrder = baristaOrders[idx]
            baristaOrders[idx] = currentOrder.copy(
                shippingStatus = ShippingStatus.SEARCHING
            )
            
            // Giả lập webhook API trả kết quả tìm thấy tài xế sau một khoảng thời gian (ở đây ta cập nhật luôn)
            baristaOrders[idx] = baristaOrders[idx].copy(
                shippingStatus = ShippingStatus.DELIVERING,
                driverName = "Tài xế AhaMove",
                driverPhone = "0900.xxx.xxx",
                driverPlate = "59-X3 888.88"
            )
        }
    }
    
    fun markOrderAsDelivered(orderId: String) {
        val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
        if (idx != -1) {
            baristaOrders[idx] = baristaOrders[idx].copy(
                shippingStatus = ShippingStatus.DELIVERED
            )
        }
    }

    // Trừ lượt dùng voucher khi đặt đơn thành công
    fun consumeVoucher(code: String) {
        val idx = voucherList.indexOfFirst { it.code.equals(code, ignoreCase = true) }
        if (idx != -1) {
            val current = voucherList[idx]
            if (current.remainingUsage > 0) {
                voucherList[idx] = current.copy(remainingUsage = current.remainingUsage - 1)
            }
        }
    }

    // Đặt lại đơn hàng cũ chỉ với 1 bấm
    fun reorder(order: BaristaOrder) {
        order.items.forEach { item ->
            val matchedDrink = menuList.find { it.name == item.drinkName } ?: sampleMenuData.first()
            val cartItem = CartItem(
                id = "cart_${System.currentTimeMillis()}_${(100..999).random()}",
                drink = matchedDrink,
                selectedSize = matchedDrink.sizes.firstOrNull(),
                selectedToppings = emptyList(),
                note = item.note,
                quantity = item.quantity
            )
            cartItems.add(cartItem)
        }
        selectedNavTab = 2 // Chuyển sang Tab Giỏ hàng
        currentScreen = "MAIN_TABS"
    }

    // Khách hàng tự hủy đơn khi đơn vẫn ở trạng thái Mới (NEW)
    fun cancelCustomerOrder(orderId: String, reason: String) {
        val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
        if (idx != -1) {
            baristaOrders[idx] = baristaOrders[idx].copy(
                status = OrderStatus.CANCELLED,
                cancelReason = "Khách hủy: $reason"
            )
        }
    }

    // Thêm sản phẩm mới vào kho món ăn/đồ uống qua POST /menu
    fun addNewDrink(
        name: String,
        category: String,
        price: Int,
        description: String
    ) {
        viewModelScope.launch {
            val request = FoodItemUpsertRequest(
                category = category.ifBlank { "Cà phê" },
                name = name.trim(),
                description = description.ifBlank { "Thức uống thơm ngon được chế biến từ nguyên liệu tươi mới." },
                basePrice = price,
                sizes = listOf(
                    FoodOptionDto("s1", "Size M (Vừa)", 0),
                    FoodOptionDto("s2", "Size L (Lớn)", 6000)
                ),
                toppings = listOf(
                    FoodOptionDto("t1", "Thêm 1 Shot Espresso", 10000)
                ),
                isAvailable = true
            )
            repository.createMenuItem(request)
                .onSuccess { created ->
                    menuList.add(created.toModel())
                }
        }
    }

    // Bật/tắt trạng thái còn hàng qua PATCH /menu/{id}/availability
    fun toggleMenuAvailability(foodId: String, isAvailable: Boolean) {
        viewModelScope.launch {
            repository.updateAvailability(foodId, isAvailable)
                .onSuccess { updated ->
                    val idx = menuList.indexOfFirst { it.id == foodId }
                    if (idx != -1) {
                        menuList[idx] = updated.toModel()
                    }
                }
        }
    }

    // Thêm mã khuyến mãi (Voucher) mới
    fun addNewVoucher(
        code: String,
        description: String,
        discountType: DiscountType,
        discountValue: Int,
        minSubTotal: Int,
        maxDiscount: Int,
        maxUsage: Int
    ) {
        val newVoucher = Voucher(
            code = code.trim().uppercase(),
            description = description.ifBlank { "Mã giảm giá do quán phát hành" },
            discountType = discountType,
            discountValue = discountValue,
            minSubTotal = minSubTotal,
            maxDiscount = maxDiscount,
            remainingUsage = maxUsage,
            expiryDate = "31/12/2026"
        )
        voucherList.add(0, newVoucher)
    }
}