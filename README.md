<div dir="rtl">

# SitakoCrates 🇮🇷

> پلاگین کریت (صندوق جوایز) مدرن برای Paper 1.20.1 با هولوگرام اختصاصی هر بازیکن، هد شناور، کلید سفارشی و انیمیشن‌های متنوع

**نسخه:** `1.0.0` · **پلتفرم:** `Paper 1.20+` · **جاوا:** `17+` · **فایل‌های سورس:** `15 اصلی / 1 تست`

---

## نحوه کارکرد پلاگین

بلوک‌های دلخواه در دنیا را به صندوق‌های جایزه تعاملی (`/crate`, `/crates`) با هدهای سه‌بعدی شناور و هولوگرام اختصاصی تبدیل می‌کند. بازیکنان می‌توانند شانس و لیست جوایز را قبل از باز کردن ببینند و با کلیدهای اختصاصی و انیمیشن‌های جذاب جوایز خود را دریافت کنند.

## ویژگی‌های کلیدی

- هولوگرام زنده و هدهای سفارشی شناور بالای هر کریت.
- انیمیشن‌های متنوع باز شدن صندوق و منوی پیش‌نمایش جوایز و درصد شانس.
- پشتیبانی از کلیدهای فیزیکی و آیتم‌های کاستوم.

## دستورات (Commands)

| دستور | نحوه استفاده | توضیح |
| :--- | :--- | :--- |
| `/crate` | `/crate <create|additem|addcmd|edit|givekey|giveall|takekey|setnonduplicate|setanimation|setdesc|setlevel|setaccent|sethead|setkeyhead|remove|reload|keys|massopen>` | Manage SitakoCrates, visuals, loot tables, and custom head keys |
| `/crates` | `/crates [menu|keys]` | Open the SitakoCrates menu or check your keys |

## دسترسی‌ها (Permissions)

| نود دسترسی | پیش‌فرض | توضیح |
| :--- | :---: | :--- |
| `sitakocrates.use` | `true` | Allows players to open crates, preview rewards, and check keys |
| `sitakocrates.admin` | `op` | Administrative permission to manage crates, visuals, and keys |

## بیلد و نصب (Build & Install)

</div>

```bash
mvn clean package
```

<div dir="rtl">

1. فایل `.jar` ساخته‌شده را از پوشه `target/` به پوشه `plugins/` سرور خود منتقل کنید.
2. سرور را ری‌استارت کنید تا فایل‌های تنظیمات پیش‌فرض ساخته شوند.

---

ساخته‌شده با ❤️ توسط **saeed1234** 🇮🇷 — توسعه‌دهنده پلاگین‌های اختصاصی ماینکرفت (**TakoMC / Sitako**)

</div>
