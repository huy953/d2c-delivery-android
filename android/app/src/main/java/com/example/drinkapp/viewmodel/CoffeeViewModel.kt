package com.example.drinkapp.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drinkapp.data.ApiException
import com.example.drinkapp.data.CoffeeRepository
import com.example.drinkapp.data.CreateOrderItemRequest
import com.example.drinkapp.data.CreateOrderRequest
import com.example.drinkapp.data.FoodItemUpsertRequest
import com.example.drinkapp.data.FoodOptionDto
import com.example.drinkapp.data.LocationGeocoder
import com.example.drinkapp.data.OrderResponse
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

    // 4. Danh sách mã khuyến mãi (Vouchers) lấy từ GET /vouchers
    val voucherList = mutableStateListOf<Voucher>()

    // State cho màn Checkout (Báo giá ship, Validate voucher, Đặt đơn)
    var quotedShippingFee by mutableIntStateOf(0)
    var quotedDistanceKm by mutableDoubleStateOf(0.0)
    var quotedProvider by mutableStateOf("")
    var quotedLat by mutableStateOf<Double?>(null)
    var quotedLng by mutableStateOf<Double?>(null)
    var isLocationInaccurate by mutableStateOf(false)
    var isQuotingShipping by mutableStateOf(false)
    var shippingQuoteError by mutableStateOf<String?>(null)

    var isValidatingVoucher by mutableStateOf(false)
    var validatedDiscountAmount by mutableIntStateOf(0)
    var voucherValidationMessage by mutableStateOf("")
    var isVoucherValid by mutableStateOf(false)
    var appliedVoucherCode by mutableStateOf<String?>(null)

    var isPlacingOrder by mutableStateOf(false)
    var checkoutError by mutableStateOf<String?>(null)
    var lastPlacedOrder by mutableStateOf<OrderResponse?>(null)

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

            loadVouchersInternal()

            isMenuLoading = false
            isRefreshing = false
        }
    }

    private suspend fun loadVouchersInternal() {
        repository.getVouchers()
            .onSuccess { list ->
                voucherList.clear()
                voucherList.addAll(list)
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

    fun quoteShipping(deliveryAddress: String) {
        val cleanAddress = deliveryAddress.trim()
        if (cleanAddress.isEmpty()) {
            quotedShippingFee = 0
            quotedDistanceKm = 0.0
            quotedProvider = ""
            quotedLat = null
            quotedLng = null
            isLocationInaccurate = false
            shippingQuoteError = null
            return
        }
        viewModelScope.launch {
            isQuotingShipping = true
            shippingQuoteError = null

            val coords = LocationGeocoder.geocodeAddress(getApplication(), cleanAddress)
            quotedLat = coords?.first
            quotedLng = coords?.second
            isLocationInaccurate = (coords == null)

            repository.quoteShipping(cleanAddress, lat = quotedLat, lng = quotedLng)
                .onSuccess { quote ->
                    quotedShippingFee = quote.fee
                    quotedDistanceKm = quote.distanceKm
                    quotedProvider = quote.provider
                }
                .onFailure { err ->
                    shippingQuoteError = err.message ?: "Không thể tính phí giao hàng"
                }
            isQuotingShipping = false
        }
    }

    fun validateVoucher(code: String, subTotal: Int) {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isEmpty()) {
            clearVoucherValidation()
            return
        }
        viewModelScope.launch {
            isValidatingVoucher = true
            repository.validateVoucher(cleanCode, subTotal)
                .onSuccess { resp ->
                    isVoucherValid = resp.valid
                    validatedDiscountAmount = resp.discountAmount
                    voucherValidationMessage = resp.message
                    appliedVoucherCode = if (resp.valid) cleanCode else null
                }
                .onFailure { err ->
                    isVoucherValid = false
                    validatedDiscountAmount = 0
                    voucherValidationMessage = err.message ?: "Không kiểm tra được mã giảm giá"
                    appliedVoucherCode = null
                }
            isValidatingVoucher = false
        }
    }

    fun clearVoucherValidation() {
        isVoucherValid = false
        validatedDiscountAmount = 0
        voucherValidationMessage = ""
        appliedVoucherCode = null
    }

    fun clearCheckoutError() {
        checkoutError = null
    }

    fun placeDeliveryOrder(
        customerName: String,
        phoneNumber: String,
        deliveryAddress: String,
        voucherCode: String? = null
    ) {
        viewModelScope.launch {
            isPlacingOrder = true
            checkoutError = null

            val requestItems = cartItems.map { item ->
                CreateOrderItemRequest(
                    foodId = item.drink.id,
                    sizeId = item.selectedSize?.id,
                    toppingIds = item.selectedToppings.map { it.id },
                    quantity = item.quantity,
                    note = item.note
                )
            }
            val request = CreateOrderRequest(
                customerName = customerName.trim(),
                customerPhone = phoneNumber.trim(),
                deliveryAddress = deliveryAddress.trim(),
                lat = quotedLat,
                lng = quotedLng,
                voucherCode = voucherCode?.trim()?.takeIf { it.isNotEmpty() },
                items = requestItems
            )

            repository.createOrder(request)
                .onSuccess { orderResp ->
                    baristaOrders.add(0, orderResp.toBaristaOrder())
                    cartItems.clear()
                    clearVoucherValidation()
                    lastPlacedOrder = orderResp
                    loadVouchersInternal()
                }
                .onFailure { err ->
                    val apiErr = err as? ApiException
                    checkoutError = when (apiErr?.errorCode) {
                        "STORE_UNAVAILABLE" -> apiErr.message.ifBlank { "Quán hiện đang bận hoặc đã đóng cửa, không thể đặt đơn." }
                        "VOUCHER_EXHAUSTED" -> apiErr.message.ifBlank { "Mã giảm giá đã hết lượt sử dụng hoặc hết hạn." }
                        "SIZE_REQUIRED" -> apiErr.message.ifBlank { "Vui lòng chọn size cho món." }
                        else -> err.message ?: "Đặt hàng thất bại, vui lòng thử lại."
                    }
                }
            isPlacingOrder = false
        }
    }

    fun acknowledgeOrderSuccess() {
        lastPlacedOrder = null
        selectedNavTab = 3 // Chuyển sang tab Đơn hàng (ProfileScreen)
        currentScreen = "MAIN_TABS"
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