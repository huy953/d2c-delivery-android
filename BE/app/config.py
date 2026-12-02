import os
from pathlib import Path
from dotenv import load_dotenv

BASE_DIR = Path(__file__).resolve().parent.parent
load_dotenv(BASE_DIR / ".env")

DB_PATH = BASE_DIR / "be_demo.db"

SHIPPING_MODE = os.getenv("SHIPPING_MODE", "mock").strip().lower()
USE_REAL_WEBHOOK = os.getenv("USE_REAL_WEBHOOK", "false").strip().lower() in ("1", "true", "yes")

LALAMOVE_BASE_URL = os.getenv("LALAMOVE_BASE_URL", "https://rest.sandbox.lalamove.com").rstrip("/")
LALAMOVE_MARKET = os.getenv("LALAMOVE_MARKET", "VN").strip().upper()
LALAMOVE_API_KEY = os.getenv("LALAMOVE_API_KEY", "").strip()
LALAMOVE_API_SECRET = os.getenv("LALAMOVE_API_SECRET", "").strip()

STORE_ADDRESS = os.getenv("STORE_ADDRESS", "Crescent Mall, 101 Tôn Dật Tiên, Tân Phú, Quận 7, TP.HCM")
STORE_PHONE = os.getenv("STORE_PHONE", "+84900000001")
STORE_LAT = float(os.getenv("STORE_LAT", "10.7289"))
STORE_LNG = float(os.getenv("STORE_LNG", "106.7190"))

JWT_SECRET = os.getenv("JWT_SECRET", "d2c-coffee-shop-dev-jwt-secret-key-minimum-256-bits-2026")
JWT_EXPIRE_HOURS = int(os.getenv("JWT_EXPIRE_HOURS", "168"))
