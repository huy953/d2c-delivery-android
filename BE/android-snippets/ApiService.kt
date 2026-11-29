package com.example.drinkapp.network

import com.example.drinkapp.model.Voucher
import retrofit2.Response
import retrofit2.http.*

/**
 * Retrofit interface đầy đủ các endpoint của D2C Backend.
 * BASE_URL cho Android Emulator: http://10.0.2.2:8000/
 */
interface ApiService {

    @GET("health")
    suspend fun health(): Map<String, String>

    // --- Auth ---
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    // --- Store ---
    @GET("store/status")
    suspend fun getStoreStatus(): StoreStatusResponse

    @PUT("store/status")
    suspend fun updateStoreStatus(@Body request: UpdateStoreStatusRequest): StoreStatusResponse

    // --- Menu ---
    @GET("menu")
    suspend fun getMenu(
        @Query("category") category: String? = null,
        @Query("q") q: String? = null
    ): List<FoodItemDto>

    @GET("menu/categories")
    suspend fun getCategories(): List<String>

    @POST("menu")
    suspend fun createMenuItem(@Body request: FoodItemUpsertRequest): FoodItemDto

    @PUT("menu/{id}")
    suspend fun updateMenuItem(
        @Path("id") id: String,
        @Body request: FoodItemUpsertRequest
    ): FoodItemDto

    @PATCH("menu/{id}/availability")
    suspend fun updateAvailability(
        @Path("id") id: String,
        @Body request: AvailabilityRequest
    ): FoodItemDto

    @DELETE("menu/{id}")
    suspend fun deleteMenuItem(@Path("id") id: String): Response<Unit>

    // --- Voucher ---
    @GET("vouchers")
    suspend fun getVouchers(): List<Voucher>

    @POST("vouchers/validate")
    suspend fun validateVoucher(@Body request: VoucherValidateRequest): VoucherValidateResponse

    @POST("vouchers")
    suspend fun createVoucher(@Body request: CreateVoucherRequest): Voucher

    // --- Shipping ---
    @POST("shipping/quote")
    suspend fun quoteShipping(@Body request: ShippingQuoteRequest): ShippingQuoteResponse

    // --- Orders ---
    @POST("orders")
    suspend fun createOrder(@Body request: CreateOrderRequest): OrderResponse

    @GET("orders")
    suspend fun getOrders(@Query("status") status: String? = null): List<OrderResponse>

    @GET("orders/{orderId}")
    suspend fun getOrderDetail(@Path("orderId") orderId: String): OrderResponse

    @PATCH("orders/{orderId}/status")
    suspend fun updateOrderStatus(
        @Path("orderId") orderId: String,
        @Body request: UpdateOrderStatusRequest
    ): OrderResponse

    @POST("orders/{orderId}/cancel")
    suspend fun cancelOrder(
        @Path("orderId") orderId: String,
        @Body request: CancelOrderRequest
    ): OrderResponse

    @POST("orders/{orderId}/call-shipper")
    suspend fun callShipper(@Path("orderId") orderId: String): OrderResponse

    @POST("orders/{orderId}/rating")
    suspend fun rateOrder(
        @Path("orderId") orderId: String,
        @Body request: RatingRequest
    ): OrderResponse

    @GET("orders/{orderId}/reorder")
    suspend fun reorder(@Path("orderId") orderId: String): ReorderResponse
}

