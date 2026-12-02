from datetime import datetime
from sqlalchemy import Boolean, Column, DateTime, ForeignKey, Integer, String, Text
from sqlalchemy.orm import relationship

from app.database import Base


class User(Base):
    __tablename__ = "users"

    id = Column(Integer, primary_key=True, autoincrement=True)
    username = Column(String(64), unique=True, nullable=False, index=True)
    password_hash = Column(String(256), nullable=False)
    full_name = Column(String(128), nullable=False)
    phone = Column(String(32), nullable=False, default="")
    address = Column(String(256), nullable=False, default="")
    role = Column(String(16), nullable=False, default="USER")  # USER | BARISTA


class StoreState(Base):
    __tablename__ = "store_state"

    id = Column(Integer, primary_key=True, default=1)
    status = Column(String(32), nullable=False, default="OPEN")  # OPEN, BUSY_15, BUSY_30, BUSY_60, BUSY_1_DAY, CLOSED
    busy_until = Column(String(64), nullable=True)
    opening_time = Column(String(16), nullable=False, default="07:00")
    closing_time = Column(String(16), nullable=False, default="22:00")
    holidays_csv = Column(Text, nullable=False, default="")


class FoodItem(Base):
    __tablename__ = "food_items"

    id = Column(String(64), primary_key=True)
    category = Column(String(64), nullable=False, index=True)
    name = Column(String(128), nullable=False)
    description = Column(Text, nullable=False, default="")
    base_price = Column(Integer, nullable=False)
    is_available = Column(Boolean, nullable=False, default=True)
    image_url = Column(String(512), nullable=True)

    options = relationship("FoodOption", back_populates="food", cascade="all, delete-orphan")


class FoodOption(Base):
    __tablename__ = "food_options"

    id = Column(Integer, primary_key=True, autoincrement=True)
    food_id = Column(String(64), ForeignKey("food_items.id", ondelete="CASCADE"), nullable=False)
    option_id = Column(String(64), nullable=False)
    option_type = Column(String(16), nullable=False)  # SIZE | TOPPING
    name = Column(String(128), nullable=False)
    extra_price = Column(Integer, nullable=False, default=0)

    food = relationship("FoodItem", back_populates="options")


class Voucher(Base):
    __tablename__ = "vouchers"

    code = Column(String(64), primary_key=True)
    description = Column(String(256), nullable=False)
    discount_type = Column(String(32), nullable=False)  # PERCENT | FIXED_AMOUNT
    discount_value = Column(Integer, nullable=False)
    min_sub_total = Column(Integer, nullable=False, default=0)
    max_discount = Column(Integer, nullable=False, default=0)
    remaining_usage = Column(Integer, nullable=False, default=50)
    expiry_date = Column(String(32), nullable=False, default="31/12/2026")


class Order(Base):
    __tablename__ = "orders"

    order_id = Column(String(32), primary_key=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    customer_name = Column(String(128), nullable=False)
    customer_phone = Column(String(32), nullable=False, default="")
    delivery_address = Column(String(256), nullable=False, default="")
    dropoff_lat = Column(String(32), nullable=True)
    dropoff_lng = Column(String(32), nullable=True)
    order_time = Column(String(64), nullable=False)
    created_at = Column(DateTime, nullable=False, default=datetime.utcnow)

    status = Column(String(32), nullable=False, default="NEW")  # NEW | PREPARING | READY | CANCELLED
    cancel_reason = Column(String(256), nullable=True)
    payment_method = Column(String(32), nullable=False, default="COD")  # COD | QR_BANKING
    refund_status = Column(String(32), nullable=False, default="NONE")  # NONE | PENDING_REFUND | REFUNDED

    sub_total = Column(Integer, nullable=False, default=0)
    discount_amount = Column(Integer, nullable=False, default=0)
    shipping_fee = Column(Integer, nullable=False, default=0)
    total_price = Column(Integer, nullable=False, default=0)

    shipping_status = Column(String(32), nullable=False, default="PENDING")  # PENDING | SEARCHING | DELIVERING | DELIVERED
    external_shipping_id = Column(String(128), nullable=True)
    driver_name = Column(String(128), nullable=True)
    driver_phone = Column(String(32), nullable=True)
    driver_plate = Column(String(32), nullable=True)

    items = relationship("OrderItem", back_populates="order", cascade="all, delete-orphan")
    rating = relationship("OrderRating", back_populates="order", uselist=False, cascade="all, delete-orphan")


class OrderItem(Base):
    __tablename__ = "order_items"

    id = Column(Integer, primary_key=True, autoincrement=True)
    order_id = Column(String(32), ForeignKey("orders.order_id", ondelete="CASCADE"), nullable=False)
    food_id = Column(String(64), nullable=False)
    drink_name = Column(String(128), nullable=False)
    size_id = Column(String(64), nullable=True)
    topping_ids_csv = Column(String(256), nullable=False, default="")
    size_and_toppings = Column(String(512), nullable=False, default="Tiêu chuẩn")
    quantity = Column(Integer, nullable=False, default=1)
    note = Column(String(256), nullable=False, default="")
    unit_price = Column(Integer, nullable=False, default=0)

    order = relationship("Order", back_populates="items")


class OrderRating(Base):
    __tablename__ = "order_ratings"

    id = Column(Integer, primary_key=True, autoincrement=True)
    order_id = Column(String(32), ForeignKey("orders.order_id", ondelete="CASCADE"), unique=True, nullable=False)
    stars = Column(Integer, nullable=False)
    comment = Column(String(512), nullable=True)
    created_at = Column(String(64), nullable=False)

    order = relationship("Order", back_populates="rating")
