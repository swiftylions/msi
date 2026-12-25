# معماری و منطق کد

برای مدلی که تازه وارد پروژه شده. پیش از تغییر هر قابلیت، کد همان را باز کن؛ این فایل نقشه است، نه جایگزین کد.

## هدف
بازارگاه دوره‌ی موسیقی و صدا: هر کاربر هم خریدار است هم عرضه‌کننده؛ دوره پیش از انتشار بررسی می‌شود؛ فقط کسی که دسترسی دارد کامل می‌بیند.
هدف فعلی: کوچک‌ترین MVP قابل‌اجرا روی یک سرور. برای همین: **یک برنامه‌ی ماژولار** (نه microservice)، بدون Redis، ویدیو روی دیسک محلی تا انتقال به آروان.

## اجرا و تست
```bash
docker compose up -d                 # PostgreSQL روی پورت 5433
cd backend && mvn spring-boot:run    # پورت 8080
cd frontend && npm ci && npm run dev # http://localhost:5173 ، /api را به 8080 می‌فرستد
cd backend && mvn verify             # تست‌ها، دیتابیس لازم است
cd frontend && npm test && npm run build
```
پیش‌نیاز: JDK 25، Maven 3.9+، Node 22، Docker. CI (`.github/workflows/ci.yml`) روی هر push همین تست‌ها را اجرا می‌کند؛ اگر محیط مدل Java ندارد، نتیجه را از `gh run list -b <branch>` بگیرد.

## ماژول‌ها (`backend/src/main/java/ir/msi`)
هر ماژول: `web` (HTTP و اعتبارسنجی)، `application` (منطق)، `domain` (قواعد موجودیت)، `infrastructure` (repository و فایل).
هر ماژول schema خودش را دارد؛ بدون join و FK بین ماژول‌ها. ماژول دیگر فقط از طریق سرویس‌های `application` صدا زده می‌شود.

| ماژول | مسئول |
|---|---|
| `identity` | حساب، ورود، پروفایل، تعلیق حساب |
| `education` | دوره، فصل، درس، فایل‌ها، پیشرفت تماشا، سطل/بایگانی/توقیف، فهرست دسته‌بندی‌ها (`Categories`، `CategoryAdmin`؛ در دیتابیس، نه فایل) |
| `marketplace` | انتشار و بررسی (`CourseListing`)، کاتالوگ و رتبه‌بندی، پلی‌لیست و علاقه‌مندی، امتیاز و نظر (`RatingService`) |
| `entitlement` | چه کسی حق دیدن دارد؛ پلیر کامل |
| `commerce` | سفارش و جریان خرید (`CheckoutService`)، بازپرداخت، میز مالی و گزارش‌های مالی (`FinanceReportService`)، بازپرداخت به خریداران هنگام حذف دوره (`CourseSettlement`) |
| `paymentfinance` | interface درگاه (`PaymentGateway`: سامان یا ماکت)، `PaymentAttempt`، ledger، کیف پول‌ها و برداشت (`WalletService`) |
| `communication` | اعلان‌های درون‌برنامه‌ای (`NotificationService`؛ ماژول‌های دیگر `notify` را صدا می‌زنند و در تراکنش خودشان می‌ماند) |

**جهت وابستگی:** `commerce → paymentfinance` و `commerce → entitlement → marketplace → education → identity`. اگر ماژول پایین‌تر به بالاتر نیاز داشت، interface (Port) در پایین تعریف و در بالا پیاده می‌شود:
`CourseListingLifecyclePort` (در education، پیاده در marketplace) و `PurchasedCoursesPort` و `CourseStudentsPort` (در marketplace، پیاده در entitlement) و `CourseSettlementPort` (در education، پیاده در commerce؛ حذف دوره اول پول خریداران را برمی‌گرداند). دور وابستگی نساز.

## منطق اصلی و چرایی آن
### دو محور جدا برای دوره
1. **انتشار** (`marketplace.course_listing`): بدون ردیف = پیش‌نویس؛ `PENDING` → `PUBLISHED` / `NEEDS_CHANGES` (برمی‌گردد) / `REJECTED` (نهایی).
2. **پنهان‌بودن** (روی `education.course`): سطل (`deleted_at`)، بایگانی (`archived_at`)، توقیف (`suspended_at`).

چرا جدا: برداشتن توقیف یا بازیابی، دوره را دقیقاً به حالت قبل برمی‌گرداند. یک «soft delete» واحد این را نمی‌توانست.

| کار | چه کسی | کدام دوره | پاک‌شدن |
|---|---|---|---|
| سطل زباله | صاحب دوره | هرگز منتشر نشده | ۳۰ روز بعد (job ساعتی) یا دستی |
| بایگانی | صاحب دوره | منتشرشده | هرگز (ممکن است خریدار داشته باشد) |
| توقیف | ADMIN/OWNER (ADMIN نه روی دوره‌ی خود) | هر دوره | فقط OWNER دستی و فقط اگر هرگز منتشر نشده |

- دیده‌شدن عمومی = `PUBLISHED` + نه سطل، نه بایگانی، نه توقیف + حساب صاحبش `ACTIVE`. این شرط در `CatalogService.visible` **و** در query جستجو (`CourseRepository.search`) است؛ هر دو را با هم تغییر بده.
- دوره‌ی در بررسی یا منتشرشده قفل است (`editable=false`) تا همان چیزی که بررسی شده منتشر شود. اصلاح ادمین هنگام تأیید در `course_correction` ثبت و به صاحب دوره نشان داده می‌شود.
- شرط ارسال برای بررسی: توضیح، رده، دسته، کاور، حداقل یک درس و ویدیو برای همه، پروفایل (تا نام مدرس کنار دوره باشد).
- بازبین: ADMIN دوره‌ی خودش را نه؛ OWNER می‌تواند (تصمیم مالک).

### دسترسی به ویدیو (`LearningService.accessible`)
به ترتیب: ADMIN/OWNER (نظارت) یا سازنده‌ی دوره → هر دوره‌ای جز سطل. بقیه: Entitlement فعال **و** `PUBLISHED` **و** توقیف‌نشده. بایگانی دسترسی را نمی‌بندد. در غیر این صورت `404`.
فقط Entitlement مجوز خریدار است؛ پرداخت، پلی‌لیست یا ثبت‌نام مجوز نمی‌دهد. منبعش خرید (`PURCHASE`) یا اعطای دستی (`ADMIN_GRANT`).
مسیرهای دیگر ویدیو: `/api/catalog/{id}/lessons/{lessonId}/preview` (عمومی، فقط درس پیش‌نمایش) و `/api/lessons/{lessonId}/video` (ویرایشگر و صف بررسی).

### خرید (`CheckoutService`)
`POST /api/courses/{id}/orders` سفارش با snapshot قیمت می‌سازد → token از درگاه → کاربر به بانک → بانک به `/api/payments/saman/callback` (فرم، بدون session و CSRF) → **verify سمت سرور** → در یک تراکنش: `PAID`، Entitlement `PURCHASE`، ledger فقط‌افزودنی.
callback فقط نشانه است و چیزی را ثابت نمی‌کند. تماس با درگاه بیرون از تراکنش DB است. پاسخ نرسیده = `UNRESOLVED` و دکمه‌ی «بررسی دوباره». مبلغ نامتطابق، پرداخت دوم یا دیرهنگام = بررسی دستی.
درگاه با `msi.payment.gateway` انتخاب می‌شود (`none` پیش‌فرض، `mock`، `sep`).

### پول (`WalletService`، `RefundService`)
هیچ موجودی ذخیره نمی‌شود؛ همیشه از ردیف‌ها جمع می‌خورد: `seller_earning` (هر فروش یک ردیف، تا `available_at` نگه داشته)، `withdrawal`، `wallet_entry` (فقط‌افزودنی). هر تصمیم پولی زیر قفل همان حساب است.
بازپرداخت (OWNER، کل سفارش): لغو دسترسی، برگشت سهم فروشنده، واریز به کیف واریزی، در یک تراکنش. فروشنده‌ی معلق‌شده در مهلت نگهداری: همین کار خودکار.

### پیشرفت
`education.lesson_progress`؛ فرانت هر ۱۵ ثانیه، هنگام توقف و پایان ذخیره می‌کند. تمام‌شده = پایان ویدیو یا ۹۰٪ (`msi.progress.completed-percent`). درصد دوره = درس‌های تمام‌شده ÷ درس‌های فعلی؛ جای جداگانه ذخیره نمی‌شود.

### پلی‌لیست
`marketplace.playlist` با `kind`: `CUSTOM` و سه فهرست سایت `FAVORITES`, `PURCHASED`, `UPLOADED`. ردیف فهرست سایت فقط وقتی ساخته می‌شود که چیزی در آن باشد یا نمایشش تغییر کند. خریداری‌شده از entitlement و بارگذاری‌شده از دوره‌های خود کاربر خوانده می‌شود (کپی نمی‌شود). پیش‌فرض: علاقه‌مندی و خریداری خصوصی (اطلاعات شخصی)، بارگذاری‌شده عمومی.

### هویت و امنیت
- ورود: شماره (ذخیره به شکل `+98…`) و رمز؛ ۵ تلاش در ۱۵ دقیقه (`LoginThrottle`، در حافظه). session cookie + CSRF (`XSRF-TOKEN`). در فرانت همه‌ی تغییرها از `shared/api.ts` (`send`) رد می‌شوند.
- `SecurityConfig` fail-closed است: هر مسیر فهرست‌نشده ورود می‌خواهد؛ `/api/admin/**` برای ADMIN/OWNER. مالکیت منبع جداگانه در سرویس بررسی می‌شود و پاسخ معمولاً `404` است تا وجود چیزی لو نرود.
- نقش کارکنان (`staff_role`) فعلاً دستی در دیتابیس تعیین می‌شود. حساب معلق در همان درخواست بعدی بیرون می‌افتد (`ActiveAccountFilter`).
- پاسخ‌های عمومی هیچ‌وقت شماره‌ی تلفن ندارند.

### فایل‌ها
`FileStorage` → `LocalFileStorage`، زیر `msi.storage.dir` (پیش‌فرض `backend/storage`، با دیتابیس backup شود). کلید فایل از ID ساخته می‌شود. ویدیو فقط MP4 (محتوا بررسی و مدت از خود فایل خوانده می‌شود، `Mp4`)، تا ۲GB. کاور دقیقاً ۱۶:۹، حداقل ۱۲۸۰×۷۲۰، تا ۳MB، JPEG/PNG و ذخیره به JPEG. جایگزینی آروان یعنی پیاده‌سازی تازه‌ی `FileStorage` و تغییر مسیر پخش.

**ویدیو روی آروان:** `VideoFiles` کلید `arvan:<videoId>` را به `VideoHost` (`ArvanVideoHost`) می‌دهد و بقیه را به `FileStorage`. `ArvanApi` دو پیاده‌سازی دارد: `HttpArvanApi` و `FakeArvanApi`. تنظیمات `msi.video.*` و `msi.arvan.*`. جدول‌ها: `education.video_channel` و `education.video_setting` (V23).

## API
| مسیر | کار |
|---|---|
| `/api/auth/*` | ثبت‌نام، ورود، خروج، من |
| `/api/profile` ، `/api/profiles/{username}[/playlists]` | پروفایل |
| `/api/courses/*` (+ `chapters`, `lessons`, `outline`, `cover`, `archive`) | ویرایش دوره توسط صاحب |
| `/api/my-courses/*` (+ `submit`, `trash`) | دوره‌های من |
| `/api/catalog/*` ، `/api/categories` | عمومی |
| `/api/learn/*` | تماشای کامل و پیشرفت |
| `/api/courses/{id}/orders` ، `/api/orders/{id}[/check]` | خرید |
| `/api/payments/saman/callback` ، `/api/mock-gateway/*` | بازگشت از بانک، درگاه ماکت |
| `/api/wallet[/withdrawals]` ، `/api/admin/finance/*` | کیف پول، امور مالی |
| `/api/my-playlists/*` ، `/api/playlists/{id}` | پلی‌لیست و علاقه‌مندی |
| `/api/catalog/{id}/ratings` ، `/api/my-ratings/*` ، `/api/rating-votes/*` ، `/api/admin/ratings` | امتیاز، نظر و «نظر مفید بود» |
| `/api/notifications/*` | اعلان‌ها |
| `/api/admin/categories` ، `/api/admin/category-groups` | ویرایش دسته‌بندی‌ها (فقط مالک) |
| `/api/admin/finance/reports/*` | گزارش‌های مالی فقط‌خواندنی (فقط مالک) |
| `/api/admin/reviews\|courses\|suspensions\|users\|access` | مدیریت |

## فرانت (`frontend/src`)
`features/<name>`: `auth, profile, courses, catalog, learn, playlists, review, admin, pricing, checkout, wallet, notifications, finance` و `shared` (`api`, `useLoad`, `styles`, `toast`). مسیرها در `App.tsx`. متن UI فارسی و راست‌چین؛ رنگ‌ها از توکن‌های `index.css`. صفحه‌ی عمومی دوره باید سبک بماند (بقیه lazy).

## دیتابیس
Flyway در `backend/src/main/resources/db/migration`. **مهاجرت اجراشده را ویرایش نکن**؛ فایل جدید `V<n>__...sql` (شماره‌ی بعدی در `01-STATUS.md`). Hibernate روی `validate` است.

## تست‌ها
تست‌های جریان (`*FlowTest`) برنامه را کامل بالا می‌آورند و با `TestBrowser` مثل مرورگر درخواست می‌فرستند؛ `ensureProfile` / `addCover` / `addLesson` دوره را آماده‌ی ارسال می‌کنند. برای هر قانون مجوز، حالت «نباید بتواند» را هم تست کن.

## افزودن یک قابلیت
مهاجرت → domain → repository → service → controller → `SecurityConfig` اگر عمومی است → صفحه در `features` → تست هر دو سمت → `01-STATUS.md`.

## بدهی‌های شناخته‌شده (ساده نگه داشته شده، نه فراموش‌شده)
- کاتالوگ و پلی‌لیست به ازای هر دوره query جدا می‌زنند؛ جستجو ID همه‌ی منتشرشده‌ها را می‌گیرد. با رشد داده: read model `course_listing` (Build Spec §17).
- نشست‌ها و محدودیت ورود در حافظه‌اند.
- فایل یتیم اگر حذف فیزیکی شکست بخورد فقط log می‌شود.
- تاریخچه‌ی رویدادها (`course_event`, `account_event`) ثبت می‌شود ولی صفحه ندارد.
