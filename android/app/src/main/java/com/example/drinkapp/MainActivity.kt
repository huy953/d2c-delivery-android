package com.example.drinkapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
import com.example.drinkapp.util.NotificationHelper
import com.example.drinkapp.viewmodel.CoffeeViewModel

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            FoodAppTheme {
                CoffeeAppNavigation()
            }
        }
    }
}

@Composable
fun CoffeeAppNavigation(vm: CoffeeViewModel = viewModel()) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (vm.currentScreen) {
            "LOGIN" -> {
                LoginScreen(
                    externalError = vm.authError,
                    isLoading = vm.isAuthLoading,
                    onLoginClick = { username, password ->
                        vm.loginWithCredentials(username, password)
                    },
                    onRegisterClick = { username, password ->
                        vm.registerAccount(
                            username = username,
                            password = password,
                            fullName = username,
                            phone = "",
                            address = ""
                        )
                    }
                )
            }

            "MAIN_TABS", "MENU" -> {
                when (vm.selectedNavTab) {
                    0 -> MenuScreen(
                        menuList = vm.menuList,
                        cartItemCount = vm.cartItems.sumOf { it.quantity },
                        storeStatus = vm.storeStatus,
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
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it },
                        onCheckoutClick = { _, _ -> vm.currentScreen = "CHECKOUT" }
                    )
                    3 -> ProfileScreen(
                        orders = vm.baristaOrders,
                        cartItemCount = vm.cartItems.sumOf { it.quantity },
                        selectedNavIndex = vm.selectedNavTab,
                        onSelectNav = { vm.selectedNavTab = it },
                        onReorder = { order -> vm.reorder(order) },
                        onCancelOrder = { order, reason -> vm.cancelCustomerOrder(order.orderId, reason) },
                        onRateOrder = { orderId, stars, comment -> vm.rateOrder(orderId, stars, comment) },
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
                    storeStatus = vm.storeStatus,
                    cartItems = vm.cartItems,
                    vouchers = vm.voucherList,
                    initialName = vm.currentUserFullName,
                    initialPhone = vm.currentUserPhone,
                    initialAddress = vm.currentUserAddress,
                    quotedShippingFee = vm.quotedShippingFee,
                    quotedDistanceKm = vm.quotedDistanceKm,
                    quotedProvider = vm.quotedProvider,
                    onQuoteShipping = { addr -> vm.quoteShipping(addr) },
                    onBackClick = { vm.currentScreen = "MAIN_TABS" },
                    onOrderConfirmed = { name, phone, address, paymentMethod, total, appliedVoucherCode ->
                        val method = if (paymentMethod == "Chuyển khoản QR") "QR_BANKING" else "COD"
                        vm.placeDeliveryOrder(name, phone, address, total, appliedVoucherCode, method)
                    }
                )
            }

            "BARISTA" -> {
                BaristaScreen(
                    orders = vm.baristaOrders,
                    menuList = vm.menuList,
                    vouchers = vm.voucherList,
                    storeStatus = vm.storeStatus,
                    storeOpeningTime = vm.storeOpeningTime,
                    storeClosingTime = vm.storeClosingTime,
                    storeHolidays = vm.storeHolidays,
                    onUpdateStoreStatus = { status ->
                        vm.updateStoreSettings(status, vm.storeOpeningTime, vm.storeClosingTime, vm.storeHolidays.toList())
                    },
                    onUpdateOpeningTime = { time ->
                        vm.updateStoreSettings(vm.storeStatus, time, vm.storeClosingTime, vm.storeHolidays.toList())
                    },
                    onUpdateClosingTime = { time ->
                        vm.updateStoreSettings(vm.storeStatus, vm.storeOpeningTime, time, vm.storeHolidays.toList())
                    },
                    onAddHoliday = { date ->
                        vm.storeHolidays.add(date)
                        vm.updateStoreSettings(vm.storeStatus, vm.storeOpeningTime, vm.storeClosingTime, vm.storeHolidays.toList())
                    },
                    onRemoveHoliday = { date ->
                        vm.storeHolidays.remove(date)
                        vm.updateStoreSettings(vm.storeStatus, vm.storeOpeningTime, vm.storeClosingTime, vm.storeHolidays.toList())
                    },
                    onRejectOrder = { id, reason -> vm.rejectBaristaOrder(id, reason) },
                    onConfirmRefund = { id -> vm.confirmRefund(id) },
                    onCallShipper = { id -> vm.callShipper(id) },
                    onMarkAsDelivered = { id -> vm.markOrderAsDelivered(id) },
                    onUpdateOrderStatus = { id, status -> vm.updateOrderStatus(id, status) },
                    onLogout = { vm.logout() },
                    onAddNewDrink = { name, cat, price, desc ->
                        vm.addNewDrink(name, cat, price, desc)
                    },
                    onAddNewVoucher = { code, desc, type, value, minTotal, maxDisc, usage ->
                        vm.addNewVoucher(code, desc, type, value, minTotal, maxDisc, usage)
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = vm.inAppBanner != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            vm.inAppBanner?.let { (title, message) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF3E2723),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFFCA28)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = message,
                                color = Color(0xFFFFECB3),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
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
