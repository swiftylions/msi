# وضعیت فعلی

آخرین به‌روزرسانی: ۲۰۲۶-۱۲-۱۲

## شاخه‌ها
**آخرین کد: `s6-wizard`.** `main` هنوز خالی است (مالک گفته فعلاً مرج نشود).
شاخه‌ها پشت سر هم‌اند و هر کدام همه‌ی قبلی‌ها را دارد:
`s0-skeleton` → `s1-auth` → `s2-profile` → `s3-courses` → `s4-catalog` → `s5-upload` → `s6-wizard`.
کار بعدی: شاخه‌ی `s7-...` از `s6-wizard`.

## ساخته‌شده
| قابلیت | کجا |
|---|---|
| ثبت‌نام و ورود با شماره و رمز، محدودیت تلاش ورود | `identity` ، `features/auth` |
| پروفایل و نام کاربری عمومی `/:username` | `identity` ، `features/profile` |
| ساخت دوره‌ی چندمرحله‌ای | `education` ، `features/courses/CourseEditor.tsx` |
| آپلود ویدیو (محلی، MP4)، تغییر ترتیب درس با کشیدن | `LessonService` ، `LessonManager.tsx` |
| دسته و زیردسته (حداکثر ۵ زیردسته) | `backend/src/main/resources/categories.txt` |
| بررسی ادمین: تأیید، برگشت، اصلاح با اعلام تغییرات | `marketplace` ، `features/review` |
| فهرست عمومی، جستجو، صفحه‌ی دوره | `CatalogController` ، `features/catalog` |
| **ماکت** قیمت (ذخیره نمی‌شود) | `features/pricing` ، `/admin/pricing-mock` |

مهاجرت‌ها: V1 تا V7. بعدی V8.

## تست
CI (GitHub Actions) روی هر push بک‌اند و فرانت را تست می‌کند.

## امتحان‌نشده
آپلود و پخش واقعی ویدیو در مرورگر با بک‌اند روشن.

## محدودیت‌های شناخته‌شده
- شماره تأیید نمی‌شود؛ بازیابی رمز و محدودیت ثبت‌نام نیست.
- نشست‌ها در حافظه‌اند (با ری‌استارت خارج می‌شوی).
- ویدیو فقط برای صاحب دوره و ادمین است؛ خرید هنوز نیست.

## ادمین کردن حساب خودت (محلی)
```bash
docker compose exec postgres psql -U msi -d msi -c "UPDATE identity.user_account SET staff_role='OWNER' WHERE phone='+989XXXXXXXXX';"
```
بعد خارج شو و دوباره وارد شو.
