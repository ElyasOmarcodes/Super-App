# تمرکز (Tamarkuz)

شخصي Android اپ د مطالعې او تمرکز لپاره — په Kotlin او Jetpack Compose لیکل شوی.

## څه کوي

- **د زنګونو سپین لیست:** یوازې هغه شمېرې چې په سپین لیست کې ثبت دي زنګ وهلای شي، نور ټول زنګونه بندېږي.
- **تور لیست:** یا برعکس — ټول زنګ وهلای شي، پرته له هغو کسانو چې په تور لیست کې دي.
  اختیاري: **ناثبت شمېرې** (چې په اړیکو کې نه دي) او **پټې شمېرې** هم بندې کړئ.
- **د ټولنیزو رسنیو بندول:** WhatsApp، Facebook، Messenger، Instagram، TikTok، YouTube، Telegram، Snapchat، X، imo، Viber او نور (۲۲ اپونه، د Lite او Business نسخو سره).
  هر اپ یا **مطلق بند** دی، یا **د کوډ سره** د څو دقیقو لپاره خلاصېږي. که دا اپونه وروسته نصب شي، هم بند پاتې کیږي.
- **د ننوتلو ثابت کوډ:** اپ هر ځل د کوډ غوښتنه کوي.
- له Android 10 (API 29) څخه تر Android 17 پورې.

## کوډ

اصلي کوډ `1234` دی. د بدلولو لپاره په GitHub کې:
**Settings → Secrets and variables → Actions → New repository secret**
نوم: `APP_PASSCODE`، ارزښت: ۴ تر ۸ رقمه. بیا نوی بیلډ جوړ کړئ. په APK کې یوازې د کوډ hash ساتل کیږي.

## بیلډ

هر push ته GitHub Actions (`.github/workflows/android.yml`) APK جوړوي، سکرین شاټونه اخلي، او په **Releases** کې یې خپروي.

## له نصب وروسته — درې د ساتنې کچې

د «ساتنه» په پاڼه کې:

**۱ · بنسټیزه:** د زنګ څارونکی رول، د تلیفون او اړیکو اجازې، د لاسرسي خدمت
(که «Restricted setting» ولیدل شو: د اپ معلومات ← ⋮ ← *Allow restricted settings*)،
خبرتیاوې، د بیټرۍ محدودیت، د ناکارول شوو اپونو پاکول، او د جوړونکي «Autostart».

**۲ · سخت حالت:** «د وسیلې مدیر» (Device admin) — تر هغه چې فعال وي اپ نه حذفیږي.
سخت حالت د تمرکز تنظیمات، د حذف کړکۍ او د لاسرسي پاڼه بندوي، او د هر ډال بندول کوډ غواړي.

**۳ · کلا (Device Owner):** یو ځل د کمپیوټر سره:
1. د تلیفون په اړه ← *Build number* اووه ځله ټک کړئ؛ بیا *USB debugging* روښانه کړئ.
2. ټول حسابونه (ګوګل، شیاومي، سامسونګ…) لنډمهاله لرې کړئ.
3. ```
   adb shell dpm set-device-owner com.elyas.tamarkuz/.service.AdminReceiver
   adb shell pm grant com.elyas.tamarkuz android.permission.WRITE_SECURE_SETTINGS
   ```
4. حسابونه بېرته زیات کړئ.

بیا Android پخپله د حذف مخه نیسي، بند اپونه د سیسټم په کچه «ځنډول» (suspend) کیږي، او فابریکي ریسیټ او خوندي حالت هم بندیدای شي.
د حذف کولو لپاره: ساتنه ← «ټولې ساتنې لرې کړه» (کوډ غواړي).

فونټ: [Vazirmatn](https://github.com/rastikerdar/vazirmatn) — SIL Open Font License (`licenses/OFL-Vazirmatn.txt`).
