from sqlalchemy.orm import Session

from app.models import FoodItem, FoodOption, StoreState, User, Voucher
from app.security import hash_password


def seed_database(db: Session) -> None:
    if db.query(User).count() == 0:
        db.add_all([
            User(
                username="barista",
                password_hash=hash_password("123456"),
                full_name="Barista Quán",
                phone="0900000001",
                address="Tại quán",
                role="BARISTA",
            ),
            User(
                username="khach",
                password_hash=hash_password("123456"),
                full_name="Khách Hàng",
                phone="0900000002",
                address="TP.HCM",
                role="USER",
            ),
        ])

    if db.query(StoreState).count() == 0:
        db.add(StoreState(id=1, status="OPEN", busy_until=None))

    if db.query(FoodItem).count() == 0:
        menu_seed = [
            {
                "id": "1",
                "category": "Cà phê",
                "name": "Cappuccino Nóng",
                "description": "Cà phê Espresso đậm vị pha cùng sữa tươi đánh bọt dày mịn.",
                "base_price": 45000,
                "sizes": [("s1", "Size S (Nhỏ)", 0), ("s2", "Size M (Vừa)", 6000), ("s3", "Size L (Lớn)", 12000)],
                "toppings": [("t1", "Thêm 1 Shot Espresso", 10000), ("t2", "Sốt Caramel", 8000), ("t3", "Kem sữa béo (Macchiato)", 10000)],
            },
            {
                "id": "2",
                "category": "Cà phê",
                "name": "Bạc Xỉu Đá",
                "description": "Cà phê phin nguyên chất pha với nhiều sữa tươi và sữa đặc béo ngọt.",
                "base_price": 35000,
                "sizes": [("s1", "Size M (Vừa)", 0), ("s2", "Size L (Lớn)", 6000)],
                "toppings": [("t1", "Thêm 1 Shot Espresso", 10000), ("t4", "Thạch cà phê", 7000)],
            },
            {
                "id": "3",
                "category": "Cà phê",
                "name": "Americano Lạnh",
                "description": "Cà phê Espresso pha loãng với nhiều nước, vị thanh nhẹ ít chua.",
                "base_price": 39000,
                "sizes": [("s1", "Size M (Vừa)", 0), ("s2", "Size L (Lớn)", 6000)],
                "toppings": [("t1", "Thêm 1 Shot Espresso", 10000)],
            },
            {
                "id": "4",
                "category": "Cà phê",
                "name": "Hot Latte",
                "description": "Cà phê pha với nhiều sữa tươi nóng, vị béo dịu và lớp bọt mỏng.",
                "base_price": 45000,
                "sizes": [("s1", "Size M (Vừa)", 0), ("s2", "Size L (Lớn)", 7000)],
                "toppings": [("t1", "Thêm 1 Shot Espresso", 10000), ("t2", "Sốt Caramel", 8000)],
            },
            {
                "id": "5",
                "category": "Cà phê",
                "name": "Cà Phê Đen Đá",
                "description": "Cà phê rang xay nguyên chất pha phin truyền thống, đậm đắng hậu ngọt.",
                "base_price": 29000,
                "sizes": [("s1", "Size M (Vừa)", 0), ("s2", "Size L (Lớn)", 5000)],
                "toppings": [("t4", "Thạch cà phê", 7000)],
            },
            {
                "id": "6",
                "category": "Bánh ngọt",
                "name": "Bánh Sừng Bò (Croissant)",
                "description": "Bánh ngàn lớp nướng giòn rụm thơm lừng hương bơ.",
                "base_price": 32000,
                "sizes": [("s1", "1 Bánh (Hâm nóng)", 0)],
                "toppings": [("t7", "Sốt sô-cô-la chấm kèm", 8000)],
            },
            {
                "id": "7",
                "category": "Bánh ngọt",
                "name": "Tiramisu Cà Phê",
                "description": "Bánh lạnh mềm mịn đậm vị cà phê Espresso và bột cacao.",
                "base_price": 42000,
                "sizes": [("s1", "1 Phần tiêu chuẩn", 0)],
                "toppings": [],
            },
        ]
        for item in menu_seed:
            food = FoodItem(
                id=item["id"],
                category=item["category"],
                name=item["name"],
                description=item["description"],
                base_price=item["base_price"],
                is_available=True,
                image_url=None,
            )
            for sid, sname, sprice in item["sizes"]:
                food.options.append(FoodOption(option_id=sid, option_type="SIZE", name=sname, extra_price=sprice))
            for tid, tname, tprice in item["toppings"]:
                food.options.append(FoodOption(option_id=tid, option_type="TOPPING", name=tname, extra_price=tprice))
            db.add(food)

    if db.query(Voucher).count() == 0:
        db.add_all([
            Voucher(
                code="COFFEE10",
                description="Giảm 10% tối đa 20.000đ tiền món cho đơn từ 80.000đ",
                discount_type="PERCENT",
                discount_value=10,
                min_sub_total=80000,
                max_discount=20000,
                remaining_usage=50,
                expiry_date="31/12/2026",
            ),
            Voucher(
                code="GIAM15K",
                description="Giảm 15.000đ tiền món cho đơn từ 100.000đ",
                discount_type="FIXED_AMOUNT",
                discount_value=15000,
                min_sub_total=100000,
                max_discount=0,
                remaining_usage=30,
                expiry_date="31/12/2026",
            ),
            Voucher(
                code="KHAO20K",
                description="Giảm 20.000đ tiền món cho đơn từ 120.000đ",
                discount_type="FIXED_AMOUNT",
                discount_value=20000,
                min_sub_total=120000,
                max_discount=0,
                remaining_usage=20,
                expiry_date="31/12/2026",
            ),
        ])

    db.commit()
