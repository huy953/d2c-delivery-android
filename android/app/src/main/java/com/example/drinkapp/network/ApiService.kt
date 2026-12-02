package com.example.drinkapp.network

import retrofit2.http.*

interface ApiService {
    // --- Auth ---
    @POST("auth/login")
    suspend fun login(@Body req: LoginRequestDto): AuthResponseDto

    @POST("auth/register")
    suspend fun register(@Body req: RegisterRequestDto): AuthResponseDto

    // --- Store ---
    @GET("store/status")
    suspend fun getStoreStatus(): StoreStatusResponseDto

    @PUT("store/status")
    suspend fun updateStoreStatus(@Body req: UpdateStoreStatusRequestDto): StoreStatusResponseDto

    // --- Menu ---
    @GET("menu")
    suspend fun getMenu(): List<FoodItemDto>

    @POST("menu")
    suspend fun createMenuItem(@Body req: FoodItemUpsertRequestDto): FoodItemDto

    // --- Vouchers ---
    @GET("vouchers")
    suspend fun getVouchers(): List<VoucherDto>

    @POST("vouchers")
    suspend fun createVoucher(@Body req: CreateVoucherRequestDto): VoucherDto

    @POST("vouchers/validate")
    suspend fun validateVoucher(@Body req: VoucherValidateRequestDto): VoucherValidateResponseDto

    // --- Shipping ---
    @POST("shipping/quote")
    suspend fun quoteShipping(@Body req: ShippingQuoteRequestDto): ShippingQuoteResponseDto

    // --- Orders ---
    @GET("orders")
    suspend fun getOrders(): List<OrderResponseDto>

    @POST("orders")
    suspend fun createOrder(@Body req: CreateOrderRequestDto): OrderResponseDto

    @PATCH("orders/{orderId}/status")
    suspend fun updateOrderStatus(
        @Path("orderId") orderId: String,
        @Body req: UpdateOrderStatusRequestDto
    ): OrderResponseDto

    @POST("orders/{orderId}/cancel")
    suspend fun cancelOrder(
        @Path("orderId") orderId: String,
        @Body req: CancelOrderRequestDto
    ): OrderResponseDto

    @POST("orders/{orderId}/confirm-refund")
    suspend fun confirmRefund(@Path("orderId") orderId: String): OrderResponseDto

    @POST("orders/{orderId}/call-shipper")
    suspend fun callShipper(@Path("orderId") orderId: String): OrderResponseDto

    @POST("orders/{orderId}/rating")
    suspend fun rateOrder(
        @Path("orderId") orderId: String,
        @Body req: RatingRequestDto
    ): OrderResponseDto

    @GET("orders/{orderId}/reorder")
    suspend fun reorder(@Path("orderId") orderId: String): ReorderResponseDto
}
