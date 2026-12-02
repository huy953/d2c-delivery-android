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
import com.example.drinkapp.model.*
import com.example.drinkapp.network.*
import com.example.drinkapp.util.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {

    // 1. Danh sách thực đơn
    val menuList = mutableStateListOf<DrinkItem>().apply {
        addAll(sampleMenuData)
    }

    // 2. Giỏ hàng & Danh sách ID món yêu thích
    val cartItems = mutableStateListOf<CartItem>()
    val favoriteDrinkIds = mutableStateListOf<String>()

    // 3. Lịch sử đơn hàng (đồng bộ với Backend)
    val baristaOrders = mutableStateListOf<BaristaOrder>()

    // 4. Danh sách mã khuyến mãi (Vouchers)
    val voucherList = mutableStateListOf<Voucher>().apply {
        addAll(sampleVouchers)
    }

    // 5. Quản lý màn hình, Vai trò & Thông tin người dùng
    var currentScreen by mutableStateOf("LOGIN") // "LOGIN", "MAIN_TABS", "DETAIL", "CART", "CHECKOUT", "BARISTA", "SEARCH"
    var userRole by mutableStateOf("") // "USER" hoặc "BARISTA"
    var currentUserFullName by mutableStateOf("")
    var currentUserPhone by mutableStateOf("")
    var currentUserAddress by mutableStateOf("")
    var authError by mutableStateOf("")
    var isAuthLoading by mutableStateOf(false)

    var selectedNavTab by mutableIntStateOf(0)
    var selectedDrink by mutableStateOf<DrinkItem?>(null)

    // 6. Quản lý trạng thái hoạt động của Quán
    var storeStatus by mutableStateOf("Đang mở cửa")
    var storeOpeningTime by mutableStateOf("07:00")
    var storeClosingTime by mutableStateOf("22:00")
    val storeHolidays = mutableStateListOf<String>()

    // 7. Báo giá vận chuyển từ Backend
    var quotedShippingFee by mutableIntStateOf(15000)
    var quotedDistanceKm by mutableDoubleStateOf(2.4)
    var quotedProvider by mutableStateOf("Lalamove")

    // 8. Banner thông báo nổi trong app (hiển thị kèm rung + Push Notification)
    var inAppBanner by mutableStateOf<Pair<String, String>?>(null)
    private var bannerJob: Job? = null

    private var pollingJob: Job? = null
    private var hasLoadedOrdersOnce = false

    private val statusLabelToCode = mapOf(
        "Đang mở cửa" to "OPEN",
        "Quán bận 15 phút" to "BUSY_15",
        "Quán bận 30 phút" to "BUSY_30",
        "Quán bận 1 tiếng" to "BUSY_60",
        "Quán bận 1 ngày" to "BUSY_1_DAY",
        "Đã đóng cửa" to "CLOSED"
    )

    // --- Auth ---
    fun loginWithCredentials(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            authError = "Vui lòng nhập đầy đủ Tên đăng nhập và Mật khẩu!"
            return
        }
        viewModelScope.launch {
            isAuthLoading = true
            authError = ""
            try {
                val res = RetrofitClient.api.login(LoginRequestDto(username.trim(), password))
                applyAuthSuccess(res)
            } catch (e: Exception) {
                authError = "Đăng nhập thất bại: kiểm tra tài khoản/mật khẩu."
            } finally {
                isAuthLoading = false
            }
        }
    }

    fun registerAccount(
        username: String,
        password: String,
        fullName: String,
        phone: String,
        address: String,
        onSuccess: () -> Unit = {}
    ) {
        if (username.isBlank() || password.length < 4) {
            authError = "Tên đăng nhập không được trống và mật khẩu tối thiểu 4 ký tự!"
            return
        }
        viewModelScope.launch {
            isAuthLoading = true
            authError = ""
            try {
                val res = RetrofitClient.api.register(
                    RegisterRequestDto(
                        username = username.trim(),
                        password = password,
                        fullName = fullName.ifBlank { username.trim() },
                        phone = phone.trim(),
                        address = address.trim()
                    )
                )
                applyAuthSuccess(res)
                onSuccess()
            } catch (e: Exception) {
                authError = "Đăng ký thất bại (tên đăng nhập có thể đã tồn tại hoặc chưa kết nối Backend)."
            } finally {
                isAuthLoading = false
            }
        }
    }

    private suspend fun applyAuthSuccess(res: AuthResponseDto) {
        RetrofitClient.accessToken = res.accessToken
        userRole = res.role
        currentUserFullName = res.fullName
        currentUserPhone = res.phone
        currentUserAddress = res.address
        hasLoadedOrdersOnce = false
        NotificationHelper.ensureChannel(getApplication())

        if (res.role == "BARISTA") {
            currentScreen = "BARISTA"
        } else {
            selectedNavTab = 0
            currentScreen = "MAIN_TABS"
        }
        refreshAllData()
        startOrderPolling()
    }

    fun logout() {
        pollingJob?.cancel()
        pollingJob = null
        RetrofitClient.accessToken = null
        hasLoadedOrdersOnce = false
        userRole = ""
        authError = ""
        baristaOrders.clear()
        currentScreen = "LOGIN"
    }

    private fun showOrderAlert(title: String, message: String) {
        NotificationHelper.notifyOrderUpdate(getApplication(), title, message)
        inAppBanner = title to message
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(4000)
            inAppBanner = null
        }
    }

    private fun startOrderPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive && RetrofitClient.accessToken != null) {
                delay(2000)
                refreshOrdersAndStore(detectChanges = true)
            }
        }
    }

    private suspend fun refreshAllData() {
        runCatching {
            val remoteMenu = RetrofitClient.api.getMenu().map { it.toModel() }
            if (remoteMenu.isNotEmpty()) {
                menuList.clear()
                menuList.addAll(remoteMenu)
            }
        }
        runCatching {
            val remoteVouchers = RetrofitClient.api.getVouchers().map { it.toModel() }
            voucherList.clear()
            voucherList.addAll(remoteVouchers)
        }
        refreshOrdersAndStore(detectChanges = false)
    }

    private suspend fun refreshOrdersAndStore(detectChanges: Boolean) {
        runCatching {
            val store = RetrofitClient.api.getStoreStatus()
            storeStatus = store.label
            storeOpeningTime = store.openingTime
            storeClosingTime = store.closingTime
            storeHolidays.clear()
            storeHolidays.addAll(store.holidays)
        }

        runCatching {
            val latest = RetrofitClient.api.getOrders().map { it.toModel() }
            val previousById = baristaOrders.associateBy { it.orderId }
            val ctx = getApplication<Application>()

            if (detectChanges && hasLoadedOrdersOnce) {
                if (userRole == "BARISTA") {
                    val newIncoming = latest.filter {
                        it.status == OrderStatus.NEW && !previousById.containsKey(it.orderId)
                    }
                    if (newIncoming.isNotEmpty()) {
                        NotificationHelper.playNewOrderBell(ctx)
                        val first = newIncoming.first()
                        showOrderAlert(
                            "Đơn hàng mới ${first.orderId}",
                            "Khách ${first.customerName} vừa đặt ${first.items.sumOf { it.quantity }} món."
                        )
                    }
                } else if (userRole == "USER") {
                    latest.forEach { newOrder ->
                        val old = previousById[newOrder.orderId] ?: return@forEach
                        if (old.status != newOrder.status) {
                            when (newOrder.status) {
                                OrderStatus.PREPARING -> showOrderAlert(
                                    "Quán đang chuẩn bị món",
                                    "Đơn ${newOrder.orderId} đã được quán xác nhận pha chế."
                                )
                                OrderStatus.CANCELLED -> showOrderAlert(
                                    "Đơn ${newOrder.orderId} đã bị hủy",
                                    newOrder.cancelReason ?: "Quán không thể thực hiện đơn này."
                                )
                                else -> Unit
                            }
                        }
                        if (old.shippingStatus != newOrder.shippingStatus &&
                            newOrder.shippingStatus != ShippingStatus.PENDING &&
                            newOrder.shippingStatus != ShippingStatus.SEARCHING
                        ) {
                            showOrderAlert(
                                "Cập nhật giao hàng ${newOrder.orderId}",
                                newOrder.shippingStatus.label + (newOrder.driverName?.let { " • Tài xế: $it" } ?: "")
                            )
                        }
                    }
                }
            }

            baristaOrders.clear()
            baristaOrders.addAll(latest)
            hasLoadedOrdersOnce = true
        }
    }

    // --- Store ---
    fun updateStoreSettings(
        statusLabel: String,
        openingTime: String = storeOpeningTime,
        closingTime: String = storeClosingTime,
        holidays: List<String> = storeHolidays.toList()
    ) {
        storeStatus = statusLabel
        storeOpeningTime = openingTime
        storeClosingTime = closingTime
        val code = statusLabelToCode[statusLabel] ?: "OPEN"
        viewModelScope.launch {
            runCatching {
                val res = RetrofitClient.api.updateStoreStatus(
                    UpdateStoreStatusRequestDto(
                        status = code,
                        openingTime = openingTime,
                        closingTime = closingTime,
                        holidays = holidays
                    )
                )
                storeStatus = res.label
                storeOpeningTime = res.openingTime
                storeClosingTime = res.closingTime
                storeHolidays.clear()
                storeHolidays.addAll(res.holidays)
            }
        }
    }

    // --- Menu & Cart ---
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
                id = "cart_${System.currentTimeMillis()}_${(100..999).random()}",
                drink = drink,
                selectedSize = selectedSize,
                selectedToppings = selectedToppings,
                note = note,
                quantity = quantity
            )
        )
        currentScreen = "MAIN_TABS"
    }

    // --- Shipping Quote ---
    fun quoteShipping(address: String) {
        if (address.isBlank()) return
        viewModelScope.launch {
            runCatching {
                val res = RetrofitClient.api.quoteShipping(ShippingQuoteRequestDto(deliveryAddress = address.trim()))
                quotedShippingFee = res.fee
                quotedDistanceKm = res.distanceKm
                quotedProvider = res.provider
            }
        }
    }

    // --- Orders ---
    fun placeDeliveryOrder(
        customerName: String,
        phoneNumber: String,
        deliveryAddress: String,
        totalAmount: Int,
        appliedVoucherCode: String? = null,
        paymentMethod: String = "COD"
    ) {
        val snapshotItems = cartItems.toList()
        viewModelScope.launch {
            try {
                val req = CreateOrderRequestDto(
                    customerName = customerName,
                    customerPhone = phoneNumber,
                    deliveryAddress = deliveryAddress,
                    voucherCode = appliedVoucherCode,
                    paymentMethod = paymentMethod,
                    items = snapshotItems.map { item ->
                        CreateOrderItemRequestDto(
                            foodId = item.drink.id,
                            sizeId = item.selectedSize?.id,
                            toppingIds = item.selectedToppings.map { it.id },
                            quantity = item.quantity,
                            note = item.note
                        )
                    }
                )
                val created = RetrofitClient.api.createOrder(req).toModel()
                baristaOrders.add(0, created)
                cartItems.clear()
                runCatching {
                    val remoteVouchers = RetrofitClient.api.getVouchers().map { it.toModel() }
                    voucherList.clear()
                    voucherList.addAll(remoteVouchers)
                }
            } catch (_: Exception) {
                // Fallback local nếu mất kết nối tạm thời
                val orderDetails = snapshotItems.map { item ->
                    OrderItemDetail(
                        drinkName = item.drink.name,
                        quantity = item.quantity,
                        sizeAndToppings = item.optionsSummary.ifBlank { "Tiêu chuẩn" },
                        note = item.note,
                        selectedSizeId = item.selectedSize?.id,
                        selectedToppingIds = item.selectedToppings.map { it.id }
                    )
                }
                baristaOrders.add(
                    0,
                    BaristaOrder(
                        orderId = "CF-${105 + baristaOrders.size}",
                        customerName = customerName,
                        customerPhone = phoneNumber,
                        deliveryAddress = deliveryAddress,
                        orderTime = "Vừa xong",
                        status = OrderStatus.NEW,
                        items = orderDetails,
                        totalPrice = totalAmount,
                        paymentMethod = paymentMethod
                    )
                )
                cartItems.clear()
            }
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.updateOrderStatus(
                    orderId,
                    UpdateOrderStatusRequestDto(status = newStatus.name)
                ).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) baristaOrders[idx] = baristaOrders[idx].copy(status = newStatus)
            }
        }
    }

    fun callShipper(orderId: String) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.callShipper(orderId).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                // Fallback khi chạy không có Backend
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    val order = baristaOrders[idx]
                    val updated = order.copy(
                        shippingStatus = ShippingStatus.DELIVERING,
                        driverName = "Tài xế AhaMove",
                        driverPhone = "0900.123.456",
                        driverPlate = "59-X3 888.88"
                    )
                    baristaOrders[idx] = updated
                    
                    // Phát âm báo và Push Notification ngay lập tức
                    showOrderAlert(
                        "Đã gọi Shipper Lalamove/AhaMove",
                        "Tài xế đang đến quán lấy đơn ${order.orderId}"
                    )
                }
            }
        }
    }

    fun markOrderAsDelivered(orderId: String) {
        viewModelScope.launch {
            runCatching {
                // Giả lập API backend update trạng thái giao hàng thành công
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    baristaOrders[idx] = baristaOrders[idx].copy(
                        shippingStatus = ShippingStatus.DELIVERED
                    )
                    
                    // Thông báo hoàn tất
                    showOrderAlert(
                        "Giao hàng thành công",
                        "Đơn hàng ${orderId} đã được giao đến tay khách hàng!"
                    )
                }
            }
        }
    }

    fun rateOrder(orderId: String, stars: Int, comment: String) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.rateOrder(
                    orderId,
                    RatingRequestDto(stars = stars, comment = comment.trim().ifBlank { null })
                ).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    baristaOrders[idx] = baristaOrders[idx].copy(
                        ratingStars = stars,
                        ratingComment = comment.trim().ifBlank { null }
                    )
                }
            }
        }
    }

    fun reorder(order: BaristaOrder) {
        viewModelScope.launch {
            val remote = runCatching { RetrofitClient.api.reorder(order.orderId) }.getOrNull()
            if (remote != null && remote.items.isNotEmpty()) {
                remote.items.forEach { item ->
                    val matchedDrink = menuList.find { it.id == item.foodId || it.name == item.drinkName } ?: return@forEach
                    val selectedSize = item.sizeId?.let { sid -> matchedDrink.sizes.find { it.id == sid } }
                        ?: matchedDrink.sizes.firstOrNull()
                    val selectedToppings = item.toppingIds.mapNotNull { tid ->
                        matchedDrink.toppings.find { it.id == tid }
                    }
                    cartItems.add(
                        CartItem(
                            id = "cart_${System.currentTimeMillis()}_${(100..999).random()}",
                            drink = matchedDrink,
                            selectedSize = selectedSize,
                            selectedToppings = selectedToppings,
                            note = item.note,
                            quantity = item.quantity
                        )
                    )
                }
            } else {
                order.items.forEach { item ->
                    val matchedDrink = menuList.find { it.name == item.drinkName } ?: menuList.firstOrNull() ?: return@forEach
                    val selectedSize = item.selectedSizeId?.let { sid -> matchedDrink.sizes.find { it.id == sid } }
                        ?: matchedDrink.sizes.firstOrNull()
                    val selectedToppings = item.selectedToppingIds.mapNotNull { tid ->
                        matchedDrink.toppings.find { it.id == tid }
                    }
                    cartItems.add(
                        CartItem(
                            id = "cart_${System.currentTimeMillis()}_${(100..999).random()}",
                            drink = matchedDrink,
                            selectedSize = selectedSize,
                            selectedToppings = selectedToppings,
                            note = item.note,
                            quantity = item.quantity
                        )
                    )
                }
            }
            selectedNavTab = 2
            currentScreen = "MAIN_TABS"
        }
    }

    fun cancelCustomerOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.cancelOrder(orderId, CancelOrderRequestDto(reason)).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    val order = baristaOrders[idx]
                    baristaOrders[idx] = order.copy(
                        status = OrderStatus.CANCELLED,
                        cancelReason = "Khách hủy: $reason",
                        refundStatus = if (order.paymentMethod == "QR_BANKING") RefundStatus.PENDING_REFUND else RefundStatus.NONE
                    )
                }
            }
        }
    }

    fun rejectBaristaOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.updateOrderStatus(
                    orderId,
                    UpdateOrderStatusRequestDto(status = "CANCELLED", cancelReason = "Quán từ chối: $reason")
                ).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    val order = baristaOrders[idx]
                    baristaOrders[idx] = order.copy(
                        status = OrderStatus.CANCELLED,
                        cancelReason = "Quán từ chối: $reason",
                        refundStatus = if (order.paymentMethod == "QR_BANKING") RefundStatus.PENDING_REFUND else RefundStatus.NONE
                    )
                }
            }
        }
    }

    fun confirmRefund(orderId: String) {
        viewModelScope.launch {
            runCatching {
                val updated = RetrofitClient.api.confirmRefund(orderId).toModel()
                replaceOrderInList(updated)
            }.onFailure {
                val idx = baristaOrders.indexOfFirst { it.orderId == orderId }
                if (idx != -1) {
                    baristaOrders[idx] = baristaOrders[idx].copy(refundStatus = RefundStatus.REFUNDED)
                }
            }
        }
    }

    fun addNewDrink(
        name: String,
        category: String,
        price: Int,
        description: String
    ) {
        val finalCat = if (category.isNotBlank()) category else "Cà phê"
        val finalDesc = description.ifBlank { "Thức uống thơm ngon được chế biến từ nguyên liệu tươi mới." }
        val sizes = listOf(FoodOptionDto("s1", "Size M (Vừa)", 0), FoodOptionDto("s2", "Size L (Lớn)", 6000))
        val toppings = listOf(FoodOptionDto("t1", "Thêm 1 Shot Espresso", 10000))

        viewModelScope.launch {
            runCatching {
                val created = RetrofitClient.api.createMenuItem(
                    FoodItemUpsertRequestDto(
                        category = finalCat,
                        name = name.trim(),
                        description = finalDesc,
                        basePrice = price,
                        sizes = sizes,
                        toppings = toppings
                    )
                ).toModel()
                menuList.add(created)
            }
        }
    }

    fun addNewVoucher(
        code: String,
        description: String,
        discountType: DiscountType,
        discountValue: Int,
        minSubTotal: Int,
        maxDiscount: Int,
        maxUsage: Int
    ) {
        val cleanCode = code.trim().uppercase()
        val cleanDesc = description.ifBlank { "Mã giảm giá do quán phát hành" }
        viewModelScope.launch {
            runCatching {
                val created = RetrofitClient.api.createVoucher(
                    CreateVoucherRequestDto(
                        code = cleanCode,
                        description = cleanDesc,
                        discountType = discountType.name,
                        discountValue = discountValue,
                        minSubTotal = minSubTotal,
                        maxDiscount = maxDiscount,
                        maxUsage = maxUsage,
                        expiryDate = "31/12/2026"
                    )
                ).toModel()
                voucherList.add(0, created)
            }
        }
    }

    private fun replaceOrderInList(updated: BaristaOrder) {
        val idx = baristaOrders.indexOfFirst { it.orderId == updated.orderId }
        if (idx != -1) {
            baristaOrders[idx] = updated
        } else {
            baristaOrders.add(0, updated)
        }
    }
}
