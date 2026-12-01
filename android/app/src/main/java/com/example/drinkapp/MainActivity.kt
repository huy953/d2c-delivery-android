package com.example.drinkapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drinkapp.ui.BaristaScreen
import com.example.drinkapp.ui.CartScreen
import com.example.drinkapp.ui.CheckoutScreen
import com.example.drinkapp.ui.DrinkDetailScreen
import com.example.drinkapp.ui.FavoriteScreen
import com.example.drinkapp.ui.LoginScreen
import com.example.drinkapp.ui.MenuScreen
import com.example.drinkapp.ui.ProfileScreen
import com.example.drinkapp.ui.SearchScreen
import com.example.drinkapp.ui.theme.FoodAppTheme
import com.example.drinkapp.viewmodel.CoffeeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoodAppTheme {
                CoffeeAppNavigation()
            }
        }
    }
}

@Composable
fun CoffeeAppNavigation(vm: CoffeeViewModel = viewModel()) {
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )

    // Xin quyền POST_NOTIFICATIONS trên Android 13+ khi vào app lần đầu
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Tự động polling đơn hàng mỗi 4s khi app đang mở ở bất kỳ màn hình nào (cả USER và BARISTA),
    // dừng khi app vào nền (ON_STOP) hoặc logout.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm.userRole) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (vm.userRole.isNotBlank()) {
                        vm.startOrderPolling()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    vm.stopOrderPolling()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (vm.userRole.isNotBlank()) {
            vm.startOrderPolling()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.stopOrderPolling()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (vm.currentScreen) {
            "LOGIN" -> {
                LoginScreen(
                    isLoading = vm.isAuthLoading,
                    serverError = vm.authError,
                    onClearError = { vm.clearAuthError() },
                    onLogin = { username, password ->
                        vm.login(username, password)
                    },
                    onRegister = { username, password, fullName, phone, address ->
                        vm.register(username, password, fullName, phone, address)
                    }
                )
            }

            "MAIN_TABS", "MENU" -> {
                when (vm.selectedNavTab) {
                    0 -> MenuScreen(
                        menuList = vm.menuList,
                        cartItemCount = vm.cartItems.sumOf { it.quantity },
                        storeStatus = vm.storeStatus,
                        storeStatusLabel = vm.storeStatusLabel,
                        isLoading = vm.isMenuLoading,
                        isRefreshing = vm.isRefreshing,
                        errorMessage = vm.menuError,
                        onRefresh = { vm.loadMenuAndStoreStatus(isRefresh = true) },
                        onFoodClick = { drink -> vm.openDrinkDetail(drink) },
                        onSearchClick = { vm.currentScreen = "SEARCH" },
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it }
                    )
                    1 -> FavoriteScreen(
                        favoriteDrinks = vm.menuList.filter { it.id in vm.favoriteDrinkIds },
                        cartItemCount = vm.cartItems.sumOf { it.quantity },
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it },
                        onDrinkClick = { drink -> vm.openDrinkDetail(drink) },
                        onExploreMenuClick = { vm.selectedNavTab = 0 }
                    )
                    2 -> CartScreen(
                        cartItems = vm.cartItems,
                        canOrder = vm.canPlaceOrder,
                        storeStatusLabel = vm.storeStatusLabel,
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it },
                        onCheckoutClick = { _, _ -> vm.currentScreen = "CHECKOUT" }
                    )
                    3 -> ProfileScreen(
                        orders = vm.baristaOrders,
                        fullName = vm.userFullName,
                        phone = vm.userPhone,
                        address = vm.userAddress,
                        isLoading = vm.isOrdersLoading,
                        errorMessage = vm.orderActionError,
                        onClearError = { vm.clearOrderActionError() },
                        cartItemCount = vm.cartItems.sumOf { it.quantity },
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it },
                        onReorder = { order -> vm.reorder(order) },
                        onCancelOrder = { order, reason -> vm.cancelCustomerOrder(order.orderId, reason) },
                        onRateOrder = { orderId, stars -> vm.rateOrder(orderId, stars) },
                        onLogout = { vm.logout() }
                    )
                }
            }

            "SEARCH" -> {
                SearchScreen(
                    menuList = vm.menuList,
                    onBackClick = { vm.currentScreen = "MAIN_TABS" },
                    onDrinkClick = { drink -> vm.openDrinkDetail(drink) }
                )
            }

            "DETAIL" -> {
                vm.selectedDrink?.let { drink ->
                    DrinkDetailScreen(
                        drink = drink,
                        isFavorite = drink.id in vm.favoriteDrinkIds,
                        onToggleFavorite = { vm.toggleFavorite(drink.id) },
                        onBackClick = { vm.currentScreen = "MAIN_TABS" },
                        onAddToCart = { d, size, toppings, qty, note, _ ->
                            vm.addToCart(d, size, toppings, qty, note)
                        }
                    )
                }
            }

            "CHECKOUT" -> {
                CheckoutScreen(
                    cartItems = vm.cartItems,
                    vouchers = vm.voucherList,
                    canOrder = vm.canPlaceOrder,
                    storeStatusLabel = vm.storeStatusLabel,
                    defaultName = vm.userFullName,
                    defaultPhone = vm.userPhone,
                    defaultAddress = vm.userAddress,
                    quotedShippingFee = vm.quotedShippingFee,
                    quotedDistanceKm = vm.quotedDistanceKm,
                    quotedProvider = vm.quotedProvider,
                    isLocationInaccurate = vm.isLocationInaccurate,
                    isQuotingShipping = vm.isQuotingShipping,
                    shippingQuoteError = vm.shippingQuoteError,
                    onQuoteShipping = { addr -> vm.quoteShipping(addr) },
                    validatedDiscountAmount = vm.validatedDiscountAmount,
                    voucherValidationMessage = vm.voucherValidationMessage,
                    isVoucherValid = vm.isVoucherValid,
                    appliedVoucherCode = vm.appliedVoucherCode,
                    isValidatingVoucher = vm.isValidatingVoucher,
                    onValidateVoucher = { code, subTotal -> vm.validateVoucher(code, subTotal) },
                    isPlacingOrder = vm.isPlacingOrder,
                    checkoutError = vm.checkoutError,
                    lastPlacedOrder = vm.lastPlacedOrder,
                    onOrderSuccessDismiss = { vm.acknowledgeOrderSuccess() },
                    onBackClick = {
                        vm.clearCheckoutError()
                        vm.currentScreen = "MAIN_TABS"
                    },
                    onOrderConfirmed = { name, phone, address, appliedVoucherCode ->
                        vm.placeDeliveryOrder(name, phone, address, appliedVoucherCode)
                    }
                )
            }

            "BARISTA" -> {
                BaristaScreen(
                    orders = vm.baristaOrders,
                    menuList = vm.menuList,
                    vouchers = vm.voucherList,
                    storeStatus = vm.storeStatus,
                    storeStatusLabel = vm.storeStatusLabel,
                    orderErrorMessage = vm.orderActionError,
                    onClearOrderError = { vm.clearOrderActionError() },
                    onUpdateStoreStatus = { status -> vm.updateStoreStatus(status) },
                    onToggleAvailability = { foodId, isAvailable ->
                        vm.toggleMenuAvailability(foodId, isAvailable)
                    },
                    onLogout = { vm.logout() },
                    onAddNewDrink = { name, cat, price, desc ->
                        vm.addNewDrink(name, cat, price, desc)
                    },
                    onAddNewVoucher = { code, desc, type, value, minTotal, maxDisc, usage ->
                        vm.addNewVoucher(code, desc, type, value, minTotal, maxDisc, usage)
                    },
                    onAdvanceOrderStatus = { orderId, nextStatus ->
                        vm.updateOrderStatusByBarista(orderId, nextStatus)
                    },
                    onRejectOrder = { orderId, reason ->
                        vm.updateOrderStatusByBarista(orderId, com.example.drinkapp.model.OrderStatus.CANCELLED, reason)
                    },
                    onCallShipper = { orderId ->
                        vm.callShipper(orderId)
                    }
                )
            }
        }

        // Thông báo nếu có món ngừng bán khi đặt lại đơn cũ (reorder)
        if (!vm.reorderWarningMessage.isNullOrBlank()) {
            AlertDialog(
                onDismissRequest = { vm.clearReorderWarning() },
                title = { Text("Lưu ý khi đặt lại đơn") },
                text = { Text(vm.reorderWarningMessage!!) },
                confirmButton = {
                    Button(onClick = { vm.clearReorderWarning() }) {
                        Text("Đã hiểu")
                    }
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewCoffeeAppNavigation() {
    FoodAppTheme {
        CoffeeAppNavigation()
    }
}
