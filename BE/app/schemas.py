from enum import Enum
from typing import List, Optional
from pydantic import BaseModel, Field


class OrderStatus(str, Enum):
    NEW = "NEW"
    PREPARING = "PREPARING"
    READY = "READY"
    CANCELLED = "CANCELLED"


class ShippingStatus(str, Enum):
    PENDING = "PENDING"
    SEARCHING = "SEARCHING"
    ARRIVED_AT_STORE = "ARRIVED_AT_STORE"
    PICKED_UP = "PICKED_UP"
    DELIVERING = "DELIVERING"
    DELIVERED = "DELIVERED"


class DiscountType(str, Enum):
    PERCENT = "PERCENT"
    FIXED_AMOUNT = "FIXED_AMOUNT"


class StoreStatusCode(str, Enum):
    OPEN = "OPEN"
    BUSY_15 = "BUSY_15"
    BUSY_30 = "BUSY_30"
    BUSY_60 = "BUSY_60"
    BUSY_1_DAY = "BUSY_1_DAY"
    CLOSED = "CLOSED"


STORE_STATUS_LABELS = {
    "OPEN": "Đang mở cửa",
    "BUSY_15": "Quán bận 15 phút",
    "BUSY_30": "Quán bận 30 phút",
    "BUSY_60": "Quán bận 1 tiếng",
    "BUSY_1_DAY": "Quán bận 1 ngày",
    "CLOSED": "Đã đóng cửa",
}


# --- Auth ---
class RegisterRequest(BaseModel):
    username: str = Field(..., min_length=2)
    password: str = Field(..., min_length=4)
    fullName: str = Field(..., min_length=1)
    phone: str = ""
    address: str = ""


class LoginRequest(BaseModel):
    username: str
    password: str


class AuthResponse(BaseModel):
    accessToken: str
    role: str
    fullName: str
    phone: str
    address: str


# --- Store ---
class StoreStatusResponse(BaseModel):
    status: str
    label: str
    busyUntil: Optional[str] = None
    openingTime: str = "07:00"
    closingTime: str = "22:00"
    holidays: List[str] = []


class UpdateStoreStatusRequest(BaseModel):
    status: StoreStatusCode
    openingTime: Optional[str] = None
    closingTime: Optional[str] = None
    holidays: Optional[List[str]] = None


# --- Menu ---
class FoodOptionDto(BaseModel):
    id: str
    name: str
    extraPrice: int = 0


class FoodItemDto(BaseModel):
    id: str
    category: str
    name: str
    description: str = ""
    basePrice: int
    sizes: List[FoodOptionDto] = []
    toppings: List[FoodOptionDto] = []
    isAvailable: bool = True
    imageUrl: Optional[str] = None


class FoodItemUpsertRequest(BaseModel):
    category: str
    name: str
    description: str = ""
    basePrice: int = Field(..., gt=0)
    sizes: List[FoodOptionDto] = []
    toppings: List[FoodOptionDto] = []
    isAvailable: bool = True
    imageUrl: Optional[str] = None


class AvailabilityRequest(BaseModel):
    isAvailable: bool


# --- Voucher ---
class VoucherDto(BaseModel):
    code: str
    description: str
    discountType: DiscountType
    discountValue: int
    minSubTotal: int = 0
    maxDiscount: int = 0
    remainingUsage: int = 50
    expiryDate: str = "31/12/2026"


class CreateVoucherRequest(BaseModel):
    code: str
    description: str
    discountType: DiscountType
    discountValue: int = Field(..., gt=0)
    minSubTotal: int = 0
    maxDiscount: int = 0
    maxUsage: int = 50
    expiryDate: str = "31/12/2026"


class VoucherValidateRequest(BaseModel):
    code: str
    subTotal: int


class VoucherValidateResponse(BaseModel):
    valid: bool
    discountAmount: int
    message: str


# --- Shipping ---
class ShippingQuoteRequest(BaseModel):
    deliveryAddress: str
    lat: Optional[float] = None
    lng: Optional[float] = None


class ShippingQuoteResponse(BaseModel):
    fee: int
    distanceKm: float
    provider: str


# --- Orders ---
class CreateOrderItemRequest(BaseModel):
    foodId: str
    sizeId: Optional[str] = None
    toppingIds: List[str] = []
    quantity: int = Field(default=1, ge=1)
    note: str = ""


class CreateOrderRequest(BaseModel):
    customerName: str
    customerPhone: str = ""
    deliveryAddress: str
    lat: Optional[float] = None
    lng: Optional[float] = None
    voucherCode: Optional[str] = None
    paymentMethod: str = "COD"
    items: List[CreateOrderItemRequest] = Field(..., min_length=1)


class UpdateOrderStatusRequest(BaseModel):
    status: OrderStatus
    cancelReason: Optional[str] = None


class CancelOrderRequest(BaseModel):
    reason: str


class RatingRequest(BaseModel):
    stars: int = Field(..., ge=1, le=5)
    comment: Optional[str] = None


class OrderRatingDto(BaseModel):
    stars: int
    comment: Optional[str] = None
    createdAt: str


class OrderItemDetailDto(BaseModel):
    drinkName: str
    quantity: int
    sizeAndToppings: str
    note: str = ""


class OrderResponse(BaseModel):
    orderId: str
    customerName: str
    customerPhone: str
    deliveryAddress: str
    orderTime: str
    status: OrderStatus
    items: List[OrderItemDetailDto]
    totalPrice: int
    cancelReason: Optional[str] = None
    shippingStatus: ShippingStatus = ShippingStatus.PENDING
    driverName: Optional[str] = None
    driverPhone: Optional[str] = None
    driverPlate: Optional[str] = None
    subTotal: int = 0
    discountAmount: int = 0
    shippingFee: int = 0
    paymentMethod: str = "COD"
    refundStatus: str = "NONE"
    rating: Optional[OrderRatingDto] = None


class ReorderItemDto(BaseModel):
    foodId: str
    drinkName: str
    sizeId: Optional[str] = None
    toppingIds: List[str] = []
    quantity: int
    note: str
    currentUnitPrice: int


class UnavailableReorderItemDto(BaseModel):
    foodId: str
    drinkName: str
    reason: str


class ReorderResponse(BaseModel):
    items: List[ReorderItemDto]
    unavailable: List[UnavailableReorderItemDto]
