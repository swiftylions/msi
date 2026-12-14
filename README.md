# MSI

پیش‌نیاز: JDK 25، Maven 3.9+، Node 22، Docker.

```bash
docker compose up -d
cd backend && mvn spring-boot:run
# ترمینال دوم
cd frontend && npm ci && npm run dev
```

سپس http://localhost:5173 را باز کن.

## مستندات
- [وضعیت فعلی](docs/STATUS.md) · [معماری و منطق](docs/ARCHITECTURE.md) · [برنامه](docs/PLAN.md) · [تصمیم‌ها](docs/DECISIONS.md) · [محصول](docs/PRODUCT.md)
- [ادامه‌ی کار با مدل‌های دیگر](docs/HANDOFF.md)
