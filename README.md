# سكينة TV · Sakina TV

شاشة رئيسية عربية إسلامية لأجهزة Android TV / Google TV، من غير زحمة البرامج اللي مش محتاجها.

*A calm Arabic/Islamic home screen for Android TV, plus safe, reversible debloating.*

## فيها إيه

- رسالة ترحيب باسم عيلتك، الساعة، اليوم، التاريخ الميلادي والهجري
- مواقيت الصلاة والعدّ التنازلي للصلاة الجاية ، وتكبير "الله أكبر" عند دخول وقت الصلاة (مش الأذان كامل)
- الطقس، آية قرآنية، خلفية متحركة، 4 تصميمات للشاشة
- ترتيب الأيقونات: اضغط OK ضغطة طويلة على الأيقونة وحرّكها بالأسهم
- مساعد ذكي بالاسم اللي تختاره (محتاج مفتاح Groq)
- إخفاء البرامج اللي تختارها، وتقدر ترجّعها

## المطلوب

- كمبيوتر Windows عليه [Python 3](https://www.python.org/downloads/)
- التلفزيون والكمبيوتر على نفس الشبكة
- Android 8 أو أحدث على التلفزيون

## التسطيب

1. على التلفزيون: الإعدادات ← حول الجهاز ← اضغط على **Build number** سبع مرات، وبعدين فعّل **Network debugging** (أو USB debugging) من Developer options.
2. اعرف عنوان IP للتلفزيون من إعدادات الشبكة.
3. نزّل المشروع، ونزّل `sakina-tv.apk` من صفحة **Releases** وحطّه جنب `setup.cmd`.
4. افتح `setup.cmd` واملأ البيانات: IP، اسم العيلة، اسم المساعد، المدينة، طريقة حساب الصلاة، ومفتاح Groq (اختياري).
5. لما التلفزيون يسألك Allow debugging اختار **Always allow**.
6. في الآخر هتظهر قائمة بالبرامج: علّم على اللي عايز تخفيه بس.

لتغيير أي اختيار بعدين شغّل `setup.cmd` تاني.

## مفتاح المساعد الذكي

اعمل مفتاح من [console.groq.com](https://console.groq.com/keys). المفتاح بيتحفظ على التلفزيون بس. ما تحطوش في أي ملف أو issue.
عشان الصوت العربي، لازم توافق على شروط موديل `canopylabs/orpheus-arabic-saudi` من موقع Groq. الباقة المجانية ليها حد يومي.

## الرجوع للأصل

```powershell
powershell -ExecutionPolicy Bypass -File .\uninstall.ps1 -TvHost 192.168.1.50
```

احتفظ بفولدر `backup`: فيه اسم اللانشر الأصلي وقائمة البرامج المخفية.

## حدود مهمة

- **اتجرّبت على جهاز واحد: Haier MatrixTV (Android 14).** أجهزة تانية ممكن تحتاج تعديل، خصوصاً زراير الريموت.
- لو المثبّت ما عرفش اللانشر الأصلي بتاع جهازك هيقف من غير ما يعطّل حاجة.
- التطبيق بيستخدم خدمة Accessibility عشان زرار الريموت وتنفيذ الخطوات داخل البرامج.
- الخصوصية: مكان المدينة بيتبعت لـ Aladhan و Open-Meteo، وكلامك مع المساعد بيتبعت لـ Groq.
- إعداد ADB بيدّي الكمبيوتر تحكم كامل في التلفزيون. اقفل Network debugging بعد ما تخلص.

## البناء من الكود

محتاج JDK 17 و Android SDK، وبعدها `setup.cmd` هيبني التطبيق لو `sakina-tv.apk` مش موجود.

## الفضل والرخصة

مبني على [cleanyourtv](https://github.com/Gathin23/cleanyourtv) لـ Gathin، برخصة MIT (شوف [LICENSE](LICENSE)).
خطوط Aref Ruqaa و Outfit برخصة SIL OFL، والأيقونات الموسمية من Fluent Emoji (MIT).
صوت التكبير مقصوص ومحسّن من [Beautiful adhan](https://commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg) لـ Adam-synagda على Wikimedia Commons، برخصة CC0.
