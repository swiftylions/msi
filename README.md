# MSI

پیش‌نیاز: JDK 25، Maven 3.9+، Node 22، Docker.

```bash
docker compose up -d
# Without an sms.ir key, registration needs a fake sender and no code:
cd backend && MSI_SMS_PROVIDER=fake MSI_SMS_REQUIRED=false mvn spring-boot:run
# ترمینال دوم
cd frontend && npm ci && npm run dev
```

سپس http://localhost:5173 را باز کن.

## مستندات
- [وضعیت فعلی](docs/01-STATUS.md) · [معماری و منطق](docs/02-ARCHITECTURE.md) · [برنامه](docs/03-PLAN.md) · [تصمیم‌ها](docs/04-DECISIONS.md) · [محصول](docs/05-PRODUCT.md)
- [ادامه‌ی کار با مدل‌های دیگر](docs/00-HANDOFF.md)
- [راهنمای توسعه‌دهنده (دیتابیس، بک‌اند، فرانت‌اند، فلوها)](docs/developer-guide/README.md)
