# MSI — مشخصات ساخت MVP (نسخه ۱.۰ — ۱۱ دسامبر ۲۰۲۶)

**هدف:** این سند تنها مرجع ساخت MVP است. تحلیل تمام شده؛ این‌جا فقط «چه چیزی را، به چه ترتیب و با چه شرط پذیرشی» می‌سازیم.
**جایگاه:** برای محدودهٔ MVP بر Roadmap مورخ ۱۱ دسامبر و Domain Model/Event Catalog مقدم است. پرونده جامع انتقال (v7.1) فقط آرشیو مرجع است؛ برای ساخت دوباره خوانده نشود مگر برای یک جزئیات مشخص.
**برچسب‌ها:** `[قطعی]` تصمیم مالک/استاندارد مصوب · `[پیش‌فرض]` ساده‌ترین انتخاب برای ساخت؛ با یک دستور مالک قابل تغییر و باید در کد قابل‌تنظیم/قابل‌جایگزینی بماند · `[باز]` تصمیم نشده؛ فرض قطعی نکن.

---

## ۱. MVP چیست

محصول: بازارگاه آنلاین دوره‌های موسیقی و فناوری صدا. نه مدرسه، نه تولیدکنندهٔ مرکزی، نه استودیو. `[قطعی]`

حلقهٔ اصلی که باید سرتاسر کار کند:

> ثبت‌نام ← کاتالوگ ← صفحهٔ دوره ← خرید (درگاه سامان) ← verify سمت سرور ← سفارش PAID ← Entitlement ← پخش از Arvan VOD
> و در موازات: کاربر دوره آپلود می‌کند ← MSI بررسی می‌کند ← منتشر می‌شود ← فروش ← سهم فروشنده ← درخواست برداشت.

درآمد: فقط فروش یک‌باره دوره. دسترسی خریدار: مادام‌العمر `[پیش‌فرض]` (شرایط قراردادی `[باز]`).

---

## ۲. تصمیم‌های قطعی (نباید بازبحث شوند)

**حساب‌ها**
- `INDIVIDUAL`: هم خریدار، هم عرضه‌کننده؛ بدون فعال‌سازی نقش مدرس/فروشنده؛ عرضه از دکمهٔ «آپلود دوره آموزشی».
- `SCHOOL`: ثبت‌نام و پروفایل جدا؛ می‌تواند دوره عرضه کند؛ **نمی‌تواند بخرد یا Enrollment بگیرد** (کنترل در Backend).
- نقش‌های مدیریتی: Owner, Admin, Support, Accountant (Role/Permission، نه نوع حساب).
- پروفایل عمومی `/:username`؛ نام‌های رزروشده (`admin, account, courses, auth, playlists, api, …`) ثبت‌شدنی نیستند.

**دوره**
- چهار محور مستقل: Tier (Silver/Gold/Diamond؛ ویژگی دوره، نه مدرس)، Type (Short / Comprehensive / Professional)، Academic Level، Topic/Category. Tag با Category فرق دارد.
- هر دوره یک عرضه‌کننده (`provider`) دارد = یک ذی‌نفع مالی. مدرس/Contributor فقط metadata نمایشی است.
- فقط دورهٔ تأییدشده منتشر و قابل خرید می‌شود.

**فنی** (استاندارد مصوب)
- Modular Monolith · PostgreSQL · Spring Data JPA · Flyway · React · Tailwind CSS 4 + Design Tokens.
- Java/JVM محتمل است ولی **نسخه‌ها فقط از مخزن واقعی** خوانده شوند (نسخه‌های SLStore را به MSI نسبت نده).
- Clean Architecture، Controller نازک، منطق در Application/Domain، persistence پشت Repository، integration در Infrastructure.
- ماژول‌ها: Identity, Education, Marketplace, Commerce, Payment, Finance, Entitlement, Communication. هر ماژول مالک داده خود؛ بدون FK بین ماژولی؛ ارجاع فقط با id.
- Redis / Kubernetes / microservices / موتور اختصاصی ویدیو: ممنوع.
- ویدیو هرگز از Backend عبور نمی‌کند؛ Arvan VOD مستقیم، با مجوز/توکن از Backend.

**پول**
- ذخیره: `BIGINT` ریال، فیلد با پسوند `_rial`؛ تومان فقط در نمایش. درصد: basis points (۱۰۰۰۰ = ۱۰۰٪). FLOAT/DOUBLE ممنوع.
- هیچ قیمت/درصد/مهلت تجاری در کد hard-code نمی‌شود؛ همه از تنظیمات Owner/Admin.
- ledger فقط‌افزودنی؛ اصلاح با ثبت معکوس.
- هر سفارش snapshot تغییرناپذیر قیمت و نرخ سهم را نگه می‌دارد.

---

## ۳. محدودهٔ داخل MVP

### ۳.۱ هویت و پروفایل
*جزئیات کامل: بخش‌های ۱۳ و ۱۴.*

ثبت‌نام/ورود کاربر و آموزشگاه (فرم‌های جدا)، خروج، مدیریت نشست، بازیابی رمز، رمز hash‌شده، نشست قابل‌ابطال. پروفایل عمومی/خصوصی جدا از داده ورود، تصویر، username یکتا، نشان تأیید (فقط Owner/Admin، با Audit). تأیید آموزشگاه توسط ادمین.

### ۳.۲ عرضه دوره
*جزئیات کامل (جدول‌ها، وضعیت‌ها، بازبینی): بخش‌های ۱۵ و ۱۶.*

Draft ← ارسال برای بررسی ← تأیید/رد/نیازمند اصلاح. فیلدها: عنوان، slug، توضیح، کاور، Tier/Type/Level/Category، قیمت (ریال)، فصل‌ها و درس‌ها با ترتیب، `video_ref` آروان برای هر درس، پرچم `is_preview` برای درس‌های پیش‌نمایش رایگان، Tag از فهرست مدیریت‌شده `[پیش‌فرض]`.
وضعیت‌ها: `DRAFT, PENDING_REVIEW, NEEDS_CHANGES, PUBLISHED, REJECTED` (+`ARCHIVED` اختیاری).
ویرایش دورهٔ منتشرشده طبق ۱۵.۳ (بدون خارج‌کردن از فروش) `[پیش‌فرض]`.

### ۳.۳ کاتالوگ و صفحهٔ دوره
*جزئیات کامل (فیلترها، جست‌وجو، API): بخش‌های ۱۷ و ۱۸.*

`/` و `/courses` کاتالوگ؛ جست‌وجوی متنی ساده با PostgreSQL `[پیش‌فرض]`؛ فیلتر Category/Tier/Type/Level؛ `CourseCard` مشترک؛ صفحه دوره = محصول + Player؛ پروفایل عمومی؛ responsive.

### ۳.۴ پخش و پیشرفت
*جزئیات: بخش ۱۸.*

پخش کامل فقط با Entitlement فعال؛ پیش‌نمایش طبق `is_preview`. ذخیره پیشرفت درس و «ادامه مشاهده». **دانلود در MVP نیست** (محدودیت دانلود هم بنابراین خارج است).

### ۳.۵ خرید و مالی
بخش ۵ را ببین.

### ۳.۶ کتابخانه
*جزئیات: بخش ۱۹.*

`/account/courses/purchased` (دارای Entitlement) و `/account/courses/uploaded` (دوره‌های عرضه‌شده، با وضعیت) **دو لیست مستقل‌اند**. «بارگذاری‌شده» مجوز پخش نمی‌دهد.
پلی‌لیست: ساخت/ویرایش/حذف/ترتیب، Public/Private، `/playlists/:id` فقط اگر Public. قرار دادن در پلی‌لیست **هیچ Entitlement نمی‌سازد**. در پلی‌لیست فقط دورهٔ `PUBLISHED` یا دورهٔ خود کاربر مجاز است `[پیش‌فرض]`. علاقه‌مندی: `/account/favorites`.

### ۳.۷ مدیریت و ارتباطات
پنل ادمین (کاربران، آموزشگاه‌ها، صف بررسی دوره، دسته‌بندی/Tag، سفارش‌ها)، پنل مالی Owner، بنر و Placement پایه (CRUD ساده، بدون موتور کمپین)، Announcement Bar/Toast/Alert، اعلان درون‌برنامه‌ای پایه، فرم پشتیبانی ساده + فهرست در ادمین، Audit Log برای عملیات حساس.

---

## ۴. خارج از MVP (نساز، حتی «فقط جدولش را»)

اشتراک و استخر درآمد · SnappPay/اقساط · USDT/ارز دیجیتال · چند درگاه · کیف پول شارژی خریدار · کش‌بک/هدیه/اعتبار · چت و تیکت پولی مدرس · کامنت/لایک/امتیازدهی · دنبال‌کردن و فید · آزمون و گواهی · اپ Native/TV · چت‌بات و ابزارهای MIDI · بازپرداخت جزئی و dispute چندمرحله‌ای · چند ذی‌نفع/همکار با سهم · سبد خرید چندقلمی `[پیش‌فرض]` (خرید تک‌دوره‌ای) · کوپن/تخفیف `[پیش‌فرض]` · دوره رایگان `[پیش‌فرض]` · مالیات/VAT در محاسبات `[باز]` · صورت‌های مالی رسمی/ERP · تسویه خودکار بانکی · هر موتور کمپین تبلیغاتی.

> **قاعدهٔ قطعی:** برای هیچ‌یک از موارد این بخش نه جدول، نه migration، نه entity، نه endpoint، نه route، نه ستون یا enum «برای آینده» ساخته نشود. وقتی بعد از MVP وارد دامنه شدند، با migration جدید اضافه می‌شوند.
> شامل ساختارهای مالی پیشرفتهٔ Domain Model هم می‌شود: Journal/JournalLine/LedgerAccount، ReconciliationDifference، SettlementStatement، Payee چندگانه، ShareAgreement/ShareAgreementLine، RevenueShareRule، امضای HMAC روی FinancialQuote، و ماژول Ad Management.
> Data Dictionary v0.3 (۹۵ جدول) مرجع ایده است، نه DDL. فقط جدول‌های مورد نیاز هر برش ساخته شود.

---

## ۵. خرید، پرداخت، مالی — طرح ساده MVP

### ۵.۱ جریان خرید
1. کاربر (INDIVIDUAL) برای یک دورهٔ منتشرشده سفارش می‌سازد؛ قیمت و درصد کمیسیون **snapshot** می‌شود. School رد می‌شود.
2. `PaymentAttempt` ساخته و به درگاه سامان redirect می‌شود.
3. Callback فقط «نشانه» است؛ **Verify سمت سرور** مرجع است. تماس HTTP با درگاه **خارج از تراکنش DB** انجام می‌شود.
4. اگر verify موفق و مبلغ == مبلغ سفارش: در **یک تراکنش محلی** (از طریق interfaceهای ماژول‌ها، بدون دسترسی به جدول هم): Attempt ← `VERIFIED/APPLIED`، Order ← `PAID`، Entitlement `PURCHASE` صادر، ثبت‌های ledger.
   `[پیش‌فرض]` همگام در یک تراکنش، چون monolith است؛ Outbox فقط برای اثرهای جانبی قابل‌retry (اعلان، Enrollment/پیشرفت) استفاده شود.
5. مبلغ نامتطابق ⇒ هرگز PAID نشود؛ به صف رسیدگی دستی برود.
6. دومین پرداخت موفق برای همان سفارش ⇒ `DUPLICATE`، به صف بازپرداخت دستی.
7. Verify نامعلوم/timeout ⇒ `AWAITING_VERIFICATION` سپس `UNRESOLVED`؛ تنها شواهد درگاه نتیجه را قطعی می‌کند.
8. callback تکراری بی‌اثر است (شناسهٔ تراکنش درگاه یکتا).
9. پرداخت دیرهنگام (بعد از انقضای سفارش): `LATE_PAYMENT_REVIEW` و **تصمیم دستی** Owner/Admin `[پیش‌فرض]`.

وضعیت‌ها (حداقلی):
- Order: `PENDING_PAYMENT, PAID, EXPIRED, CANCELLED, LATE_PAYMENT_REVIEW, REFUNDED`
- PaymentAttempt: `state` (`INITIATED, REDIRECTED, AWAITING_VERIFICATION, VERIFIED, EXPIRED, INITIATION_FAILED, UNRESOLVED`) + `gateway_result` + `amount_check (NOT_CHECKED/MATCH/MISMATCH)` + `disposition (NONE/UNDECIDED/LATE_REVIEW/APPLIED/DUPLICATE/REJECTED)` — این چهار مفهوم را در یک فیلد ادغام نکن؛ حداکثر یک تلاش `APPLIED` برای هر Order.
- Entitlement: `ACTIVE, REVOKED`؛ منابع `PURCHASE` و `ADMIN_GRANT`؛ یکتا روی `(source_type, source_ref)`.

تفاوت‌های ممنوع‌به‌اشتباه: `PaymentSucceeded ≠ OrderPaid` · `Enrollment ≠ Entitlement` · `RefundApproved ≠ RefundCompleted`.

### ۵.۲ سهم و Ledger
- سهم MSI = قیمت × `commission_bps` (نرخ عمومی Owner؛ override اختیاری برای هر دوره). سهم فروشنده = باقی. `[پیش‌فرض: مدل درصدی تک‌فروشنده]` (تصمیم رسمی مالک `[باز]`؛ ساختار کد تغییر مدل را بپذیرد).
- کارمزد درگاه = هزینهٔ سمت MSI؛ **از سهم فروشنده کم نمی‌شود**.
- VAT/مالیات: در MVP محاسبه نمی‌شود؛ قیمت = مبلغ نهایی پرداختی. مدل داده برای افزودن بعدی بسته نباشد `[باز]`.
- ledger فقط‌افزودنی با ورودی‌های: `SALE_RECEIPT`, `PLATFORM_FEE`, `SELLER_OBLIGATION`, `REFUND_REVERSAL`, `PAYOUT`. کلید idempotency: `RECEIPT:{attempt_id}`، `REFUND:{refund_id}`، `PAYOUT:{withdrawal_id}`. سهم هر `order_item` فقط یک بار ثبت و هرگز بازمحاسبه نمی‌شود.
- از جمع‌زدن سود خالص/ترازنامه/P&L پرهیز؛ فقط گزارش‌های بخش ۵.۵.

### ۵.۳ نگهداری ۲۴ ساعته و برداشت
- سهم فروشنده از لحظهٔ **تأیید نهایی پرداخت** ۲۴ ساعت `HELD` است (مدت قابل‌تنظیم)، سپس `AVAILABLE`.
- فروشنده فقط از `AVAILABLE` درخواست برداشت می‌دهد؛ Min/Max قابل‌تنظیم Owner؛ درخواست > موجودی ممنوع؛ برداشت تکراری (idempotent) ممنوع.
- اطلاعات بانکی پیش از **اولین برداشت** گرفته می‌شود؛ رمزنگاری در سطح برنامه و دسترسی محدود `[پیش‌فرض]`، هرگز در API عمومی.
- وضعیت برداشت: `REQUESTED → PAID` یا `REJECTED`. تسویه بیرون از سامانه (Owner) و ثبت دستی شناسه/نتیجه.
- فروشندهٔ مسدودشده در دورهٔ HELD: آزادسازی متوقف می‌شود و پرونده برای **تصمیم دستی Owner** باز می‌ماند؛ بازپرداخت خودکار نیست `[پیش‌فرض]` (دامنهٔ refund `[باز]`).

### ۵.۴ بازپرداخت
- فقط **Full Refund یک Order**. درخواست/تأیید توسط Owner/Admin مجاز (`RefundCase`: `REQUESTED/APPROVED/REJECTED/CANCELLED`).
- هنگام تأیید: Entitlement همان OrderItem فوراً `REVOKED`. اجرای واقعی `GatewayRefund` دستی با ثبت مرجع `[پیش‌فرض]` (API درگاه `[باز]`)؛ پس از `COMPLETED` ثبت معکوس ledger.
- شکست refund دسترسی را برنمی‌گرداند؛ بازگرداندن فقط با Admin Grant همراه Audit.
- اگر سهم فروشنده قبلاً برداشت شده: ثبت معکوس و **مانده منفی/کسر از درآمد بعدی** `[پیش‌فرض]`.
- قواعد قدیمی («۳ دانلود»، «۲۴ ساعت» برای عدم واجد شرایطی) اعمال نمی‌شوند تا مالک سیاست جدید بدهد؛ MVP: تصمیم دستی Owner.

### ۵.۵ گزارش‌های مالی (فقط Owner، خروجی CSV)
تعداد/مبلغ سفارش PAID، فروش ناخالص، سهم MSI، تعهدات HELD، درآمد AVAILABLE فروشندگان، برداشت‌های pending/paid، بازپرداخت‌ها، ورودی درگاه، هزینه‌های ثبت‌دستی، AOV. تطبیق با گزارش سامان **دستی**.

---

## ۶. مسیرها (Routing)

**عمومی:** `/`, `/courses`, `/courses/:slug`, `/playlists/:id` (فقط Public), `/:username`
**Auth:** `/auth/register`, `/auth/register/user`, `/auth/register/school`, `/auth/login`, `/auth/forgot-password`, `/auth/reset-password`
**حساب:** `/account`, `/account/profile`, `/account/security`, `/account/courses/purchased`, `/account/courses/uploaded`, `/account/courses/new`, `/account/courses/:courseId/edit`, `/account/playlists`, `/account/playlists/new`, `/account/favorites`, `/account/history`, `/account/earnings` (درآمد فروشنده و برداشت)
**ادمین (مجوز صریح):** `/admin`, `/admin/users`, `/admin/schools`, `/admin/courses` (صف بررسی), `/admin/categories`, `/admin/orders`, `/admin/finance` (Owner), `/admin/banners`, `/admin/notifications`, `/admin/support`, `/admin/settings`
**سیستمی:** `/403`, `/404`, `/500`, `/maintenance`

قواعد: گروه‌بندی بر اساس فضا و Layout مشترک؛ route guard پیش‌فرض **fail-closed**؛ مسیر بازگشت پس از ورود اعتبارسنجی شود (بدون redirect بیرونی)؛ داده خصوصی ایندکس/افشا نشود؛ صفحات عمومی دوره/پروفایل قابل‌ایندکس باشند.

---

## ۷. مجوزها (همه در Backend، نه فقط UI)

- ورود به‌تنهایی مجوز نیست؛ نقش/مجوز **و** مالکیت منبع هر دو بررسی شوند (جلوگیری از IDOR: دوره/پلی‌لیست/سفارش/برداشت هر کاربر فقط برای خودش).
- School: ساخت Order و Enrollment → رد.
- فقط Owner: داشبورد مالی، تنظیم نرخ کمیسیون/مهلت HELD/Min-Max برداشت، اعطای نشان، تأیید refund (طبق v4؛ نقش Accountant طبق ماتریس نهایی).
- Admin: بررسی دوره، مدیریت کاربران/آموزشگاه/دسته‌ها/بنر — بدون دسترسی مالی.
- هر عملیات حساس مالی/ادمین → Audit (actor, reason, timestamp, reference).
- رازها (کلید درگاه و …) فقط در environment/Secret؛ هرگز در repo یا کلاینت.
- پاسخ API عمومی هرگز فیلد خصوصی (ایمیل، تلفن، بانک) ندارد.

---

## ۸. پارامترهای قابل‌تنظیم (جدول تنظیمات، نه ثابت در کد)

`commission_bps` (عمومی + override هر دوره) · `seller_hold_hours` (پیش‌فرض ۲۴) · `order_expiry_minutes` · `withdrawal_min_rial / withdrawal_max_rial` · `late_payment_policy` (دستی) · پارامترهای retry Outbox (سقف، backoff) · قیمت هر دوره.
هر تغییر نرخ/قیمت تاریخچه دارد؛ هر Order snapshot خودش را نگه می‌دارد.

---

## ۹. ترتیب ساخت — برش‌های عمودی (DB + API + UI + مجوز + تست)

هر برش تنها زمانی تمام است که: migration نسخه‌دار، API، UI واقعی، کنترل دسترسی Backend، تست مسیر اصلی و خطا، و به‌روزرسانی docs دارد.

| برش | محتوا | شرط پذیرش (خلاصه) |
|---|---|---|
| **S0** | audit مخزن، اسکلت Modular Monolith، env/config، ساختار API/validation/error، Layoutها، route guard، Toast/Alert | اپ بالا می‌آید؛ مسیر محافظت‌شده بدون ورود ۴۰۱/۴۰۳؛ migration اجرا می‌شود |
| **S1** | Auth کاربر/آموزشگاه، نقش/مجوز، تأیید آموزشگاه | School نمی‌تواند Order بسازد (تست Backend)؛ رمز hash؛ نشست قابل‌ابطال |
| **S2** | پروفایل، username یکتا/رزرو، نشان تأیید | داده خصوصی در API عمومی نیست |
| **S3** | آپلود/ویرایش دوره، فصل/درس، Arvan `video_ref`، بررسی/تأیید ادمین | فقط PUBLISHED عمومی است؛ کاربر دوره دیگری را ویرایش نمی‌کند |
| **S4** | کاتالوگ، جست‌وجو/فیلتر، صفحه دوره، Player، Entitlement (فعلاً `ADMIN_GRANT`)، پیشرفت | بدون Entitlement فقط preview؛ ویدیو از Backend عبور نمی‌کند |
| **S5** | **هستهٔ فروش:** Order، PaymentAttempt، سامان، verify، Entitlement `PURCHASE`، ledger، HELD | تست‌ها: callback تکراری، mismatch مبلغ، دو verify همزمان، پرداخت دیرهنگام، timeout verify، idempotency کلیدهای ledger |
| **S6** | کتابخانه purchased/uploaded، درآمد فروشنده، برداشت، Full Refund، گزارش CSV Owner | refund → Entitlement لغو + ledger معکوس؛ برداشت > موجودی رد |
| **S7** | پلی‌لیست و علاقه‌مندی | عضویت در پلی‌لیست دسترسی نمی‌دهد؛ Public/Private درست |
| **S8** | بنر/Announcement/اعلان، پشتیبانی، Audit، تست امنیت و دسترسی، Production deploy، backup/restore، راهنمای عملیات | چک‌لیست انتشار کامل |

تست‌ها اولویت‌دار: پرداخت/Entitlement/ledger/مجوز/مالکیت منبع. پوشش درصدی هدف نیست.
Definition of Done: لایه‌ها درست، بدون duplicate/abstraction اضافی، migration نسخه‌دار، authorization در Backend، error pathها بررسی، docs همگام، تست‌های اجراشده با نتیجهٔ معلوم.

---

## ۱۰. پیش‌نیازهای بیرونی (موازی با کد؛ طولانی‌ترین‌ها)

1. **درگاه سامان:** شروع پیگیری قرارداد/مجوز **اکنون**؛ وابسته به ثبت شرکت و مدارک. بدون آن S5 فقط روی sandbox/stub تست می‌شود.
2. **Arvan VOD spike** (ابتدای S3): آپلود، پردازش، توکن/پخش محافظت‌شده، قابلیت‌های پلن. نتیجه ممکن است S3/S4 را تغییر دهد.
3. ثبت شرکت و وضعیت مجوزها (ارشاد، TVTO/SATRA در صورت لزوم) `[باز]`.
4. نظر حسابدار برای P8/P9 و VAT: **مانع کد MVP نیست**؛ ولی پیش از انتشار عمومی لازم است.
5. شرایط قراردادی مدرس/عرضه‌کننده (مالکیت محتوا، مدت بهره‌برداری، حذف) و سیاست بازپرداخت متن نهایی `[باز]`.

---

## ۱۱. تصمیم‌های `[پیش‌فرض]` که مالک می‌تواند با یک جمله عوض کند

| # | پیش‌فرض این سند | جایگزین |
|---|---|---|
| ۱ | مدل درآمد = درصد کمیسیون Owner، تک‌فروشنده | X+Y یا چند ذی‌نفع |
| ۲ | فروشندهٔ مسدود در HELD → تصمیم دستی Owner | بازپرداخت کل Order / فقط سهم فروشنده |
| ۳ | پرداخت دیرهنگام → تصمیم دستی | پذیرش خودکار |
| ۴ | Refund اجرای دستی با ثبت مرجع | API درگاه |
| ۵ | تراکنش همگام برای Order/Entitlement/ledger | Outbox/Inbox کامل بین ماژول‌ها |
| ۶ | خرید تک‌دوره‌ای، بدون سبد/کوپن/دوره رایگان | سبد یا کوپن |
| ۷ | دسترسی مادام‌العمر | مدت‌دار |
| ۸ | ویرایش دورهٔ منتشرشده: متن/تگ/قیمت آزاد، عنوان/دسته/Tier/کاور و دروس جدید با بازبینی (۱۵.۳) | هر ویرایش ← بازبینی مجدد |
| ۱۱ | ایمیل + رمز، بدون SMS/OTP | ورود با شماره موبایل |
| ۱۲ | Tier را ادمین هنگام بررسی تثبیت می‌کند | عرضه‌کننده قطعی انتخاب کند |
| ۱۳ | حساب مشترک `accounts` + پروفایل جدا برای شخص/آموزشگاه | جدول کاملاً جدا برای آموزشگاه |
| ۱۴ | جست‌وجو با PostgreSQL FTS + نرمال‌سازی فارسی | موتور جست‌وجوی جدا |
| ۹ | بدون دانلود | دانلود محدود |
| ۱۰ | مانده منفی فروشنده پس از refund بعد از برداشت | روش دیگر recoup |

---

## ۱۲. پروتکل کار عامل هوش مصنوعی

1. نخستین کار: **audit مخزن واقعی** (build file، نسخه‌ها، migrationها، موجودیت‌ها/APIهای موجود) و گزارش کوتاه تفاوت با این سند. کد سالم موجود را بازنویسی نکن.
2. برش‌ها را به‌ترتیب و end-to-end بساز؛ چیزی خارج از بخش ۳ نساز.
3. چیزی را که کتابخانهٔ معتبر دارد از صفر ننویس؛ dependency زیرساختی جدید فقط با تأیید مالک.
4. هیچ عدد تجاری را خودت تعیین نکن؛ از بخش ۸ بخوان.
5. هر تعارض یا شکاف را ثبت کن، تصمیم ماهیتاً تجاری را به مالک بسپار؛ پرسش‌های پاسخ‌داده‌شده را تکرار نکن.
6. پایان هر برش گزارش بده: خلاصهٔ تست‌های اجراشده (و اجرانشده)، تغییرات کد، تغییرات DB، مرور امنیتی، محدودیت‌های شناخته‌شده، تصمیم‌های لازم، docs به‌روز.


---
---

# بخش‌های ۱۳ تا ۱۹ — مشخصات تفصیلی دامنه (برش‌های S1 تا S4 و S7)

این بخش‌ها همان عمقی را به هویت، پروفایل، دوره و جست‌وجو می‌دهند که بخش ۵ به مالی داده است. جدول‌ها از Data Dictionary v0.3 گرفته و برای MVP **ساده** شده‌اند؛ هر چیزی که حذف شده با دلیل مشخص است.
- نوع شناسه (`id`) را در S0 از مخزن واقعی تعیین کن و یکدست به‌کار ببر (Data Dictionary NanoID `VARCHAR(16)` پیشنهاد کرده بود؛ UUID هم ممکن است). در جدول‌ها فقط `id` می‌نویسم.
- زمان‌ها `TIMESTAMPTZ` و UTC؛ نمایش به‌وقت ایران و تقویم جلالی فقط در UI.
- هر جدول `created_at` و `updated_at` دارد (ذکر نمی‌شود مگر نکته‌ای باشد).
- هیچ حذف فیزیکی برای کاربر/دوره/درس در MVP نیست؛ وضعیت یا `deleted_at`.

---

## ۱۳. هویت و مدیریت کاربر (S1)

### ۱۳.۱ مدل حساب
یک جدول مشترک ورود/وضعیت برای هر دو نوع حساب، و پروفایل جدا برای هر نوع. `[پیش‌فرض]`
(Data Dictionary آموزشگاه را یک User می‌دانست؛ Domain Model می‌گفت «حساب مستقل با ثبت‌نام جدا». این ساختار هر دو را برآورده می‌کند: اعتبارنامه مشترک، داده و جریان ثبت‌نام جدا. اگر مالک خواست آموزشگاه جدول کاملاً جدا داشته باشد، تغییر محدود است.)

**`accounts`**

| ستون | نوع | قاعده |
|---|---|---|
| id | PK | |
| account_type | enum `INDIVIDUAL`/`SCHOOL` | تغییرناپذیر پس از ساخت |
| username | varchar(30) | یکتا (lower-case)، قواعد ۱۴.۲ |
| email | varchar(254) | یکتا (بدون حساسیت به حروف)، **الزامی** `[پیش‌فرض]` |
| phone_number | varchar(16), nullable | E.164، یکتا در صورت ثبت؛ **در MVP فقط ذخیره، بدون SMS/تأیید** `[پیش‌فرض]` |
| password_hash | varchar(255) | الگوریتم طبق Spring Security مخزن (Argon2id یا bcrypt)؛ هرگز لاگ یا بازگردانده نشود |
| status | enum | `PENDING_VERIFICATION`, `ACTIVE`, `SUSPENDED`, `DEACTIVATED`, `DELETION_PENDING` |
| email_verified_at | nullable | |
| is_verified / verified_at / verified_by | | نشان رسمی؛ فقط Owner |
| password_changed_at | | |
| failed_login_attempts, locked_until | | قفل موقت (۱۳.۴) |
| last_login_at | | |
| suspended_reason, suspended_at, suspended_by | nullable | |

- `BANNED` حذف شد: همان `SUSPENDED` با دلیل. `DELETION_PENDING` فقط ثبت درخواست است؛ **پاک‌سازی خودکار ۳۰ روزه ساخته نمی‌شود** (O-08 «حذف مالی بعد از ۳۰ روز» هنوز `[باز]` و Critical است؛ سوابق مالی هرگز حذف نمی‌شود).
- هیچ ستون نقش در `accounts` نیست؛ نقش‌ها جدا هستند.

**`roles`** (`id`, `name` یکتا: `OWNER, ADMIN, SUPPORT, ACCOUNTANT`)، **`permissions`** (`id`, `code` یکتا)، **`role_permissions`**، **`account_roles`** (`account_id`, `role_id`, `assigned_by`, `created_at`).
- کاربر عادی و آموزشگاه هیچ ردیف نقش ندارند؛ نبودن نقش = حساب مشتری.
- نقش مدیریتی را فقط Owner اعطا/لغو می‌کند (Audit). هیچ مسیر «خودتخصیص» وجود ندارد. Owner اول با seed/migration امن یا فرمان CLI ساخته می‌شود، نه ثبت‌نام عمومی.
- Role/Permission در DB قابل توسعه باشد، شرط ثابت در کد نباشد؛ اما seed اولیه با Flyway.

**مجوزها (seed MVP)**

| مجوز | Owner | Admin | Support | Accountant |
|---|:-:|:-:|:-:|:-:|
| `user.read` / `user.suspend` | ✓ | ✓ | read | — |
| `school.review` | ✓ | ✓ | — | — |
| `course.review` / `course.manage` | ✓ | ✓ | read | — |
| `taxonomy.manage` (دسته/تگ) | ✓ | ✓ | — | — |
| `order.read` | ✓ | ✓ | ✓ | ✓ |
| `finance.read` / `finance.manage` | ✓ | — | — | read `[باز: ماتریس نهایی]` |
| `refund.approve`, `payout.record`, `settings.manage`, `role.assign`, `badge.grant` | ✓ | — | — | — |
| `banner.manage`, `announcement.manage` | ✓ | ✓ | — | — |
| `support.handle` | ✓ | ✓ | ✓ | — |
| `audit.read` | ✓ | ✓ (فقط غیرمالی) | — | — |

### ۱۳.۲ ثبت‌نام
**کاربر عادی** `/auth/register/user`: `email`, `password`, `username`, `display_name`. نام قانونی در ثبت‌نام **لازم نیست**؛ فقط پیش از اولین برداشت فروشنده گرفته می‌شود. `[پیش‌فرض]`
**آموزشگاه** `/auth/register/school`: `email`, `password`, `username`, `school_name`, `legal_name`(اختیاری)، `registration_number`(اختیاری)، `contact_email`, `business_phone`, `website_url`(اختیاری) + توضیح کوتاه. ثبت‌نام یک `school_application` با وضعیت `PENDING` می‌سازد.
- پس از ثبت‌نام ایمیل تأیید (لینک یک‌بارمصرف، انقضا ۲۴ ساعت). تا تأیید: `PENDING_VERIFICATION` — فقط ورود و صفحهٔ «ایمیل را تأیید کنید».
- **تأیید ایمیل لازم است برای:** ارسال دوره برای بررسی، خرید، درخواست برداشت. مرور کاتالوگ و پروفایل بدون آن آزاد است.
- پاسخ ثبت‌نام و «فراموشی رمز» **نباید وجود یا نبود ایمیل را فاش کند** (پیام یکسان)؛ rate-limit روی IP و ایمیل.
- ثبت‌نام با نام‌کاربری رزروشده/نامعتبر یا ایمیل تکراری → خطای اعتبارسنجی استاندارد.

### ۱۳.۳ آموزشگاه: چرخهٔ تأیید
`school_applications`: `id`, `school_account_id`, `status` (`PENDING`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`), `submitted_at`, `reviewed_by`, `reviewed_at`, `rejection_reason`.
- آموزشگاه `PENDING/REJECTED`: ورود و ویرایش پروفایل بله؛ **ارسال دوره برای بررسی خیر**؛ پروفایل عمومی نمایش داده نمی‌شود (۴۰۴). `[پیش‌فرض]`
- رد با دلیل الزامی؛ امکان ویرایش و ارسال مجدد.
- آموزشگاه حتی `APPROVED` خرید/Enrollment ندارد (Backend، در `OrderService` و `Enrollment`)؛ منوی «دوره‌های خریداری‌شده» برایش نمایش داده نمی‌شود.
- چند نماینده برای یک آموزشگاه: **خارج از MVP** (O-10)؛ یک حساب = یک ورود.

### ۱۳.۴ ورود، نشست و امنیت
- ورود با email + رمز. توکن دسترسی کوتاه‌عمر + refresh token چرخشی (rotation)؛ فقط **هش** refresh token در DB. تنظیمات: عمر access، عمر refresh، حداکثر تلاش، مدت قفل → در تنظیمات، نه ثابت.
- `[پیش‌فرض]` ۵ تلاش ناموفق ← قفل ۱۵ دقیقه؛ پیام ورود ناموفق یکسان.
- **`auth_sessions`**: `id`, `account_id`, `refresh_token_hash` (یکتا), `device_label`, `ip_address`, `user_agent`, `created_at`, `last_used_at`, `expires_at`, `revoked_at`.
- تغییر رمز ← ابطال همهٔ نشست‌های دیگر. در `/account/security` کاربر فهرست نشست‌ها را می‌بیند و ابطال می‌کند. ادمین می‌تواند «خروج اجباری» بزند.
- استفادهٔ دوباره از refresh token ابطال‌شده ← ابطال کل زنجیرهٔ آن نشست.
- **بازیابی رمز**: توکن یک‌بارمصرف (فقط هش در DB)، انقضا ۳۰ دقیقه؛ لینک مصرف‌شده/منقضی خطای ثابت.
- تغییر ایمیل: تأیید مجدد ایمیل جدید؛ تا تأیید، ایمیل قبلی فعال می‌ماند.
- `SUSPENDED`: ورود ممنوع؛ دوره‌های او از کاتالوگ پنهان (`ARCHIVED` توسط سیستم با دلیل)؛ **خریداران قبلی دسترسی خود را حفظ می‌کنند** (Entitlement مستقل است) `[پیش‌فرض]`؛ سهم‌های HELD او طبق ۵.۳.
- `DEACTIVATED` (توسط کاربر): مثل SUSPENDED ولی قابل بازگشت با ورود مجدد.

### ۱۳.۵ مدیریت کاربران توسط ادمین (`/admin/users`, `/admin/schools`)
- فهرست و جست‌وجو: username/ایمیل/نام نمایشی، فیلتر `account_type`، `status`، `is_verified`، تاریخ ثبت‌نام؛ صفحه‌بندی.
- جزئیات: داده حساب (بدون هش)، پروفایل، دوره‌های عرضه‌شده، سفارش‌ها (با `order.read`)، نشست‌ها، تاریخچهٔ Audit.
- عملیات: تعلیق/فعال‌سازی (دلیل الزامی)، خروج اجباری، تأیید/رد آموزشگاه، اعطای نشان (Owner)، اعطای نقش (Owner).
- **ممنوع در MVP:** impersonation، حذف فیزیکی، ویرایش رمز کاربر، ویرایش ایمیل بدون تأیید.
- همهٔ عملیات بالا `Audit` می‌شوند: `audit_logs(id, actor_id, action, target_type, target_id, reason, metadata, created_at)`.

---

## ۱۴. پروفایل کاربر و آموزشگاه (S2)

### ۱۴.۱ جدول‌ها
**`person_profiles`** (حساب `INDIVIDUAL`، رابطهٔ یک‌به‌یک)

| ستون | قاعده |
|---|---|
| account_id | PK/FK |
| display_name | الزامی، ۲ تا ۶۰ نویسه؛ نام نمایشی/هنری |
| avatar_key / banner_key | کلید فایل در Object Storage؛ نه URL |
| bio | تا ۱۰۰۰ نویسه، متن ساده (بدون HTML) |
| profile_visibility | `PUBLIC` (پیش‌فرض) / `PRIVATE` |
| legal_first_name, legal_last_name | **خصوصی**؛ فقط پیش از برداشت لازم می‌شود |
| expertise_tags | **ساخته نمی‌شود** (خارج MVP) |

**`school_profiles`**: `account_id`, `school_name` (الزامی), `logo_key`, `banner_key`, `description`, `website_url`, `contact_email`, `business_phone`, `legal_name`, `registration_number`, `profile_visibility`.
- عمومی: `school_name`, `logo`, `banner`, `description`, `website_url`، نشان تأیید. **خصوصی:** `contact_email`, `business_phone`, `legal_name`, `registration_number` (فقط ادمین و خود آموزشگاه). `[پیش‌فرض]`

### ۱۴.۲ نام‌کاربری
- ۳ تا ۳۰ نویسه، فقط `a-z 0-9 _ . -`، با حرف شروع شود، با حرف/عدد تمام شود، بدون دو نویسهٔ خاص پشت‌سرهم، ذخیره lower-case.
- فهرست رزرو (در تنظیمات/seed): `admin, administrator, account, auth, courses, course, playlists, api, assets, static, login, register, support, help, about, contact, terms, privacy, msi, owner, root, system, search, categories, favorites, settings, 403, 404, 500, maintenance` و هر مسیر سطح‌اول روتر. هر مسیر جدید در روتر باید به این فهرست اضافه شود (تست خودکار این هم‌خوانی).
- تغییر نام‌کاربری: حداکثر یک بار در ۳۰ روز؛ نام قدیمی آزاد می‌شود و redirect ندارد. `[پیش‌فرض]`

### ۱۴.۳ صفحهٔ عمومی `/:username`
- محتوا: نام نمایشی/نام آموزشگاه، آواتار، بنر، bio، نشان تأیید، **دوره‌های `PUBLISHED` همین عرضه‌کننده**، پلی‌لیست‌های `PUBLIC`.
- `PRIVATE`، `SUSPENDED`، یا آموزشگاه تأییدنشده ← پاسخ **۴۰۴** (نه ۴۰۳). دورهٔ او در کاتالوگ اگر منتشر است باقی می‌ماند و نام نمایشی بدون لینک نشان داده می‌شود. `[پیش‌فرض]`
- پاسخ API عمومی هرگز: ایمیل، تلفن، نام قانونی، شمارهٔ ثبت، وضعیت داخلی، اطلاعات بانکی.
- SEO: عنوان، توضیح متا، Open Graph؛ فقط پروفایل عمومی ایندکس شود.

### ۱۴.۴ تصویر
- فرمت `jpg/png/webp`، آواتار ≤ ۲MB (برش مربعی)، بنر ≤ ۳MB؛ تأیید نوع واقعی فایل (نه فقط پسوند)، حذف metadata، تغییر نام به کلید تصادفی. آپلود به Object Storage (Arvan) با URL امضاشده؛ فایل از Backend رد نمی‌شود مگر اعتبارسنجی لازم باشد. `[پیش‌فرض]`

### ۱۴.۵ فضای کاربری
- `/account`: خلاصه — ادامهٔ مشاهده، آخرین دوره‌های خریداری‌شده، وضعیت دوره‌های بارگذاری‌شده، (برای فروشنده) موجودی درآمد.
- `/account/profile`: ویرایش پروفایل، visibility.
- `/account/security`: تغییر رمز، تغییر ایمیل، نشست‌ها، غیرفعال‌سازی/درخواست حذف.
- `/account/history`: فهرست دروس مشاهده‌شده (از `lesson_progress`) به ترتیب آخرین مشاهده.

---

## ۱۵. مدل داده و چرخهٔ دوره (S3)

### ۱۵.۱ جدول‌ها

**`courses`**

| ستون | نوع | قاعده |
|---|---|---|
| id | PK | |
| slug | varchar(180) | یکتا؛ از عنوان ساخته می‌شود (حروف فارسی مجاز)، در تکرار پسوند `-2`؛ **پس از اولین انتشار تغییرناپذیر** |
| provider_account_id | FK منطقی (فقط id) | عرضه‌کنندهٔ مالی = ذی‌نفع. غیرقابل‌تغییر پس از انتشار. `[همان مفهوم provider_id در Domain Model]` |
| title | varchar(120) | ۵ تا ۱۲۰ |
| subtitle | varchar(200), nullable | |
| description | text | ≥ ۱۰۰ نویسه، متن ساده/Markdown محدود (بدون HTML خام) |
| requirements | text, nullable | نیازهای آموزشی/تجهیزات، نه «پیش‌نیاز اشتراک» |
| learning_outcomes | text, nullable | هر خط یک مورد |
| tier | enum `SILVER/GOLD/DIAMOND` | `[پیش‌فرض]` عرضه‌کننده پیشنهاد می‌دهد، ادمین هنگام بررسی تثبیت/تغییر می‌دهد؛ معنی دقیق Tier هنوز `[باز]` است و هیچ قیمت/دسترسی از روی آن محاسبه نمی‌شود |
| course_type | enum `SHORT/COMPREHENSIVE/PROFESSIONAL` | |
| academic_level | enum `BEGINNER/INTERMEDIATE/ADVANCED` | |
| language_code | varchar(10) | پیش‌فرض `fa`؛ مدل چندزبانه `[باز]` و ساخته نمی‌شود |
| price_rial | BIGINT | > 0 و ≥ `course_min_price_rial` (تنظیمات). دورهٔ رایگان خارج MVP |
| cover_key | varchar(255) | الزامی برای ارسال؛ jpg/png/webp، ≥ ۱۲۸۰×۷۲۰، نسبت ۱۶:۹، ≤ ۳MB |
| status | enum | `DRAFT, PENDING_REVIEW, NEEDS_CHANGES, PUBLISHED, REJECTED, ARCHIVED` |
| archived_reason | enum nullable | `BY_PROVIDER, BY_ADMIN, PROVIDER_SUSPENDED` |
| rights_declared_at | timestamptz | زمان اعلام «حق بهره‌برداری از محتوا را دارم»؛ برای ارسال الزامی |
| submitted_at, published_at | nullable | |
| total_duration_seconds, lessons_count | int | **توسط سرور** از دروس محاسبه می‌شود؛ هرگز از کلاینت پذیرفته نمی‌شود |
| sales_count | int | شمارندهٔ فروش `PAID` (برای مرتب‌سازی)؛ مشتق، توسط رویداد/سرویس به‌روز می‌شود |

- **حذف شد:** `total_size_gb`, `release_at` (انتشار زمان‌بندی‌شده)، `visibility` (UNLISTED/PRIVATE: انتشار یا نه، وضعیت کافی است)، `created_by` جدا از provider (در MVP سازنده = عرضه‌کننده).
- «مدرس/Contributor» **فقط نمایشی**: `instructor_display_name varchar(100)` (پیش‌فرض نام نمایشی عرضه‌کننده) و `instructor_bio` اختیاری؛ جدول `course_instructors` و سهم‌دهی ساخته نمی‌شود.

**`course_chapters`**: `id`, `course_id`, `title` (≤ ۱۵۰), `position` — **یک سطح** (بدون فصل تو‌در‌تو؛ Data Dictionary دو سطح می‌خواست، در MVP لازم نیست).

**`lessons`**

| ستون | قاعده |
|---|---|
| id, course_id, chapter_id | chapter باید متعلق به همان course باشد (محدودیت در سرویس + تست) |
| title | ≤ ۱۵۰ |
| position | ترتیب سراسری در دوره، بدون تکرار (unique `(course_id, position)`) |
| description | اختیاری |
| is_preview | پیش‌نمایش رایگان (نمایش در صفحهٔ عمومی) |
| video_ref | شناسهٔ ویدیو در Arvan VOD؛ **هرگز URL مستقیم یا کلید دائمی عمومی** |
| video_status | `UPLOADING, PROCESSING, READY, FAILED` |
| video_error | پیام خطا برای نمایش به عرضه‌کننده |
| duration_seconds | از Arvan پس از `READY` |
| review_status | `APPROVED, PENDING_REVIEW` (۱۵.۳) |
| attachment_key, attachment_name | یک فایل ضمیمه (PDF/zip) اختیاری — فقط با Entitlement قابل دریافت؛ حداکثر حجم در تنظیمات |
| deleted_at | حذف نرم؛ دروسی که کاربری پیشرفت دارد هرگز حذف فیزیکی نمی‌شوند |

**`course_categories`** (`course_id`, `category_id`, `is_primary`) و **`course_tags`** (`course_id`, `tag_id`) — ۱۶.

**`course_price_changes`** (append-only): `id`, `course_id`, `old_price_rial`, `new_price_rial`, `changed_by`, `created_at`. تغییر قیمت فقط روی سفارش‌های **جدید** اثر دارد (Order snapshot دارد).

**`course_review_events`** (append-only): `id`, `course_id`, `actor_id`, `action` (`SUBMITTED, APPROVED, CHANGES_REQUESTED, REJECTED, ARCHIVED, RESTORED`), `reason`, `created_at`.

### ۱۵.۲ چرخهٔ وضعیت
```
DRAFT ──submit──▶ PENDING_REVIEW ──approve──▶ PUBLISHED ──archive──▶ ARCHIVED
  ▲                    │   │                                    ▲        │
  │                    │   └─request changes─▶ NEEDS_CHANGES    │     restore (ادمین)
  └──────edit/resubmit─┘                          │             │
                       └──reject──▶ REJECTED      └─edit/resubmit──▶ PENDING_REVIEW
```
- فقط `PUBLISHED` در کاتالوگ/جست‌وجو و صفحهٔ عمومی دیده و خرید می‌شود.
- `REJECTED` پایانی است؛ عرضه‌کننده با یک دورهٔ جدید (قابل کپی از قبلی) ادامه می‌دهد `[پیش‌فرض]`.
- `ARCHIVED`: خرید جدید ممنوع، خریداران قبلی **دسترسی دارند** (Entitlement مستقل).
- ویرایش در `DRAFT` و `NEEDS_CHANGES` آزاد؛ در `PENDING_REVIEW` قفل (عرضه‌کننده می‌تواند «پس‌گرفتن» بزند ← `DRAFT`).

### ۱۵.۳ ویرایش دورهٔ منتشرشده (بدون خارج‌کردن از فروش) `[پیش‌فرض]`
- **آزاد و فوری (با Audit):** `description, requirements, learning_outcomes, subtitle`، افزودن/حذف تگ، `price_rial` (ثبت در `course_price_changes`).
- **نیازمند بازبینی:** عنوان، دسته‌ها، Tier/Type/Level، کاور ← به‌صورت `course_change_requests(id, course_id, payload jsonb, status, reviewed_by, …)` ثبت می‌شود و پس از تأیید ادمین اعمال می‌شود؛ نسخهٔ زنده تا آن‌وقت دست‌نخورده است.
- **دروس:** درس جدید/جایگزین با `review_status = PENDING_REVIEW` ساخته می‌شود و **تا تأیید ادمین به هیچ‌کس سرو نمی‌شود**؛ دروس تأییدشدهٔ قبلی در دسترس می‌مانند. حذف درس = حذف نرم و فقط اگر هیچ پیشرفتی ندارد یا با تأیید ادمین.
- در `PENDING_REVIEW`/`PUBLISHED` هر تغییر ساختاری که این قاعده را نقض کند در Backend رد شود.

### ۱۵.۴ شرط ارسال برای بررسی (Backend اعتبارسنجی کند)
عنوان/توضیح معتبر · کاور معتبر · حداقل یک دسته (دقیقاً یک `primary`، حداکثر ۳ دسته) · Tier/Type/Level · قیمت معتبر · حداقل یک فصل با حداقل یک درس · **همهٔ دروس `video_status = READY`** · اعلام حق بهره‌برداری (`rights_declared_at`) · ایمیل تأییدشده · آموزشگاه `APPROVED` · حداکثر تعداد تگ ۱۰.
خطاهای هر شرط باید فهرست‌وار و قابل‌نمایش برگردانده شوند (نه فقط «نامعتبر»).

### ۱۵.۵ آپلود ویدیو (Arvan VOD)
- Backend **URL آپلود/توکن موقت** از Arvan می‌گیرد و به کلاینت می‌دهد (یا tus/چندبخشی طبق قابلیت پلن؛ نتیجهٔ spike ابتدای S3). فایل ویدیو از Backend رد نمی‌شود.
- پس از آپلود، `video_status` با callback/poll از Arvan به‌روز می‌شود؛ `FAILED` همراه پیام خطا به عرضه‌کننده نمایش و امکان آپلود مجدد.
- قواعد مجاز بودن فرمت/حجم/مدت بر اساس نتیجهٔ spike ثبت شود و در تنظیمات باشد.
- پخش: Backend پس از بررسی Entitlement/preview یک **توکن/لینک پخش کوتاه‌عمر** می‌دهد؛ لینک دائمی عمومی ساخته نشود.

### ۱۵.۶ بررسی توسط ادمین (`/admin/courses`)
- صف: فیلتر وضعیت، قدیمی‌ترین اول، جست‌وجو.
- صفحهٔ بررسی: همهٔ متادیتا، پخش همهٔ دروس، ضمیمه‌ها، اعلام حقوق، تاریخچهٔ `course_review_events`.
- تصمیم: **تأیید** / **درخواست اصلاح** (دلیل الزامی و قابل‌نمایش به عرضه‌کننده) / **رد** (دلیل الزامی). در تأیید ادمین می‌تواند Tier را تثبیت کند.
- چک‌لیست بازبین (نمایش در UI، ذخیرهٔ نتیجه اختیاری): مطابقت محتوا با عنوان/توضیح، کیفیت قابل‌قبول تصویر و صدا، عدم محتوای ممنوع/نقض آشکار حق نشر، دسته‌بندی درست.
- بازبین نمی‌تواند دورهٔ خودش را تأیید کند (جداسازی: `actor_id ≠ provider_account_id`).
- مهلت پاسخ‌دهی (SLA) `[باز]`؛ در MVP فقط شمارندهٔ «مدت انتظار» در صف.

### ۱۵.۷ پنل عرضه‌کننده (`/account/courses/uploaded`, `/new`, `/:id/edit`)
- فهرست دوره‌های خود با وضعیت، تاریخ، دلیل آخرین «اصلاح/رد»، تعداد فروش (فقط خود عرضه‌کننده).
- ویرایشگر: مراحل (اطلاعات پایه ← ساختار/دروس و آپلود ← قیمت و دسته‌بندی ← مرور و ارسال)؛ ذخیرهٔ خودکار پیش‌نویس.
- مرتب‌سازی فصل/درس با drag-and-drop یا دکمه (ذخیرهٔ `position` در یک تراکنش).
- فقط مالک دوره (یا ادمین) می‌تواند ببیند/ویرایش کند (بررسی مالکیت منبع در Backend؛ IDOR).

---

## ۱۶. طبقه‌بندی: دسته‌ها و تگ‌ها (S3)

### ۱۶.۱ ساختار
- **`categories`**: `id`, `parent_id`, `name`, `slug` (یکتا در والد، یکتا سراسری ساده‌تر `[پیش‌فرض]`), `description`, `sort_order`, `is_active`. **حداکثر دو سطح** (ریشه ← زیردسته).
- **`tags`**: `id`, `name`, `slug`, `tag_group` (`INSTRUMENT`, `STYLE`, `SOFTWARE`, `GENERAL`), `is_active`. گروه تگ همان «Facet»های ساز/سبک/نرم‌افزار را بدون جدول اضافه می‌دهد.
- عرضه‌کننده فقط از فهرست مدیریت‌شده انتخاب می‌کند؛ تگ آزاد خارج MVP؛ «درخواست تگ جدید» از فرم پشتیبانی.
- دستهٔ غیرفعال برای دورهٔ جدید انتخاب‌شدنی نیست ولی دوره‌های قبلی را نمی‌شکند. حذف دسته‌ای که دوره دارد ممنوع (فقط غیرفعال‌سازی).
- `is_primary`: هر دوره دقیقاً یک دستهٔ اصلی برای Breadcrumb `[پیش‌فرض: همان قاعدهٔ Data Dictionary؛ تأیید نهایی مالک `[باز]`]`.

### ۱۶.۲ دستهٔ ریشهٔ اولیه (seed با Flyway؛ قابل‌ویرایش در `/admin/categories`)
۱. موسیقی و مبانی نظری (تئوری، سلفژ و نت‌خوانی، هارمونی، کنترپوان، فرم‌شناسی، تاریخ موسیقی، موسیقی ایرانی)
۲. نوازندگی و سازها (سازهای ایرانی، کلاسیک/آکوستیک، الکتریک، پرکاشن و کوبه‌ای، بادی، کیبورد)
۳. وکال و آواز (تکنیک و تنفس، آواز ایرانی، پاپ/راک/متال، کلاسیک و جز)
۴. آهنگسازی و تنظیم (ملودی/آکورد، تنظیم، ارکستراسیون، موسیقی فیلم و بازی)
۵. موزیک پرداکشن (تولید الکترونیک، بیت‌سازی، ژانرها)
۶. نرم‌افزارها و ابزارها (DAW، پلاگین، نت‌نویسی، MIDI)
۷. طراحی صدا و سنتز
۸. مهندسی و فناوری صدا (آکوستیک، تجهیزات، سیستم‌های صوتی، استودیو)
۹. صدابرداری و ضبط
۱۰. میکس و مسترینگ
۱۱. تدوین و ترمیم صوت
۱۲. صدا در رسانه و اجرای زنده (سینما/تلویزیون/بازی، Live Sound)
۱۳. شعر و ترانه‌نویسی

> این‌ها فهرست اولیهٔ **seed** برای شروع‌اند، نه taxonomy نهایی؛ طبقه‌بندی مرز بستهٔ موضوعی نیست و ادمین می‌تواند اضافه/غیرفعال کند. زیردسته‌ها به همین شکل seed شوند و نام/slug نهایی را مالک در `/admin/categories` ویرایش کند.
> سازهای خاص (پیانو، تار، سنتور، دف، تمبک…) به‌صورت **تگ `INSTRUMENT`** نگهداری شوند تا هر ساز دسته نشود؛ ردیف‌های ساز کوبه‌ای فنی‌وحرفه‌ای (دف، تمبک، کاخن، جیمبی…) در همین گروه.

---

## ۱۷. جست‌وجو و فیلتر (S4)

### ۱۷.۱ read model
Marketplace مالک جست‌وجوست و از جدول‌های Education نمی‌خواند. **`course_listing`** (denormalized) هنگام انتشار/ویرایش/تغییر قیمت/تغییر نام عرضه‌کننده/آرشیو/تعلیق، توسط یک رویداد داخل‌فرایندی و در همان تراکنش به‌روز می‌شود:

`course_id, slug, title, subtitle, cover_key, provider_account_id, provider_display_name, provider_slug(username), provider_avatar_key, provider_is_verified, tier, course_type, academic_level, language_code, price_rial, total_duration_seconds, lessons_count, sales_count, primary_category_id, category_ids[], tag_ids[], published_at, search_document (tsvector), status`

- فقط ردیف‌های `PUBLISHED` وجود دارند (آرشیو/تعلیق ← حذف از listing).
- ساخت مجدد کامل listing از Education یک عملیات ادمین/CLI است (برای رفع ناهمگونی).

### ۱۷.۲ جست‌وجوی متنی `[پیش‌فرض]`
- PostgreSQL Full-Text با پیکربندی `simple` + **نرمال‌سازی فارسی** در زمان ایندکس و کوئری: `ي→ی`, `ك→ک`, حذف اعراب/کشیده، یکسان‌سازی نیم‌فاصله/فاصله، ارقام عربی/فارسی ← لاتین، lower-case برای لاتین.
- وزن‌دهی: عنوان (A)، نام دسته‌ها و تگ‌ها (B)، نام عرضه‌کننده و مدرس (B)، زیرعنوان (C)، توضیح (D).
- `pg_trgm` روی `title` برای تحمل غلط املایی و پیشوند کوتاه.
- بدون Elasticsearch/Redis. اگر داده/بار نشان داد کافی نیست، بعد از MVP.
- فاصله/حروف‌ربط پرتکرار فارسی به‌عنوان stop-word ساده نادیده گرفته شود (فهرست کوچک در seed).
- قابلیت‌های خارج MVP: autocomplete، «شاید منظور شما…»، توصیه‌گر، جست‌وجو درون دروس.

### ۱۷.۳ فیلترها (همه از `course_listing`)
| فیلتر | پارامتر | رفتار |
|---|---|---|
| دسته | `category=slug` (چندتایی) | شامل زیردسته‌ها؛ OR داخل فیلتر |
| تگ (ساز/سبک/نرم‌افزار/عمومی) | `tag=slug` (چندتایی) | با گروه جداگانه نمایش؛ OR داخل هر گروه |
| Tier | `tier=GOLD` (چندتایی) | |
| نوع دوره | `type=` | |
| سطح | `level=` | |
| قیمت | `priceMin`, `priceMax` (ریال در API؛ تومان در UI) | بازه |
| مدت | `duration=` از سطل‌های: `<1h`, `1-3h`, `3-10h`, `>10h` | |
| عرضه‌کننده | `provider=username` | همین پروفایل را نیز تغذیه می‌کند |
| زبان | `lang=` | **فعلاً مخفی** تا زبان دوم وجود داشته باشد |
- ترکیب: داخل یک فیلتر OR، بین فیلترها AND.
- **پاسخ شامل تعداد (facet count)** برای هر مقدار با در نظر گرفتن فیلترهای دیگر. فیلتری که تعداد صفر دارد غیرفعال/مخفی شود.
- مرتب‌سازی: `relevance` (فقط وقتی `q` هست و پیش‌فرض آن‌جاست)، `newest` (پیش‌فرض بدون `q`)، `price_asc`, `price_desc`, `bestselling` (`sales_count`)، `duration_desc`. همیشه tie-break با `id` برای ترتیب پایدار.
- ترتیب پیش‌فرض صفحهٔ اصلی بی‌طرف و بدون جایگاه پولی (`newest` یا `bestselling` طبق تصمیم مالک؛ پیش‌فرض `newest`). امتیاز/رتبه‌بندی محبوبیت خارج MVP (O-01).
- صفحه‌بندی: `page`, `size` (پیش‌فرض ۱۲، حداکثر ۴۸). پاسخ: `items`, `total`, `page`, `size`, `facets`.

### ۱۷.۴ قرارداد API
```
GET /api/courses?q=&category=&tag=&tier=&type=&level=&priceMin=&priceMax=&duration=&provider=&sort=&page=&size=
GET /api/courses/{slug}          # صفحهٔ دوره (عمومی؛ بدون video_ref)
GET /api/categories              # درخت فعال + تعداد دورهٔ منتشرشده
GET /api/tags?group=             # تگ‌های فعال برای فیلتر و برای ویرایشگر
GET /api/providers/{username}/courses
```
- پارامتر نامعتبر ← ۴۰۰ با فهرست خطا؛ مقدار ناشناخته در enum رد می‌شود نه نادیده.
- کوئری‌ها با پارامتر (parameterized)، بدون ساخت SQL از رشتهٔ ورودی؛ سقف طول `q` (۱۰۰ نویسه).

### ۱۷.۵ UI و SEO
- وضعیت فیلتر کامل در **URL** (قابل‌اشتراک/برگشت مرورگر)؛ تغییر فیلتر صفحه را به ۱ برمی‌گرداند.
- دسکتاپ: ستون فیلتر کنار نتایج؛ موبایل: drawer فیلتر با دکمهٔ «اعمال» و شمارندهٔ فیلتر فعال؛ «پاک‌کردن همه»؛ chipهای فیلتر فعال.
- وضعیت‌ها: loading (skeleton)، خالی («نتیجه‌ای نیست» + پیشنهاد پاک‌کردن فیلتر)، خطا (تلاش دوباره).
- `/courses?category=x` (یک فیلتر دسته) قابل‌ایندکس با عنوان/توضیح متا و canonical؛ ترکیب چندفیلتری و `q` → `noindex`.
- شاخص‌های پایگاه داده: GIN روی `search_document`، GIN trgm روی `title`، btree روی `(published_at desc, id)`، `(price_rial, id)`، `(sales_count desc, id)`، شاخص‌های آرایه/جداول واسط دسته و تگ.

---

## ۱۸. صفحهٔ دوره و تجربهٔ خریدار (S4)

### ۱۸.۱ `/courses/:slug`
- بالای صفحه: عنوان، زیرعنوان، کاور، عرضه‌کننده (لینک به پروفایل در صورت عمومی بودن)، Tier/Type/Level به‌صورت badgeهای مجزا، مدت کل، تعداد دروس، قیمت (تومان)، CTA «خرید».
- بدنه: توضیح، اهداف یادگیری، نیازمندی‌ها، سرفصل (فصل ← دروس با مدت و علامت «پیش‌نمایش»)، مدرس، دسته‌ها و تگ‌ها (لینک به فیلتر).
- **Player**: برای دارندهٔ Entitlement تمام دروس؛ برای بقیه فقط دروس `is_preview` (و بقیه با قفل). پخش‌کنندهٔ Arvan با توکن کوتاه؛ ذخیرهٔ موقعیت هر ۱۵ ثانیه و هنگام pause/پایان؛ ادامه از آخرین موقعیت.
- وضعیت دکمه: ورودنکرده ← «برای خرید وارد شوید»؛ School ← پیام «حساب آموزشگاه امکان خرید ندارد» (بدون دکمهٔ خرید)؛ دارندهٔ دسترسی ← «ادامهٔ یادگیری»؛ عرضه‌کنندهٔ همین دوره ← «ویرایش».
- صفحهٔ دورهٔ غیر `PUBLISHED`: برای عموم ۴۰۴؛ برای عرضه‌کننده/ادمین پیش‌نمایش با برچسب وضعیت.
- متا SEO و `schema.org/Course` (نام، توضیح، provider)؛ بدون ratings.

### ۱۸.۲ پیشرفت
**`lesson_progress`**: `id`, `account_id`, `course_id`, `lesson_id`, `last_position_seconds`, `watched_seconds`, `is_completed`, `first_started_at`, `last_watched_at`, `completed_at`، یکتا `(account_id, lesson_id)`، upsert.
- درس «تکمیل‌شده» وقتی ≥ ۹۰٪ از مدت دیده شده یا به انتها رسیده `[پیش‌فرض]`؛ آستانه در تنظیمات.
- «ادامهٔ مشاهده» = آخرین `lesson_progress` هر دوره؛ درصد پیشرفت دوره = تکمیل‌شده‌ها ÷ دروس **تأییدشدهٔ** فعلی (محاسبه در سرویس).
- **`course_progress` ساخته نمی‌شود** (مشتق است؛ کاهش تکرار). `watched_seconds` فقط آماری است و هیچ منطق مالی به آن وابسته نیست (استخر اشتراک خارج MVP).
- فقط دارندهٔ Entitlement (یا عرضه‌کننده/ادمین در پیش‌نمایش) می‌تواند پیشرفت ثبت کند؛ ورودی موقعیت اعتبارسنجی شود (۰ ≤ موقعیت ≤ مدت).

### ۱۸.۳ Enrollment
Enrollment رابطهٔ آموزشی است و Entitlement مجوز دسترسی. در MVP: پس از `EntitlementGranted` یک Enrollment (`ACTIVE`) برای گزارش/پیشرفت ساخته می‌شود؛ شکستن Enrollment نباید دسترسی را بشکند و با retry جداگانه جبران می‌شود. School Enrollment ندارد.

---

## ۱۹. کتابخانه، پلی‌لیست و علاقه‌مندی (S7)

- **دو لیست مستقل:** `purchased` ← از Entitlement فعال؛ `uploaded` ← از `courses` با `provider_account_id = من`. «پلی‌لیست سیستمی» (ATTENDED/UPLOADED/FAVORITES) که Data Dictionary قدیمی داشت **ساخته نمی‌شود**؛ این‌ها نماهای کتابخانه‌اند، نه پلی‌لیست.
- **`playlists`**: `id`, `account_id`, `title` (≤ ۱۰۰), `description`, `slug`, `visibility` (`PRIVATE` پیش‌فرض/`PUBLIC`)؛ فقط پلی‌لیست‌های ساخته‌شدهٔ کاربر.
- **`playlist_items`**: `id`, `playlist_id`, `course_id`, `position`, `added_at`؛ یکتا `(playlist_id, course_id)`. **فقط دوره** (نه درس) `[پیش‌فرض]`.
- مجاز برای افزودن: دورهٔ `PUBLISHED`، یا دورهٔ خود کاربر در هر وضعیت (فقط برای خودش در پلی‌لیست `PRIVATE`؛ در پلی‌لیست `PUBLIC` آیتم غیرمنتشر برای دیگران نمایش داده نمی‌شود).
- پلی‌لیست `PUBLIC` فقط دوره‌های `PUBLISHED` را به عموم نشان می‌دهد؛ دوره‌ای که بعداً آرشیو شد از نمای عمومی حذف می‌شود ولی از پلی‌لیست مالک پاک نمی‌شود.
- پلی‌لیست هرگز Entitlement نمی‌سازد؛ پخش همیشه از Entitlement بررسی می‌شود.
- سقف‌ها در تنظیمات: `[پیش‌فرض]` ۵۰ پلی‌لیست برای هر کاربر، ۲۰۰ دوره در هر پلی‌لیست.
- **`favorites`**: `account_id`, `course_id`, `created_at` — یکتا؛ `/account/favorites`؛ دکمهٔ قلب در `CourseCard` و صفحهٔ دوره (برای ورودکرده؛ School هم می‌تواند علاقه‌مندی داشته باشد).
- پروفایل عمومی فقط پلی‌لیست‌های `PUBLIC` را نشان می‌دهد؛ علاقه‌مندی همیشه خصوصی.

---

## ۲۰. بررسی توازن: هر برش چه چیزی را نهایی می‌کند

| برش | جدول‌های جدید | تست‌های الزامی (افزون بر بخش ۹) |
|---|---|---|
| S1 | `accounts, roles, permissions, role_permissions, account_roles, auth_sessions, school_applications, audit_logs` + توکن‌های تأیید ایمیل/بازیابی | قفل ورود، rotation توکن، ابطال نشست با تغییر رمز، یکسان بودن پاسخ ثبت‌نام/فراموشی، School نمی‌خرد، نقش‌دهی فقط Owner |
| S2 | `person_profiles, school_profiles` | username رزرو/قاعده، ۴۰۴ برای PRIVATE/تعلیق، نبود فیلد خصوصی در API عمومی، آپلود تصویر نامعتبر |
| S3 | `courses, course_chapters, lessons, categories, course_categories, tags, course_tags, course_price_changes, course_review_events, course_change_requests` | شرایط ارسال، IDOR دوره، بازبین≠عرضه‌کننده، ویرایش منتشرشده، `video_status` ناقص مانع ارسال، حذف درس دارای پیشرفت |
| S4 | `course_listing, lesson_progress` (+ `entitlements` با `ADMIN_GRANT`) | همگام‌سازی listing با آرشیو/قیمت، فیلتر AND/OR و facet count، نرمال‌سازی فارسی، preview در برابر Entitlement، موقعیت پخش نامعتبر |
| S7 | `playlists, playlist_items, favorites` | عضویت پلی‌لیست دسترسی نمی‌دهد، نمای عمومی فقط PUBLISHED، سقف‌ها |
