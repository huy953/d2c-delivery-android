import asyncio
from datetime import datetime, timedelta
from typing import List, Optional

from fastapi import BackgroundTasks, Body, Depends, FastAPI, Header, Query, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse, RedirectResponse
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.config import USE_REAL_WEBHOOK
from app.database import Base, SessionLocal, engine, get_db
from app.models import FoodItem, FoodOption, Order, OrderItem, OrderRating, StoreState, User, Voucher
from app.schemas import (
    STORE_STATUS_LABELS,
    AuthResponse,
    AvailabilityRequest,
    CancelOrderRequest,
    CreateOrderRequest,
    CreateVoucherRequest,
    FoodItemDto,
    FoodItemUpsertRequest,
    FoodOptionDto,
    LoginRequest,
    OrderItemDetailDto,
    OrderRatingDto,
    OrderResponse,
    RatingRequest,
    RegisterRequest,
    ReorderItemDto,
    ReorderResponse,
    ShippingQuoteRequest,
    ShippingQuoteResponse,
    StoreStatusResponse,
    UnavailableReorderItemDto,
    UpdateOrderStatusRequest,
    UpdateStoreStatusRequest,
    VoucherDto,
    VoucherValidateRequest,
    VoucherValidateResponse,
)
from app.security import (
    AppError,
    create_access_token,
    get_current_user,
    hash_password,
    is_barista_token,
    require_barista,
    verify_password,
)
from app.seed import seed_database
from app.shipping import LALAMOVE_STATUS_MAP, background_lalamove_sync_loop, dispatch_lalamove_order, fetch_lalamove_driver, quote_shipping, simulate_driver_lifecycle

app = FastAPI(
    title="D2C Coffee Shop Backend (Python + SQLite)",
    version="1.0.0",
    description="Backend FastAPI + SQLite + Lalamove Sandbox tương thích 100% với Android App.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def _ensure_sqlite_columns() -> None:
    """Safely add new columns to existing SQLite tables if migrating an older DB file."""
    migrations = {
        "store_state": [
            ("opening_time", "VARCHAR(16) NOT NULL DEFAULT '07:00'"),
            ("closing_time", "VARCHAR(16) NOT NULL DEFAULT '22:00'"),
            ("holidays_csv", "TEXT NOT NULL DEFAULT ''"),
        ],
        "orders": [
            ("payment_method", "VARCHAR(32) NOT NULL DEFAULT 'COD'"),
            ("refund_status", "VARCHAR(32) NOT NULL DEFAULT 'NONE'"),
        ],
    }
    with engine.begin() as conn:
        for table, cols in migrations.items():
            existing = {row[1] for row in conn.execute(text(f"PRAGMA table_info({table})")).fetchall()}
            for col_name, col_def in cols:
                if col_name not in existing:
                    conn.execute(text(f"ALTER TABLE {table} ADD COLUMN {col_name} {col_def}"))


_sync_task: Optional[asyncio.Task] = None


@app.on_event("startup")
async def on_startup():
    global _sync_task
    Base.metadata.create_all(bind=engine)
    _ensure_sqlite_columns()
    db = SessionLocal()
    try:
        seed_database(db)
    finally:
        db.close()
    _sync_task = asyncio.create_task(background_lalamove_sync_loop())


@app.on_event("shutdown")
async def on_shutdown():
    if _sync_task and not _sync_task.done():
        _sync_task.cancel()


@app.exception_handler(AppError)
async def app_error_handler(request: Request, exc: AppError):
    return JSONResponse(status_code=exc.status_code, content={"error": exc.error, "message": exc.message})


# --- Helpers ---
def _food_to_dto(food: FoodItem) -> FoodItemDto:
    sizes = [FoodOptionDto(id=o.option_id, name=o.name, extraPrice=o.extra_price) for o in food.options if o.option_type == "SIZE"]
    toppings = [FoodOptionDto(id=o.option_id, name=o.name, extraPrice=o.extra_price) for o in food.options if o.option_type == "TOPPING"]
    return FoodItemDto(
        id=food.id,
        category=food.category,
        name=food.name,
        description=food.description,
        basePrice=food.base_price,
        sizes=sizes,
        toppings=toppings,
        isAvailable=food.is_available,
        imageUrl=food.image_url,
    )


def _voucher_to_dto(v: Voucher) -> VoucherDto:
    return VoucherDto(
        code=v.code,
        description=v.description,
        discountType=v.discount_type,
        discountValue=v.discount_value,
        minSubTotal=v.min_sub_total,
        maxDiscount=v.max_discount,
        remainingUsage=v.remaining_usage,
        expiryDate=v.expiry_date,
    )


def _order_to_dto(o: Order) -> OrderResponse:
    rating_dto = None
    if o.rating:
        rating_dto = OrderRatingDto(stars=o.rating.stars, comment=o.rating.comment, createdAt=o.rating.created_at)
    return OrderResponse(
        orderId=o.order_id,
        customerName=o.customer_name,
        customerPhone=o.customer_phone,
        deliveryAddress=o.delivery_address,
        orderTime=o.order_time,
        status=o.status,
        items=[
            OrderItemDetailDto(
                drinkName=it.drink_name,
                quantity=it.quantity,
                sizeAndToppings=it.size_and_toppings,
                note=it.note,
            )
            for it in o.items
        ],
        totalPrice=o.total_price,
        cancelReason=o.cancel_reason,
        shippingStatus=o.shipping_status,
        driverName=o.driver_name,
        driverPhone=o.driver_phone,
        driverPlate=o.driver_plate,
        subTotal=o.sub_total,
        discountAmount=o.discount_amount,
        shippingFee=o.shipping_fee,
        paymentMethod=o.payment_method or "COD",
        refundStatus=o.refund_status or "NONE",
        rating=rating_dto,
    )


def _calculate_voucher_discount(voucher: Voucher, sub_total: int) -> tuple[bool, int, str]:
    if voucher.remaining_usage <= 0:
        return False, 0, f"Mã {voucher.code} đã hết lượt sử dụng."
    try:
        exp = datetime.strptime(voucher.expiry_date, "%d/%m/%Y").date()
        if exp < datetime.now().date():
            return False, 0, f"Mã {voucher.code} đã hết hạn sử dụng."
    except ValueError:
        pass
    if sub_total < voucher.min_sub_total:
        return False, 0, f"Đơn tối thiểu {voucher.min_sub_total:,}đ để áp dụng mã {voucher.code}."

    if voucher.discount_type == "PERCENT":
        discount = int(sub_total * voucher.discount_value / 100)
        if voucher.max_discount > 0:
            discount = min(discount, voucher.max_discount)
    else:
        discount = voucher.discount_value

    discount = min(discount, sub_total)
    return True, discount, "Áp dụng mã giảm giá thành công"


# --- 1. Health & Auth ---
@app.get("/", include_in_schema=False)
def root():
    return RedirectResponse(url="/docs")


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/auth/register", response_model=AuthResponse, status_code=201)
def register(req: RegisterRequest, db: Session = Depends(get_db)):
    uname = req.username.strip().lower()
    if db.query(User).filter(User.username == uname).first():
        raise AppError(409, "USERNAME_EXISTS", "Tên đăng nhập đã tồn tại.")

    user = User(
        username=uname,
        password_hash=hash_password(req.password),
        full_name=req.fullName.strip(),
        phone=req.phone.strip(),
        address=req.address.strip(),
        role="USER",
    )
    db.add(user)
    db.commit()
    db.refresh(user)
    return AuthResponse(
        accessToken=create_access_token(user),
        role=user.role,
        fullName=user.full_name,
        phone=user.phone,
        address=user.address,
    )


@app.post("/auth/login", response_model=AuthResponse)
def login(req: LoginRequest, db: Session = Depends(get_db)):
    uname = req.username.strip().lower()
    user = db.query(User).filter(User.username == uname).first()
    if not user or not verify_password(req.password, user.password_hash):
        raise AppError(401, "INVALID_CREDENTIALS", "Sai tên đăng nhập hoặc mật khẩu.")
    return AuthResponse(
        accessToken=create_access_token(user),
        role=user.role,
        fullName=user.full_name,
        phone=user.phone,
        address=user.address,
    )


# --- 2. Store ---
def _parse_holidays(csv_val: Optional[str]) -> List[str]:
    if not csv_val:
        return []
    return [h.strip() for h in csv_val.split(",") if h.strip()]


@app.get("/store/status", response_model=StoreStatusResponse)
def get_store_status(db: Session = Depends(get_db)):
    state = db.query(StoreState).filter(StoreState.id == 1).first()
    code = state.status if state else "OPEN"
    return StoreStatusResponse(
        status=code,
        label=STORE_STATUS_LABELS.get(code, "Đang mở cửa"),
        busyUntil=state.busy_until if state else None,
        openingTime=state.opening_time if state else "07:00",
        closingTime=state.closing_time if state else "22:00",
        holidays=_parse_holidays(state.holidays_csv if state else ""),
    )


@app.put("/store/status", response_model=StoreStatusResponse)
def update_store_status(
    req: UpdateStoreStatusRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    state = db.query(StoreState).filter(StoreState.id == 1).first()
    if not state:
        state = StoreState(id=1, status=req.status.value)
        db.add(state)
    state.status = req.status.value
    minutes_map = {"BUSY_15": 15, "BUSY_30": 30, "BUSY_60": 60, "BUSY_1_DAY": 1440}
    if req.status.value in minutes_map:
        delta = timedelta(minutes=minutes_map[req.status.value])
        fmt = "%d/%m %H:%M" if req.status.value == "BUSY_1_DAY" else "%H:%M"
        state.busy_until = (datetime.now() + delta).strftime(fmt)
    else:
        state.busy_until = None
    if req.openingTime is not None:
        state.opening_time = req.openingTime.strip()
    if req.closingTime is not None:
        state.closing_time = req.closingTime.strip()
    if req.holidays is not None:
        state.holidays_csv = ",".join(h.strip() for h in req.holidays if h.strip())
    db.commit()
    return StoreStatusResponse(
        status=state.status,
        label=STORE_STATUS_LABELS.get(state.status, "Đang mở cửa"),
        busyUntil=state.busy_until,
        openingTime=state.opening_time,
        closingTime=state.closing_time,
        holidays=_parse_holidays(state.holidays_csv),
    )


# --- 3. Menu ---
@app.get("/menu", response_model=List[FoodItemDto])
def get_menu(
    category: Optional[str] = Query(default=None),
    q: Optional[str] = Query(default=None),
    authorization: Optional[str] = Header(default=None),
    db: Session = Depends(get_db),
):
    query = db.query(FoodItem)
    if not is_barista_token(authorization):
        query = query.filter(FoodItem.is_available.is_(True))
    if category and category.strip():
        query = query.filter(FoodItem.category == category.strip())
    if q and q.strip():
        keyword = f"%{q.strip()}%"
        query = query.filter(FoodItem.name.ilike(keyword) | FoodItem.description.ilike(keyword))
    items = query.all()
    return [_food_to_dto(item) for item in items]


@app.get("/menu/categories", response_model=List[str])
def get_categories(db: Session = Depends(get_db)):
    rows = db.query(FoodItem.category).distinct().all()
    return [r[0] for r in rows]


@app.post("/menu", response_model=FoodItemDto, status_code=201)
def create_menu_item(
    req: FoodItemUpsertRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    new_id = str(int(datetime.now().timestamp() * 1000))
    food = FoodItem(
        id=new_id,
        category=req.category.strip(),
        name=req.name.strip(),
        description=req.description.strip(),
        base_price=req.basePrice,
        is_available=req.isAvailable,
        image_url=req.imageUrl,
    )
    for s in req.sizes:
        food.options.append(FoodOption(option_id=s.id, option_type="SIZE", name=s.name, extra_price=s.extraPrice))
    for t in req.toppings:
        food.options.append(FoodOption(option_id=t.id, option_type="TOPPING", name=t.name, extra_price=t.extraPrice))
    db.add(food)
    db.commit()
    db.refresh(food)
    return _food_to_dto(food)


@app.put("/menu/{food_id}", response_model=FoodItemDto)
def update_menu_item(
    food_id: str,
    req: FoodItemUpsertRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    food = db.query(FoodItem).filter(FoodItem.id == food_id).first()
    if not food:
        raise AppError(404, "FOOD_NOT_FOUND", "Không tìm thấy món.")
    food.category = req.category.strip()
    food.name = req.name.strip()
    food.description = req.description.strip()
    food.base_price = req.basePrice
    food.is_available = req.isAvailable
    food.image_url = req.imageUrl
    food.options.clear()
    for s in req.sizes:
        food.options.append(FoodOption(option_id=s.id, option_type="SIZE", name=s.name, extra_price=s.extraPrice))
    for t in req.toppings:
        food.options.append(FoodOption(option_id=t.id, option_type="TOPPING", name=t.name, extra_price=t.extraPrice))
    db.commit()
    db.refresh(food)
    return _food_to_dto(food)


@app.patch("/menu/{food_id}/availability", response_model=FoodItemDto)
def update_availability(
    food_id: str,
    req: AvailabilityRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    food = db.query(FoodItem).filter(FoodItem.id == food_id).first()
    if not food:
        raise AppError(404, "FOOD_NOT_FOUND", "Không tìm thấy món.")
    food.is_available = req.isAvailable
    db.commit()
    db.refresh(food)
    return _food_to_dto(food)


@app.delete("/menu/{food_id}", status_code=204)
def delete_menu_item(
    food_id: str,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    food = db.query(FoodItem).filter(FoodItem.id == food_id).first()
    if not food:
        raise AppError(404, "FOOD_NOT_FOUND", "Không tìm thấy món.")
    db.delete(food)
    db.commit()
    return Response(status_code=204)


# --- 4. Vouchers ---
@app.get("/vouchers", response_model=List[VoucherDto])
def get_vouchers(_: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return [_voucher_to_dto(v) for v in db.query(Voucher).all()]


@app.post("/vouchers/validate", response_model=VoucherValidateResponse)
def validate_voucher(
    req: VoucherValidateRequest,
    _: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    code = req.code.strip().upper()
    voucher = db.query(Voucher).filter(Voucher.code == code).first()
    if not voucher:
        return VoucherValidateResponse(valid=False, discountAmount=0, message=f"Mã {code} không tồn tại.")
    valid, discount, msg = _calculate_voucher_discount(voucher, req.subTotal)
    return VoucherValidateResponse(valid=valid, discountAmount=discount, message=msg)


@app.post("/vouchers", response_model=VoucherDto, status_code=201)
def create_voucher(
    req: CreateVoucherRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    code = req.code.strip().upper()
    if db.query(Voucher).filter(Voucher.code == code).first():
        raise AppError(409, "VOUCHER_EXISTS", f"Mã giảm giá {code} đã tồn tại.")
    voucher = Voucher(
        code=code,
        description=req.description.strip(),
        discount_type=req.discountType.value,
        discount_value=req.discountValue,
        min_sub_total=req.minSubTotal,
        max_discount=req.maxDiscount,
        remaining_usage=req.maxUsage,
        expiry_date=req.expiryDate,
    )
    db.add(voucher)
    db.commit()
    db.refresh(voucher)
    return _voucher_to_dto(voucher)


# --- 5. Shipping ---
@app.post("/shipping/quote", response_model=ShippingQuoteResponse)
def shipping_quote(req: ShippingQuoteRequest, _: User = Depends(get_current_user)):
    fee, dist_km, provider, _ = quote_shipping(req.deliveryAddress, req.lat, req.lng)
    return ShippingQuoteResponse(fee=fee, distanceKm=dist_km, provider=provider)


# --- 6. Orders ---
@app.post("/orders", response_model=OrderResponse, status_code=201)
def create_order(
    req: CreateOrderRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    store = db.query(StoreState).filter(StoreState.id == 1).first()
    if store:
        if store.status != "OPEN":
            raise AppError(400, "STORE_UNAVAILABLE", "Quán hiện đang bận hoặc đã đóng cửa.")
        now = datetime.now()
        today_full = now.strftime("%d/%m/%Y")
        today_short = now.strftime("%d/%m")
        holidays = _parse_holidays(store.holidays_csv)
        if today_full in holidays or today_short in holidays:
            raise AppError(400, "STORE_UNAVAILABLE", "Hôm nay quán nghỉ lễ, tạm ngưng nhận đơn.")
        now_hm = now.strftime("%H:%M")
        if store.opening_time and store.closing_time and store.opening_time < store.closing_time:
            if not (store.opening_time <= now_hm <= store.closing_time):
                raise AppError(
                    400,
                    "STORE_UNAVAILABLE",
                    f"Quán chỉ nhận đơn trong khung giờ {store.opening_time} - {store.closing_time}.",
                )

    sub_total = 0
    built_items: List[OrderItem] = []

    for item_req in req.items:
        food = db.query(FoodItem).filter(FoodItem.id == item_req.foodId).first()
        if not food:
            raise AppError(404, "FOOD_NOT_FOUND", f"Không tìm thấy món ID {item_req.foodId}.")
        if not food.is_available:
            raise AppError(400, "FOOD_UNAVAILABLE", f"Món {food.name} hiện đã hết hàng.")

        sizes = [o for o in food.options if o.option_type == "SIZE"]
        toppings = [o for o in food.options if o.option_type == "TOPPING"]

        selected_size = None
        if sizes:
            if item_req.sizeId:
                selected_size = next((s for s in sizes if s.option_id == item_req.sizeId), None)
                if not selected_size:
                    raise AppError(400, "INVALID_OPTION", f"Size không hợp lệ cho món {food.name}.")
            else:
                selected_size = sizes[0]

        selected_toppings = []
        for tid in item_req.toppingIds:
            found_t = next((t for t in toppings if t.option_id == tid), None)
            if not found_t:
                raise AppError(400, "INVALID_OPTION", f"Topping {tid} không hợp lệ cho món {food.name}.")
            selected_toppings.append(found_t)

        unit_price = food.base_price + (selected_size.extra_price if selected_size else 0) + sum(t.extra_price for t in selected_toppings)
        sub_total += unit_price * item_req.quantity

        summary_parts = []
        if selected_size:
            summary_parts.append(selected_size.name)
        if selected_toppings:
            summary_parts.append(", ".join(t.name for t in selected_toppings))
        if item_req.note.strip():
            summary_parts.append(f"Ghi chú: {item_req.note.strip()}")
        summary = " • ".join(summary_parts) if summary_parts else "Tiêu chuẩn"

        built_items.append(
            OrderItem(
                food_id=food.id,
                drink_name=food.name,
                size_id=selected_size.option_id if selected_size else None,
                topping_ids_csv=",".join(t.option_id for t in selected_toppings),
                size_and_toppings=summary,
                quantity=item_req.quantity,
                note=item_req.note.strip(),
                unit_price=unit_price,
            )
        )

    discount_amount = 0
    if req.voucherCode and req.voucherCode.strip():
        vcode = req.voucherCode.strip().upper()
        voucher = db.query(Voucher).filter(Voucher.code == vcode).first()
        if not voucher:
            raise AppError(404, "VOUCHER_NOT_FOUND", f"Không tìm thấy mã {vcode}.")
        valid, discount_amount, msg = _calculate_voucher_discount(voucher, sub_total)
        if not valid:
            raise AppError(400, "VOUCHER_MIN_SUBTOTAL", msg)
        voucher.remaining_usage -= 1

    shipping_fee, _, _, _ = quote_shipping(req.deliveryAddress, req.lat, req.lng)
    total_price = max(0, sub_total - discount_amount) + shipping_fee

    order_count = db.query(Order).count()
    order_id = f"CF-{105 + order_count}"
    order = Order(
        order_id=order_id,
        user_id=current_user.id,
        customer_name=req.customerName.strip(),
        customer_phone=req.customerPhone.strip(),
        delivery_address=req.deliveryAddress.strip(),
        dropoff_lat=str(req.lat) if req.lat is not None else None,
        dropoff_lng=str(req.lng) if req.lng is not None else None,
        order_time=datetime.now().strftime("%H:%M %d/%m/%Y"),
        status="NEW",
        sub_total=sub_total,
        discount_amount=discount_amount,
        shipping_fee=shipping_fee,
        total_price=total_price,
        payment_method=req.paymentMethod.strip().upper() if req.paymentMethod else "COD",
        refund_status="NONE",
        shipping_status="PENDING",
        items=built_items,
    )
    db.add(order)
    db.commit()
    db.refresh(order)
    return _order_to_dto(order)


@app.get("/orders", response_model=List[OrderResponse])
def get_orders(
    status: Optional[str] = Query(default=None),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    query = db.query(Order)
    if current_user.role != "BARISTA":
        query = query.filter(Order.user_id == current_user.id)
    if status and status.strip():
        query = query.filter(Order.status == status.strip().upper())
    orders = query.order_by(Order.created_at.desc()).all()
    return [_order_to_dto(o) for o in orders]


@app.get("/orders/{order_id}", response_model=OrderResponse)
def get_order_detail(
    order_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if current_user.role != "BARISTA" and order.user_id != current_user.id:
        raise AppError(403, "FORBIDDEN", "Bạn không có quyền xem đơn hàng này.")
    return _order_to_dto(order)


@app.patch("/orders/{order_id}/status", response_model=OrderResponse)
def update_order_status(
    order_id: str,
    req: UpdateOrderStatusRequest,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if req.status.value == "CANCELLED" and not (req.cancelReason and req.cancelReason.strip()):
        raise AppError(400, "CANCEL_REASON_REQUIRED", "Vui lòng nhập lý do từ chối đơn.")
    prev_status = order.status
    order.status = req.status.value
    if req.cancelReason:
        order.cancel_reason = req.cancelReason.strip()
    if order.status == "CANCELLED" and order.payment_method == "QR_BANKING" and order.refund_status == "NONE":
        order.refund_status = "PENDING_REFUND"
    elif prev_status == "CANCELLED" and order.status != "CANCELLED":
        order.cancel_reason = None
        order.refund_status = "NONE"
    db.commit()
    db.refresh(order)
    return _order_to_dto(order)


@app.post("/orders/{order_id}/confirm-refund", response_model=OrderResponse)
def confirm_refund(
    order_id: str,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if order.status != "CANCELLED":
        raise AppError(400, "INVALID_STATE", "Chỉ xác nhận hoàn tiền cho đơn đã hủy.")
    order.refund_status = "REFUNDED"
    db.commit()
    db.refresh(order)
    return _order_to_dto(order)


@app.post("/orders/{order_id}/cancel", response_model=OrderResponse)
def cancel_order(
    order_id: str,
    req: CancelOrderRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if current_user.role != "BARISTA" and order.user_id != current_user.id:
        raise AppError(403, "FORBIDDEN", "Bạn không có quyền hủy đơn này.")
    if order.status != "NEW":
        raise AppError(400, "INVALID_TRANSITION", "Chỉ có thể hủy đơn khi quán chưa xác nhận pha chế.")
    order.status = "CANCELLED"
    order.cancel_reason = f"Khách hủy: {req.reason.strip()}"
    if order.payment_method == "QR_BANKING":
        order.refund_status = "PENDING_REFUND"
    db.commit()
    db.refresh(order)
    return _order_to_dto(order)


@app.post("/orders/{order_id}/call-shipper", response_model=OrderResponse)
def call_shipper(
    order_id: str,
    background_tasks: BackgroundTasks,
    _: User = Depends(require_barista),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if order.status != "READY" or order.shipping_status != "PENDING":
        raise AppError(400, "INVALID_SHIPPING_STATE", "Đơn phải ở trạng thái Hoàn tất và chưa gọi Shipper.")

    external_id = dispatch_lalamove_order(order)
    order.external_shipping_id = external_id
    order.shipping_status = "SEARCHING"
    db.commit()
    db.refresh(order)

    if not (USE_REAL_WEBHOOK and external_id):
        background_tasks.add_task(simulate_driver_lifecycle, order.order_id)
    return _order_to_dto(order)


@app.post("/orders/{order_id}/rating", response_model=OrderResponse)
def rate_order(
    order_id: str,
    req: RatingRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if order.user_id != current_user.id:
        raise AppError(403, "FORBIDDEN", "Bạn không có quyền đánh giá đơn này.")
    if order.shipping_status != "DELIVERED":
        raise AppError(400, "ORDER_NOT_DELIVERED", "Chỉ có thể đánh giá sau khi giao thành công.")
    if order.rating:
        raise AppError(409, "ALREADY_RATED", "Đơn hàng này đã được đánh giá.")

    rating = OrderRating(
        order_id=order.order_id,
        stars=req.stars,
        comment=req.comment.strip() if req.comment else None,
        created_at=datetime.now().strftime("%H:%M %d/%m/%Y"),
    )
    db.add(rating)
    db.commit()
    db.refresh(order)
    return _order_to_dto(order)


@app.get("/orders/{order_id}/reorder", response_model=ReorderResponse)
def reorder(
    order_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    order = db.query(Order).filter(Order.order_id == order_id).first()
    if not order:
        raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
    if current_user.role != "BARISTA" and order.user_id != current_user.id:
        raise AppError(403, "FORBIDDEN", "Bạn không có quyền xem đơn này.")

    available_items: List[ReorderItemDto] = []
    unavailable_items: List[UnavailableReorderItemDto] = []

    for it in order.items:
        food = db.query(FoodItem).filter(FoodItem.id == it.food_id).first()
        if not food or not food.is_available:
            unavailable_items.append(
                UnavailableReorderItemDto(
                    foodId=it.food_id,
                    drinkName=it.drink_name,
                    reason="Món tạm hết hàng hoặc không còn bán",
                )
            )
            continue

        topping_ids = [t for t in it.topping_ids_csv.split(",") if t]
        sizes = [o for o in food.options if o.option_type == "SIZE"]
        toppings = [o for o in food.options if o.option_type == "TOPPING"]
        size_extra = next((s.extra_price for s in sizes if s.option_id == it.size_id), 0)
        topping_extra = sum(t.extra_price for t in toppings if t.option_id in topping_ids)

        available_items.append(
            ReorderItemDto(
                foodId=food.id,
                drinkName=food.name,
                sizeId=it.size_id,
                toppingIds=topping_ids,
                quantity=it.quantity,
                note=it.note,
                currentUnitPrice=food.base_price + size_extra + topping_extra,
            )
        )

    return ReorderResponse(items=available_items, unavailable=unavailable_items)


# --- 7. Webhook (Hỗ trợ cả format Lalamove v3 thật và format test thủ công) ---
@app.get("/webhooks/shipper")
def shipper_webhook_verify():
    return {"status": "ok"}


@app.post("/webhooks/shipper")
async def shipper_webhook(
    payload: Optional[dict] = Body(
        default=None,
        example={"orderId": "CF-116", "shippingStatus": "DELIVERED"},
    ),
    db: Session = Depends(get_db),
):
    if not payload:
        return {"status": "ok"}

    # 1. Format test thủ công: {"orderId": "CF-105", "shippingStatus": "DELIVERING", ...}
    if "orderId" in payload and "shippingStatus" in payload:
        order = db.query(Order).filter(Order.order_id == payload["orderId"]).first()
        if not order:
            raise AppError(404, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.")
        order.shipping_status = payload["shippingStatus"]
        if payload.get("driverName"):
            order.driver_name = payload["driverName"]
        if payload.get("driverPhone"):
            order.driver_phone = payload["driverPhone"]
        if payload.get("driverPlate"):
            order.driver_plate = payload["driverPlate"]
        db.commit()
        return {"status": "ok", "mode": "manual"}

    # 2. Format Lalamove v3 Webhook: {"eventType": "...", "data": {"order": {...}, "driver": {...}}}
    data = payload.get("data", {})
    order_obj = data.get("order", data)
    lalamove_order_id = order_obj.get("orderId") or data.get("orderId")
    if not lalamove_order_id:
        return {"status": "ignored", "reason": "missing_order_id"}

    order = db.query(Order).filter(Order.external_shipping_id == lalamove_order_id).first()
    if not order:
        return {"status": "ignored", "reason": f"unknown_external_id:{lalamove_order_id}"}

    raw_status = (order_obj.get("status") or "").upper()
    if raw_status in LALAMOVE_STATUS_MAP:
        order.shipping_status = LALAMOVE_STATUS_MAP[raw_status]

    driver_obj = data.get("driver") or {}
    driver_id = driver_obj.get("driverId") or order_obj.get("driverId")
    if driver_id and not driver_obj.get("name"):
        fetched = fetch_lalamove_driver(lalamove_order_id, driver_id)
        if fetched:
            driver_obj = fetched

    if driver_obj.get("name"):
        order.driver_name = driver_obj["name"]
    if driver_obj.get("phone"):
        order.driver_phone = driver_obj["phone"]
    if driver_obj.get("plateNumber"):
        order.driver_plate = driver_obj["plateNumber"]

    if order.driver_name and order.shipping_status == "SEARCHING":
        order.shipping_status = "DELIVERING"

    db.commit()
    print(f"[Lalamove Webhook] order={order.order_id} ext={lalamove_order_id} status={order.shipping_status} driver={order.driver_name}")
    return {"status": "ok", "mode": "lalamove"}
