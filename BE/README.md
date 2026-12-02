# 🐍 Coffee Shop App — BE_demo (Python FastAPI + SQLite)

Backend chính của đồ án **Coffee Shop App**, viết bằng **Python (FastAPI) + SQLite + Lalamove v3 Sandbox**, tương thích 100% với ứng dụng Android tại `../android` (cổng `8000`).

---

## 🛠️ Tech Stack
* **Web Framework:** FastAPI + Uvicorn (`http://localhost:8000/docs`)
* **Database:** SQLite (`be_demo.db`) + SQLAlchemy (bật sẵn `PRAGMA journal_mode=WAL` và `foreign_keys=ON`)
* **Auth:** JWT (`PyJWT`) + PBKDF2-HMAC-SHA256 (`USER` / `BARISTA`)
* **Shipper Integration:** Lalamove v3 Sandbox API (`HMAC-SHA256`) + `httpx` + Webhook qua `ngrok`

---

## 🚀 Cách chạy nhanh (`run-be-demo.bat`)

Nhấp đúp **[run-be-demo.bat](run-be-demo.bat)** (tự tạo `.venv`, cài thư viện trong `requirements.txt`, khởi tạo SQLite `be_demo.db` và nạp dữ liệu mẫu), sau đó chọn 1 trong 2 chế độ:

| Chế độ | Khi nào dùng? | Cách hoạt động |
| :--- | :--- | :--- |
| **`1` — Không dùng `ngrok`** *(mặc định)* | Demo nhanh / bảo vệ đồ án | Đẩy đơn lên Lalamove Sandbox (nếu có key) và tự giả lập tài xế sau 3s → giao thành công sau 10s. |
| **`2` — Dùng `ngrok` + Webhook thật** | Test/chứng minh Webhook thật từ Lalamove | Tự mở cửa sổ `ngrok http 8000`, in sẵn link `https://.../webhooks/shipper` để dán vào Lalamove Partner Portal (**API KEYS → Webhooks**). |

---

## 🔑 Dữ liệu mẫu tự động nạp (`app/seed.py`)
* **Tài khoản:** `barista` / `123456` (`BARISTA`) và `khach` / `123456` (`USER`).
* **Thực đơn:** 7 món (Cà phê & Bánh ngọt) kèm Size/Topping.
* **Voucher:** `COFFEE10` (10%, tối đa 20k, đơn từ 80k), `GIAM15K`, `KHAO20K`.

---

## 🔌 Nhóm API chính
* **Auth:** `POST /auth/register`, `POST /auth/login`
* **Store:** `GET /store/status`, `PUT /store/status` *(hỗ trợ `OPEN`, `BUSY_15`, `BUSY_30`, `BUSY_60`, `BUSY_1_DAY`, `CLOSED`, `openingTime`, `closingTime`, `holidays`)*
* **Menu:** `GET /menu` *(Khách chỉ thấy món `isAvailable=true`, Barista thấy tất cả)*, `GET /menu/categories`, `POST /menu`, `PUT /menu/{id}`, `PATCH /menu/{id}/availability`, `DELETE /menu/{id}`
* **Voucher:** `GET /vouchers`, `POST /vouchers/validate`, `POST /vouchers`
* **Shipping & Webhook:** `POST /shipping/quote`, `GET /webhooks/shipper`, `POST /webhooks/shipper`
* **Orders:** `POST /orders` *(kiểm tra trạng thái quán, ngày nghỉ lễ & khung giờ hoạt động)*, `GET /orders`, `GET /orders/{id}`, `PATCH /orders/{id}/status` *(tự reset hoàn tiền khi khôi phục đơn hủy)*, `POST /orders/{id}/cancel`, `POST /orders/{id}/confirm-refund`, `POST /orders/{id}/call-shipper`, `POST /orders/{id}/rating`, `GET /orders/{id}/reorder`

---

## 🛵 Cấu hình `.env`
File `.env` (đã được `.gitignore` bỏ qua, xem mẫu tại [.env.example](.env.example)):
* `SHIPPING_MODE=lalamove` *(hoặc `mock` nếu muốn giả lập hoàn toàn không gọi ra Lalamove)*
* `LALAMOVE_API_KEY` & `LALAMOVE_API_SECRET` *(lấy từ Lalamove Partner Portal Sandbox)*
* `STORE_ADDRESS`, `STORE_PHONE`, `STORE_LAT`, `STORE_LNG`
