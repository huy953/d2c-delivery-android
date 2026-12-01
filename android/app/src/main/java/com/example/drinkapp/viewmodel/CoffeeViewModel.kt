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
import com.example.drinkapp.data.OrderNotificationHelper
import com.example.drinkapp.data.OrderResponse
import com.example.drinkapp.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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

    // 3. Lịch sử đơn hàng đã đặt (tải từ GET /orders)
    val baristaOrders = mutableStateListOf<BaristaOrder>()
    var isOrdersLoading by mutableStateOf(false)
    var orderActionError by mutableStateOf<String?>(null)
    var reorderWarningMessage by mutableStateOf<String?>(null)

    private val lastKnownOrderStates = mutableMapOf<String, Pair<OrderStatus, ShippingStatus>>()
    private var hasLoadedOrdersOnce = false
    private var orderPollingJob: Job? = null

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
            loadOrdersInternal()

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
                    startOrderPolling()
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
                    startOrderPolling()
                }
                .onFailure { err ->
                    authError = err.message ?: "Đăng ký thất bại"
                }
            isAuthLoading = false
        }
    }

    fun logout() {
        stopOrderPolling()
        repository.logout()
        baristaOrders.clear()
        lastKnownOrderStates.clear()
        hasLoadedOrdersOnce = false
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
                    startOrderPolling()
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
    
    // (Barista) Tạo mã khuyến mãi mới qua POST /vouchers rồi tải lại danh sách từ GET /vouchers
    fun addNewVoucher(
        code: String,
        description: String,
        discountType: DiscountType,
        discountValue: Int,
        minSubTotal: Int,
        maxDiscount: Int,
        maxUsage: Int
    ) {
        viewModelScope.launch {
            orderActionError = null
            repository.createVoucher(
                code = code.trim().uppercase(),
                description = description.ifBlank { "Mã giảm giá do quán phát hành" },
                discountType = discountType,
                discountValue = discountValue,
                minSubTotal = minSubTotal,
                maxDiscount = maxDiscount,
                maxUsage = maxUsage,
                expiryDate = "31/12/2026"
            )
                .onSuccess {
                    loadVouchersInternal()
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể tạo voucher mới"
                }
        }
    }

    private suspend fun loadOrdersInternal() {
        repository.getOrders()
            .onSuccess { list ->
                val mapped = list.map { it.toBaristaOrder() }
                if (hasLoadedOrdersOnce) {
                    mapped.forEach { order ->
                        val prev = lastKnownOrderStates[order.orderId]
                        if (userRole == "BARISTA" && prev == null && order.status == OrderStatus.NEW) {
                            // Barista: phát âm báo + rung khi có đơn NEW mới xuất hiện
                            OrderNotificationHelper.notifyNewOrderForBarista(
                                getApplication(),
                                order.orderId,
                                order.customerName
                            )
                        } else if (prev != null && (prev.first != order.status || prev.second != order.shippingStatus)) {
                            // Khách hàng (hoặc Barista): thông báo rung khi trạng thái đơn thay đổi
                            val msg = when {
                                order.shippingStatus == ShippingStatus.DELIVERING && !order.driverName.isNullOrBlank() ->
                                    "Đơn #${order.orderId}: Tài xế ${order.driverName} đang giao"
                                prev.second != order.shippingStatus ->
                                    "Đơn #${order.orderId}: ${order.shippingStatus.label}"
                                else ->
                                    "Đơn #${order.orderId}: ${order.status.label}"
                            }
                            OrderNotificationHelper.notifyOrderUpdate(getApplication(), order.orderId, msg)
                        }
                    }
                }
                lastKnownOrderStates.clear()
                mapped.forEach { order ->
                    lastKnownOrderStates[order.orderId] = order.status to order.shippingStatus
                }
                hasLoadedOrdersOnce = true
                baristaOrders.clear()
                baristaOrders.addAll(mapped)
            }
    }

    fun startOrderPolling() {
        if (userRole.isBlank()) return
        orderPollingJob?.cancel()
        orderPollingJob = viewModelScope.launch {
            isOrdersLoading = baristaOrders.isEmpty()
            loadOrdersInternal()
            isOrdersLoading = false

            while (isActive) {
                // Barista luôn poll mỗi 4s để nhận đơn mới; Khách poll khi còn đơn chưa kết thúc
                val shouldKeepPolling = if (userRole == "BARISTA") {
                    true
                } else {
                    baristaOrders.any {
                        it.status != OrderStatus.CANCELLED && it.shippingStatus != ShippingStatus.DELIVERED
                    }
                }
                if (!shouldKeepPolling) break
                delay(4_000)
                loadOrdersInternal()
            }
        }
    }

    fun stopOrderPolling() {
        orderPollingJob?.cancel()
        orderPollingJob = null
    }

    // (Barista) Nhận đơn / pha xong / từ chối đơn qua PATCH /orders/{orderId}/status
    fun updateOrderStatusByBarista(
        orderId: String,
        nextStatus: OrderStatus,
        cancelReason: String? = null
    ) {
        viewModelScope.launch {
            orderActionError = null
            repository.updateOrderStatus(orderId, nextStatus, cancelReason)
                .onSuccess { updated ->
                    val mapped = updated.toBaristaOrder()
                    lastKnownOrderStates[mapped.orderId] = mapped.status to mapped.shippingStatus
                    val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                    if (idx != -1) {
                        baristaOrders[idx] = mapped
                    }
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể cập nhật trạng thái đơn"
                }
        }
    }

    // (Barista) Gọi Shipper qua POST /orders/{orderId}/call-shipper
    fun callShipper(orderId: String) {
        viewModelScope.launch {
            orderActionError = null
            repository.callShipper(orderId)
                .onSuccess { updated ->
                    val mapped = updated.toBaristaOrder()
                    lastKnownOrderStates[mapped.orderId] = mapped.status to mapped.shippingStatus
                    val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                    if (idx != -1) {
                        baristaOrders[idx] = mapped
                    }
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể gọi Shipper"
                }
        }
    }

    fun clearOrderActionError() {
        orderActionError = null
    }

    fun clearReorderWarning() {
        reorderWarningMessage = null
    }

    // Đặt lại đơn hàng cũ qua GET /orders/{orderId}/reorder theo đúng foodId, sizeId, toppingIds
    fun reorder(order: BaristaOrder) {
        viewModelScope.launch {
            orderActionError = null
            reorderWarningMessage = null

            // Đảm bảo menuList đã có dữ liệu để đối chiếu theo id
            if (menuList.isEmpty()) {
                repository.getMenu().onSuccess { list ->
                    menuList.clear()
                    menuList.addAll(list.map { it.toModel() })
                }
            }

            repository.reorder(order.orderId)
                .onSuccess { resp ->
                    resp.items.orEmpty().forEach { reItem ->
                        val matchedDrink = menuList.find { it.id == reItem.foodId } ?: return@forEach
                        val matchedSize = reItem.sizeId?.let { sId ->
                            matchedDrink.sizes.find { it.id == sId }
                        } ?: matchedDrink.sizes.firstOrNull()
                        val matchedToppings = matchedDrink.toppings.filter {
                            it.id in reItem.toppingIds.orEmpty()
                        }

                        cartItems.add(
                            CartItem(
                                id = "cart_${System.currentTimeMillis()}_${(100..999).random()}",
                                drink = matchedDrink,
                                selectedSize = matchedSize,
                                selectedToppings = matchedToppings,
                                note = reItem.note.orEmpty(),
                                quantity = reItem.quantity
                            )
                        )
                    }

                    val unavailable = resp.unavailable.orEmpty()
                    if (unavailable.isNotEmpty()) {
                        val names = unavailable.joinToString(", ") { it.drinkName }
                        reorderWarningMessage = "Một số món hiện đã ngừng bán nên không thể thêm vào giỏ: $names"
                    }

                    if (resp.items.orEmpty().isNotEmpty()) {
                        selectedNavTab = 2 // Chuyển sang Tab Giỏ hàng
                        currentScreen = "MAIN_TABS"
                    } else if (unavailable.isNotEmpty()) {
                        orderActionError = reorderWarningMessage
                    }
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể đặt lại đơn hàng"
                }
        }
    }

    // Khách hàng tự hủy đơn khi đơn vẫn ở trạng thái Mới (NEW) qua POST /orders/{orderId}/cancel
    fun cancelCustomerOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            orderActionError = null
            repository.cancelOrder(orderId, reason)
                .onSuccess { updated ->
                    val mapped = updated.toBaristaOrder()
                    lastKnownOrderStates[mapped.orderId] = mapped.status to mapped.shippingStatus
                    val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                    if (idx != -1) {
                        baristaOrders[idx] = mapped
                    }
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể hủy đơn hàng"
                }
        }
    }

    // Khách hàng đánh giá 1-5 sao qua POST /orders/{orderId}/rating
    fun rateOrder(orderId: String, stars: Int, comment: String? = null) {
        viewModelScope.launch {
            orderActionError = null
            repository.rateOrder(orderId, stars, comment)
                .onSuccess { updated ->
                    val mapped = updated.toBaristaOrder()
                    val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                    if (idx != -1) {
                        baristaOrders[idx] = mapped
                    }
                }
                .onFailure { err ->
                    orderActionError = err.message ?: "Không thể gửi đánh giá"
                }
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
}