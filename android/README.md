# 📱 Coffee Shop App — Frontend (Android)

Phần **Frontend (Mobile)** của đồ án **D2C F&B Platform**, xây dựng hoàn toàn bằng **Kotlin** & **Jetpack Compose** theo kiến trúc **MVVM** và đã kết nối **Retrofit** với Backend tại `../BE_demo`.

> [!IMPORTANT]
> Khi mở dự án bằng Android Studio, hãy chọn mở đúng thư mục **`android/`** (nơi chứa `settings.gradle.kts` và `build.gradle.kts`), **không** mở thư mục gốc bên ngoài.

---

## ✨ Tính năng đã hoàn thiện

### 🧑‍💻 1. Luồng Khách hàng (`USER`)
| Tính năng | Mô tả |
| :--- | :--- |
| **Đăng nhập & Đăng ký** | Xác thực qua JWT (`/auth/login`, `/auth/register`), hiển thị lỗi chi tiết khi nhập sai thông tin. |
| **Menu động & Yêu thích** | Phân loại danh mục (*Cà phê*, *Bánh ngọt*...), tìm kiếm món, lưu món yêu thích. |
| **Tùy biến món & Giỏ hàng** | Chọn Size (bắt buộc), nhiều Topping, ghi chú riêng; tự tách dòng giỏ hàng khi khác tùy chọn/ghi chú. |
| **Báo giá Ship & Thanh toán** | Tính phí ship qua API `/shipping/quote`, áp dụng Voucher (chỉ trừ tiền món), chọn **COD** hoặc **Chuyển khoản / Quét mã QR**; tự chặn đặt hàng khi quán *Bận / Đóng cửa*. |
| **Theo dõi đơn & Hủy đơn** | Polling cập nhật tiến độ (`Mới` → `Đang pha` → `Hoàn tất`), xem thông tin tài xế Lalamove, hủy đơn mới kèm trạng thái hoàn tiền QR (`Đang chờ hoàn tiền` / `Đã hoàn tiền`). |
| **Đánh giá & Reorder** | Đánh giá 1–5 sao khi giao thành công; đặt lại đơn cũ giữ nguyên Size, Topping, số lượng và ghi chú. |

### 👨‍🍳 2. Luồng Quầy Pha Chế (`BARISTA`)
| Tính năng | Mô tả |
| :--- | :--- |
| **Trạng thái & Lịch quán** | Chuyển đổi *Đang mở cửa*, *Quán bận 15p / 30p / 1h / 1 ngày*, *Đã đóng cửa*; cài đặt khung giờ mở/đóng cửa cố định và danh sách ngày nghỉ lễ. |
| **Quản lý Đơn & Hoàn tiền** | Tiếp nhận đơn (`Mới` → `Đang pha` → `Hoàn tất`), làm nổi bật ghi chú đặc biệt, từ chối đơn kèm lý do và xác nhận **Đã hoàn tiền** cho đơn QR. |
| **Gọi Shipper tự động** | Bấm **"Gọi Shipper Lalamove / AhaMove"** khi đơn hoàn tất để BE điều phối Lalamove và đồng bộ tên, SĐT, biển số tài xế. |
| **Quản lý Menu & Voucher** | Thêm món mới vào hệ thống, phát hành Voucher giảm giá mới. |

---

## 🛠️ Công nghệ & Cấu trúc thư mục

* **Ngôn ngữ:** Kotlin
* **UI:** Jetpack Compose (Material Design 3)
* **Kiến trúc:** MVVM (`Model` – `View` – `ViewModel`)
* **Mạng:** Retrofit + Gson + OkHttp (`AuthInterceptor` gắn JWT tự động)

```text
android/app/src/main/java/com/example/drinkapp/
├── model/          # Data classes (MenuModels, OrderModel, VoucherModel, CartModel)
├── network/        # ApiService.kt, ApiModels.kt, RetrofitClient.kt, AuthInterceptor.kt
├── ui/             # Các màn hình Compose (Login, Menu, DrinkDetail, Cart, Checkout, Barista, Profile...)
│   └── theme/      # Color, Typography, Theme (Material 3)
├── viewmodel/      # CoffeeViewModel.kt — Quản lý State, gọi API & Polling
└── MainActivity.kt
```

---

## 🔌 Cấu hình kết nối Backend (`../BE`)
* `BASE_URL` được cấu hình tại [RetrofitClient.kt](app/src/main/java/com/example/drinkapp/network/RetrofitClient.kt) (dòng `11`):
  * **Android Emulator (mặc định):** `"http://10.0.2.2:8000/"` *(ai pull code về cũng chạy được ngay không cần sửa)*.
  * **Điện thoại thật (cùng Wi-Fi):** Đổi `10.0.2.2` sang IPv4 LAN của máy chạy BE (`"http://<IP-LAN>:8000/"`).
* Tài khoản test mặc định: `khach` / `123456` (Khách hàng) và `barista` / `123456` (Barista).
