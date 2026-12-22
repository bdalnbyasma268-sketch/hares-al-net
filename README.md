<div align="center" dir="rtl">

# 🛡️ حارس النت — Hares Al-Net

**تطبيق أندرويد مفتوح المصدر لقياس استهلاك الإنترنت اليومي (بيانات الهاتف + الواي فاي) وإيقاف الإنترنت تلقائياً عن التطبيقات عند بلوغ الحد اليومي عبر جدار حماية VPN محلي — مع حد يومي مستقل لواتساب وقائمة استثناءات مخصصة.**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

</div>

---

<div dir="rtl">

## نبذة عن التطبيق

**حارس النت (Hares Al-Net)** هو تطبيق أندرويد خفيف يعمل **محلياً 100% على جهازك بدون روت وبدون أي سيرفر خارجي** لمساعدتك على التحكم الكامل في باقة الإنترنت اليومية:

- يراقب استهلاك **بيانات الهاتف والواي فاي معاً** لحظياً بدقة عالية عبر `NetworkStatsManager`.
- يتيح لك تحديد **حد يومي عام للهاتف**، وبمجرد الوصول إليه يُفعّل جدار حماية محلي (`VpnService`) يوقف الإنترنت تلقائياً عن كل التطبيقات **عدا التطبيقات المستثناة (مثل واتساب)**.
- يدعم **حداً يومياً مستقلاً لواتساب**؛ فإذا انتهى حد الهاتف يظل واتساب يعمل ضمن حصته المتبقية، وإذا انتهت حصة واتساب يتوقف وحده مع استمرار باقي التطبيقات!
- يصفّر العدادات ويرفع الحظر تلقائياً عند **منتصف الليل**، ويعيد تشغيل المراقبة تلقائياً بعد **إعادة تشغيل الهاتف**.

---

## المميزات الرئيسية

| الميزة | الوصف |
| :--- | :--- |
| **قياس دقيق لاستهلاك اليوم** | قراءة مباشرة لاستهلاك بيانات الهاتف والواي فاي عبر `NetworkStatsManager` مع بديل فوري (`TrafficStats`) قبل منح الصلاحية. |
| **جدار حماية VPN محلي (بدون روت)** | يستخدم واجهة `android.net.VpnService` لحظر الاتصال محلياً على الجهاز دون إرسال أي بيانات لأي خادم خارجي. |
| **حد يومي مستقل لواتساب** | بطاقة مخصصة للتحكم في حصة واتساب (`WhatsApp` و`WhatsApp Business`) بشكل منفصل عن حد الهاتف العام. |
| **قائمة الاستثناءات (`Exceptions`)** | اختيار أي تطبيقات تريد استثناءها من الحظر مع بحث سريع بين التطبيقات المثبتة. |
| **السجل والإحصائيات (`History`)** | رسم بياني لاستهلاك آخر **7 أيام** محفوظ محلياً في قاعدة بيانات Room، مع قائمة أكثر التطبيقات استهلاكاً اليوم. |
| **التجديد التلقائي والإشعارات** | تنبيه عند بلوغ **80%** من الحد اليومي، زر لرفع الحظر مؤقتاً حتى منتصف الليل، وتصفير يومي تلقائي عبر `AlarmManager`. |
| **واجهة عربية أصلية (`RTL`)** | مصممة بالكامل بـ **Jetpack Compose** و**Material 3** ودعم كامل للغة العربية. |

---

## المعمارية والتقنيات المستخدمة

```text
app/src/main/java/com/example/
├── MainActivity.kt                     # نقطة الدخول والهيكل الرئيسي (Bottom Navigation + RTL)
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt              # قاعدة بيانات Room المحلية
│   │   ├── DailyUsageEntity.kt         # سجل الاستهلاك اليومي
│   │   ├── WhitelistedAppEntity.kt     # التطبيقات المستثناة من الحظر
│   │   ├── NetGuardDao.kt              # استعلامات Room
│   │   ├── PreferencesRepository.kt    # حفظ الإعدادات عبر DataStore Preferences
│   │   └── NetGuardRepository.kt       # الطبقة الموحدة لإدارة البيانات
│   └── network/
│       └── DataUsageTracker.kt         # قراءة استهلاك الهاتف والتطبيقات (NetworkStatsManager)
├── service/
│   ├── DataMonitorService.kt           # خدمة مراقبة مستمرة في الخلفية (Foreground Service)
│   ├── FirewallVpnService.kt           # جدار حماية VPN محلي لحظر التطبيقات غير المستثناة
│   ├── FirewallStateHolder.kt          # حالة الجدار والاتصال اللحظية (StateFlow)
│   └── NotificationHelper.kt           # قنوات وإشعارات المراقبة والتحذير والحظر
├── receiver/
│   ├── MidnightResetReceiver.kt        # تصفير الحدود اليومية تلقائياً في منتصف الليل
│   └── BootCompletedReceiver.kt        # استئناف المراقبة بعد إعادة تشغيل الهاتف
├── ui/
│   ├── screens/                        # HomeScreen, ExceptionsScreen, HistoryScreen
│   ├── components/                     # UsageGaugeCard, WhatsAppQuotaCard, LimitEditorDialog
│   ├── viewmodel/MainViewModel.kt      # إدارة حالة الواجهة (MVVM + Coroutines Flow)
│   └── theme/                          # ألوان وخطوط Material 3
└── util/FormatUtils.kt                 # تنسيق الأحجام والوقت والتواريخ
```

---

## الصلاحيات المستخدمة ولماذا؟

يعمل التطبيق **محلياً بالكامل** ولا يجمع أو يرسل أي بيانات خارج هاتفك:

- **`BIND_VPN_SERVICE`**: لإنشاء جدار حماية محلي على الهاتف فقط يمنع التطبيقات غير المستثناة من الوصول للإنترنت عند انتهاء الحد.
- **`PACKAGE_USAGE_STATS`**: لقراءة استهلاك بيانات الهاتف والواي فاي لكل تطبيق بدقة من نظام أندرويد.
- **`FOREGROUND_SERVICE` / `POST_NOTIFICATIONS`**: لإبقاء المراقبة شغالة باستمرار وعرض إشعار الاستهلاك وتنبيه الـ 80%.
- **`RECEIVE_BOOT_COMPLETED`**: لإعادة تفعيل المراقبة وجدولة التصفير اليومي بعد إعادة تشغيل الجهاز.

---

## طريقة البناء والتشغيل (Build from Source)

### المتطلبات
- **Android Studio** (Ladybug أو أحدث)
- **JDK 11+**
- جهاز أندرويد أو محاكي يعمل بنظام **Android 7.0 (API 24)** فأحدث

### الخطوات
1. انسخ المشروع:
   ```bash
   git clone https://github.com/bdalnbyasma268-sketch/hares-al-net.git
   cd hares-al-net
   ```
2. افتح المجلد في **Android Studio** وانتظر مزامنة Gradle، أو ابنِ نسخة Debug مباشرة من سطر الأوامر:
   ```bash
   ./gradlew assembleDebug
   ```
3. ثبّت الملف الناتج من `app/build/outputs/apk/debug/app-debug.apk` على هاتفك، وامنح التطبيق صلاحية **الوصول للاستخدام (Usage Access)** و**موافقة الـ VPN المحلي** عند أول تشغيل.

</div>

---

## English Summary

**Hares Al-Net (حارس النت)** is an open-source, 100% on-device Arabic Android app built with **Kotlin, Jetpack Compose, Material 3, Room, DataStore, `NetworkStatsManager`, and local `VpnService`**.

- Monitors combined **Mobile Data + Wi-Fi** daily usage accurately without root.
- Automatically activates a **local VPN firewall** when the daily cap is reached, blocking all apps except your custom whitelist (WhatsApp & WhatsApp Business by default).
- Supports an **independent daily quota for WhatsApp**, 7-day usage history chart, top data-consuming apps breakdown, 80% warning notifications, temporary pause-until-midnight toggle, and automatic midnight reset + boot persistence.

### Build Locally
```bash
git clone https://github.com/bdalnbyasma268-sketch/hares-al-net.git
cd hares-al-net
./gradlew assembleDebug
```

## License

Released under the [MIT License](LICENSE).
