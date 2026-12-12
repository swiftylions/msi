# MSI

پیش‌نیاز: JDK 25، Maven 3.9+، Node 22، Docker.

```bash
docker compose up -d
cd backend && mvn spring-boot:run
# ترمینال دوم
cd frontend && npm ci && npm run dev
```

سپس http://localhost:5173 را باز کن.

وضعیت مرحله‌ی S0 (اسکلت): فرانت و migration تست شده‌اند؛ بک‌اند جاوا هنوز کامپایل و اجرا نشده است.
