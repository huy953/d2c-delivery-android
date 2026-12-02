import asyncio
import hashlib
import hmac
import json
import math
import time
import uuid
from dataclasses import dataclass
from datetime import datetime, timedelta
from typing import Dict, Optional, Tuple

import httpx

from app.config import (
    LALAMOVE_API_KEY,
    LALAMOVE_API_SECRET,
    LALAMOVE_BASE_URL,
    LALAMOVE_MARKET,
    SHIPPING_MODE,
    STORE_ADDRESS,
    STORE_LAT,
    STORE_LNG,
    STORE_PHONE,
)
from app.database import SessionLocal
from app.models import Order


@dataclass
class CachedQuotation:
    quotation_id: str
    pickup_stop_id: str
    dropoff_stop_id: str
    expires_at: datetime


_quotation_cache: Dict[str, CachedQuotation] = {}


def is_lalamove_enabled() -> bool:
    return (
        SHIPPING_MODE == "lalamove"
        and bool(LALAMOVE_API_KEY)
        and bool(LALAMOVE_API_SECRET)
        and not LALAMOVE_API_KEY.endswith("your_key_here")
    )


def _normalize_vn_phone(phone: str) -> str:
    digits = "".join(ch for ch in (phone or "") if ch.isdigit())
    if not digits:
        return "+84900000002"
    if digits.startswith("84"):
        return f"+{digits}"
    if digits.startswith("0"):
        return f"+84{digits[1:]}"
    return f"+84{digits}"


def _haversine_km(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    r = 6371.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lng2 - lng1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return max(0.5, round(2 * r * math.asin(math.sqrt(a)), 1))


def _resolve_coordinates(address: str, lat: Optional[float], lng: Optional[float]) -> Tuple[float, float]:
    if lat is not None and lng is not None:
        return lat, lng
    # Tọa độ giả lập quanh TP.HCM khi client chưa gửi lat/lng
    offset = (len(address.strip()) % 10) * 0.004
    return round(10.7626 + offset, 6), round(106.6602 + offset, 6)


def _sign_lalamove_request(method: str, path: str, body_str: str) -> dict:
    timestamp = str(int(time.time() * 1000))
    raw_sig = f"{timestamp}\r\n{method.upper()}\r\n{path}\r\n\r\n{body_str}"
    signature = hmac.new(
        LALAMOVE_API_SECRET.encode("utf-8"),
        raw_sig.encode("utf-8"),
        hashlib.sha256,
    ).hexdigest()
    return {
        "Authorization": f"hmac {LALAMOVE_API_KEY}:{timestamp}:{signature}",
        "Market": LALAMOVE_MARKET,
        "Request-ID": str(uuid.uuid4()),
        "Content-Type": "application/json",
    }


def _mock_quote(address: str, lat: Optional[float], lng: Optional[float]) -> Tuple[int, float, str, Optional[str]]:
    if lat is not None and lng is not None:
        dist_km = _haversine_km(STORE_LAT, STORE_LNG, lat, lng)
    else:
        dist_km = round(min(8.5, max(1.2, 1.5 + (len(address.strip()) % 12) * 0.3)), 1)
    fee = max(15000, int(dist_km * 5000))
    return fee, dist_km, "MockLalamove", None


def quote_shipping(
    address: str,
    lat: Optional[float] = None,
    lng: Optional[float] = None,
) -> Tuple[int, float, str, Optional[str]]:
    if not is_lalamove_enabled():
        return _mock_quote(address, lat, lng)

    target_lat, target_lng = _resolve_coordinates(address, lat, lng)
    path = "/v3/quotations"
    payload = {
        "data": {
            "serviceType": "MOTORCYCLE",
            "language": "vi_VN",
            "stops": [
                {
                    "coordinates": {"lat": str(STORE_LAT), "lng": str(STORE_LNG)},
                    "address": STORE_ADDRESS,
                },
                {
                    "coordinates": {"lat": str(target_lat), "lng": str(target_lng)},
                    "address": address,
                },
            ],
        }
    }
    body_str = json.dumps(payload, separators=(",", ":"), ensure_ascii=False)
    headers = _sign_lalamove_request("POST", path, body_str)

    try:
        with httpx.Client(timeout=10.0) as client:
            resp = client.post(f"{LALAMOVE_BASE_URL}{path}", content=body_str.encode("utf-8"), headers=headers)
        if resp.status_code in (200, 201):
            data = resp.json().get("data", {})
            quotation_id = data.get("quotationId")
            total_str = data.get("priceBreakdown", {}).get("total", "15000")
            fee = int(float(total_str))
            dist_meters = int(data.get("distance", {}).get("value", 1500))
            dist_km = max(0.1, round(dist_meters / 1000.0, 1))
            stops = data.get("stops", [])
            if quotation_id and len(stops) >= 2:
                _quotation_cache[quotation_id] = CachedQuotation(
                    quotation_id=quotation_id,
                    pickup_stop_id=stops[0].get("stopId", ""),
                    dropoff_stop_id=stops[1].get("stopId", ""),
                    expires_at=datetime.utcnow() + timedelta(minutes=5),
                )
            return fee, dist_km, "Lalamove", quotation_id
        print(f"[Lalamove Quote Warning] HTTP {resp.status_code}: {resp.text}")
    except Exception as exc:
        print(f"[Lalamove Quote Error] {exc}")

    # Fallback mượt mà nếu Sandbox lỗi mạng hoặc vượt giới hạn
    return _mock_quote(address, lat, lng)


def dispatch_lalamove_order(order: Order) -> Optional[str]:
    if not is_lalamove_enabled():
        return None

    lat = float(order.dropoff_lat) if order.dropoff_lat else None
    lng = float(order.dropoff_lng) if order.dropoff_lng else None
    _, _, _, quotation_id = quote_shipping(order.delivery_address, lat, lng)
    cached = _quotation_cache.get(quotation_id or "")
    if not cached or not cached.pickup_stop_id or not cached.dropoff_stop_id:
        return None

    path = "/v3/orders"
    payload = {
        "data": {
            "quotationId": cached.quotation_id,
            "sender": {
                "stopId": cached.pickup_stop_id,
                "name": "Coffee Shop D2C",
                "phone": _normalize_vn_phone(STORE_PHONE),
            },
            "recipients": [
                {
                    "stopId": cached.dropoff_stop_id,
                    "name": order.customer_name,
                    "phone": _normalize_vn_phone(order.customer_phone),
                    "remarks": f"Đơn {order.order_id} - Thu hộ {order.total_price}đ",
                }
            ],
            "isPODEnabled": True,
        }
    }
    body_str = json.dumps(payload, separators=(",", ":"), ensure_ascii=False)
    headers = _sign_lalamove_request("POST", path, body_str)

    try:
        with httpx.Client(timeout=12.0) as client:
            resp = client.post(f"{LALAMOVE_BASE_URL}{path}", content=body_str.encode("utf-8"), headers=headers)
        if resp.status_code in (200, 201):
            data = resp.json().get("data", {})
            return data.get("orderId")
        print(f"[Lalamove Order Warning] HTTP {resp.status_code}: {resp.text}")
    except Exception as exc:
        print(f"[Lalamove Order Error] {exc}")
    return None


LALAMOVE_STATUS_MAP = {
    "ASSIGNING_DRIVER": "SEARCHING",
    "ON_GOING": "ARRIVED_AT_STORE",
    "PICKED_UP": "PICKED_UP",
    "COMPLETED": "DELIVERED",
    "CANCELED": "PENDING",
    "REJECTED": "PENDING",
    "EXPIRED": "PENDING",
}

_SHIPPING_RANK = {
    "PENDING": 0,
    "SEARCHING": 1,
    "ARRIVED_AT_STORE": 2,
    "PICKED_UP": 3,
    "DELIVERING": 4,
    "DELIVERED": 5,
}


def fetch_lalamove_driver(lalamove_order_id: str, driver_id: str) -> Optional[dict]:
    """Lấy thông tin tài xế (name, phone, plateNumber) từ Lalamove v3 khi webhook chỉ gửi driverId."""
    if not is_lalamove_enabled() or not lalamove_order_id or not driver_id:
        return None
    path = f"/v3/orders/{lalamove_order_id}/drivers/{driver_id}"
    headers = _sign_lalamove_request("GET", path, "")
    try:
        with httpx.Client(timeout=10.0) as client:
            resp = client.get(f"{LALAMOVE_BASE_URL}{path}", headers=headers)
        if resp.status_code == 200:
            return resp.json().get("data", {})
        print(f"[Lalamove Driver Warning] HTTP {resp.status_code}: {resp.text}")
    except Exception as exc:
        print(f"[Lalamove Driver Error] {exc}")
    return None


async def _fetch_lalamove_order_state(
    client: httpx.AsyncClient,
    order_id: str,
    ext_id: str,
    need_driver: bool,
) -> Optional[Tuple[str, Optional[str], Optional[dict]]]:
    """Lấy trạng thái mới nhất (và tài xế nếu thiếu) của 1 đơn từ Lalamove v3 bất đồng bộ."""
    path = f"/v3/orders/{ext_id}"
    headers = _sign_lalamove_request("GET", path, "")
    try:
        resp = await client.get(f"{LALAMOVE_BASE_URL}{path}", headers=headers)
        if resp.status_code != 200:
            return None
        data = resp.json().get("data", {})
        raw_status = (data.get("status") or "").upper()
        mapped = LALAMOVE_STATUS_MAP.get(raw_status)
        driver_info = None
        driver_id = data.get("driverId")
        if need_driver and driver_id:
            d_path = f"/v3/orders/{ext_id}/drivers/{driver_id}"
            d_headers = _sign_lalamove_request("GET", d_path, "")
            d_resp = await client.get(f"{LALAMOVE_BASE_URL}{d_path}", headers=d_headers)
            if d_resp.status_code == 200:
                driver_info = d_resp.json().get("data", {})
        return order_id, mapped, driver_info
    except Exception:
        return None


async def background_lalamove_sync_loop() -> None:
    """Chạy nền mỗi 5s để đồng bộ song song tất cả đơn đang giao từ Lalamove mà không làm chậm GET /orders."""
    while True:
        await asyncio.sleep(5)
        if not is_lalamove_enabled():
            continue

        db = SessionLocal()
        try:
            active_orders = (
                db.query(Order)
                .filter(
                    Order.external_shipping_id.isnot(None),
                    Order.shipping_status.in_(("SEARCHING", "ARRIVED_AT_STORE", "PICKED_UP", "DELIVERING")),
                )
                .all()
            )
            targets = [
                (o.order_id, o.external_shipping_id, not bool(o.driver_name))
                for o in active_orders
                if o.external_shipping_id
            ]
        finally:
            db.close()

        if not targets:
            continue

        async with httpx.AsyncClient(timeout=3.0) as client:
            results = await asyncio.gather(
                *[_fetch_lalamove_order_state(client, oid, ext_id, need_drv) for oid, ext_id, need_drv in targets]
            )

        updates = [r for r in results if r is not None]
        if not updates:
            continue

        db = SessionLocal()
        try:
            changed = False
            for oid, mapped, driver_info in updates:
                order = db.query(Order).filter(Order.order_id == oid).first()
                if not order:
                    continue
                if mapped and _SHIPPING_RANK.get(mapped, 0) > _SHIPPING_RANK.get(order.shipping_status, 0):
                    order.shipping_status = mapped
                    changed = True
                if driver_info:
                    order.driver_name = driver_info.get("name") or order.driver_name
                    order.driver_phone = driver_info.get("phone") or order.driver_phone
                    order.driver_plate = driver_info.get("plateNumber") or order.driver_plate
                    changed = True
            if changed:
                db.commit()
        finally:
            db.close()


async def simulate_driver_lifecycle(order_id: str) -> None:
    """Tự động nối tiếp các mốc còn lại (Đã đến quán -> Đã lấy món -> Đang giao -> Hoàn thành), giữ nguyên tài xế thật nếu Lalamove Sandbox đã gán."""
    stages = [
        (2, "ARRIVED_AT_STORE", True),
        (2, "PICKED_UP", False),
        (2, "DELIVERING", False),
        (3, "DELIVERED", False),
    ]
    for delay_sec, next_status, assign_fallback_driver in stages:
        await asyncio.sleep(delay_sec)
        db = SessionLocal()
        try:
            order = db.query(Order).filter(Order.order_id == order_id).first()
            if not order or order.status == "CANCELLED" or order.shipping_status == "DELIVERED":
                return
            if assign_fallback_driver and not order.driver_name:
                order.driver_name = "Nguyễn Văn Hùng (Lalamove)"
                order.driver_phone = "0988776655"
                order.driver_plate = "59-X3 888.99"
            if _SHIPPING_RANK.get(next_status, 0) > _SHIPPING_RANK.get(order.shipping_status, 0):
                order.shipping_status = next_status
            db.commit()
        finally:
            db.close()
