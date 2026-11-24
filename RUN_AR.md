# تشغيل AFTERMOVE بالتفصيل

> ملاحظة مهمة: ريبو GitHub ده مرفوع بالمتصفح كملفات نصية، فمفيهوش `gradle-wrapper.jar` ولا `gradlew` (ملفات ثنائية). فتح المشروع من GitHub في Android Studio بدون الـ wrapper **ما اتجرّبش**. الطريقة المضمونة: استعمل ملف المصدر الكامل (`aftermove-android-source.zip`) اللي اتبعتلك، وفيه الـ wrapper جاهز. بعد ما تفك الضغط اتّبع الخطوات تحت.
> لو بتشتغل من ريبو GitHub بس: نزّل Gradle 8.7 (gradle.org/releases)، وشغّل جواه فولدر المشروع `gradle wrapper --gradle-version 8.7` الأول، وبعدها افتح المشروع في Android Studio.

## الطريقة 1: Android Studio (الأسهل)
1. نزّل أحدث Android Studio (Iguana أو أحدث). فيه JDK 17 جاهز جواه.
2. من GitHub: Code ثم Download ZIP، فُك الضغط. أو `git clone` للريبو.
3. في Android Studio: File ثم Open، واختار فولدر `aftermove-android` (اللي فيه `settings.gradle`).
4. استنى Gradle Sync يخلص. أول مرة بينزّل أدوات، وممكن يطلب تنزيل Android SDK Platform 34: وافق.
5. على موبايلك: Settings ثم About phone، دوس على Build number ٧ مرات، بعدين Developer options ثم شغّل USB debugging. وصّل الموبايل بكابل ووافق على رسالة الثقة.
6. فوق في Android Studio اختار جهازك من القايمة، ودوس Run (المثلث الأخضر). التطبيق هيتثبّت ويفتح.
   - لو معندكش موبايل: Tools ثم Device Manager ثم Create Device، اختار Pixel وAndroid 14 (API 34)، وشغّله وبعدها Run.

## الطريقة 2: سطر الأوامر
```
cd aftermove-android
./gradlew assembleDebug        # على ويندوز: gradlew.bat assembleDebug
```
الملف الناتج: `app/build/outputs/apk/debug/app-debug.apk`. انقله للموبايل وافتحه (هيطلب السماح بالتثبيت من مصدر غير معروف).

## تشغيل الاختبارات
```
./gradlew testDebugUnitTest
```
التقارير في `app/build/reports/tests/testDebugUnitTest/index.html`، والصور المرسومة في `app/build/renders/`.

## إزاي تلعب
- القايمة: اختار مستوى الكمبيوتر، وبعدين العب ضد الكمبيوتر أو لاعبين على نفس الموبايل.
- دورك: دوس على مربع منوّر (فيه رقم ١ لـ ٣ = عدد الخطوات) في خط مستقيم من لاعبك. أو دوس تخطّي الدور.
- الدوائر المنقّطة على اللوحة بتورّيك مكان الصدى الجاي لكل لاعب. الرقم ١ هيتنفّذ في دورك الجاي، والرقم ٢ اللي بعده.
- أول واحد يجمع ٣ نجوم دهبية يكسب. زر "؟" بيعرض القوانين.

## تكملة المباراة
لو قفلت اللعبة في نص مباراة، هيظهر في القايمة زرار "كمّل المباراة اللي فاتت" يرجّعك لنفس المكان.
