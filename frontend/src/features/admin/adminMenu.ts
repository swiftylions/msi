import { tr } from '../../shared/i18n'

export type Entry = { to: string; label: string; hint: string; ownerOnly?: boolean }

/** What each staff role may open. The server enforces the same rules; this only keeps the screen tidy. */
export function adminGroups(): { title: string; entries: Entry[] }[] {
  return [
    {
      title: tr('محتوا و دوره‌ها', 'Content and courses'),
      entries: [
        { to: '/admin/reviews', label: tr('بررسی دوره‌ها', 'Course reviews'), hint: tr('دوره‌های منتظر تأیید', 'Courses waiting for approval') },
        { to: '/admin/courses', label: tr('مدیریت دوره‌ها', 'Manage courses'), hint: tr('همه‌ی دوره‌ها؛ توقیف و بایگانی', 'All courses; suspend and archive') },
        { to: '/admin/ratings', label: tr('نظرات دوره‌ها', 'Course ratings'), hint: tr('دیدن و حذف امتیاز و نظر کاربران', 'See and remove user ratings and comments') },
        { to: '/admin/reports', label: tr('گزارش‌های کاربران', 'User reports'), hint: tr('گزارش پروفایل، دوره و نظر', 'Reports about profiles, courses and ratings') },
        { to: '/admin/suspensions', label: tr('دوره‌های توقیف‌شده', 'Suspended courses'), hint: tr('گزارش توقیف و حذف نهایی', 'Suspension reports and final removal') },
      ],
    },
    {
      title: tr('کاربران و دسترسی', 'Users and access'),
      entries: [
        { to: '/admin/users', label: tr('مدیریت کاربران', 'Manage users'), hint: tr('تعلیق و نقش کاربران', 'Suspend users, staff roles') },
        { to: '/admin/access', label: tr('دسترسی دوره‌ها', 'Course access'), hint: tr('دادن یا لغو دسترسی یک کاربر به یک دوره', 'Give or take away one user’s access to a course') },
      ],
    },
    {
      title: tr('حسابداری و مالی', 'Accounting and finance'),
      entries: [
        { to: '/admin/accounting', label: tr('حسابداری', 'Accounting'), hint: tr('کمیسیون و تعدیل قیمت (ثبت تغییر فقط مالک)', 'Commission and price adjustment (only the owner can change)') },
        { to: '/admin/finance/reports', label: tr('گزارش مالی', 'Finance reports'), hint: tr('نمودارها، جدول‌ها و تعهدات سایت', 'Charts, tables and what the site owes'), ownerOnly: true },
        { to: '/admin/finance', label: tr('امور مالی', 'Finance'), hint: tr('فروش‌ها، دفتر، بازپرداخت و برداشت‌ها', 'Sales, ledger, refunds and withdrawals'), ownerOnly: true },
      ],
    },
    {
      title: tr('تنظیمات سایت', 'Site settings'),
      entries: [
        { to: '/admin/categories', label: tr('دسته‌بندی دوره‌ها', 'Course categories'), hint: tr('افزودن، ویرایش و حذف گروه و دسته', 'Add, edit and remove groups and categories'), ownerOnly: true },
        { to: '/admin/sms', label: tr('متن پیامک تأیید', 'Verification SMS'), hint: tr('ویرایش متن پیامک کد تأیید', 'Edit the text of the code SMS'), ownerOnly: true },
        { to: '/admin/video', label: tr('تنظیمات ویدیو', 'Video settings'), hint: tr('قفل IP لینک ویدیو', 'Video link IP lock'), ownerOnly: true },
      ],
    },
  ]
}

