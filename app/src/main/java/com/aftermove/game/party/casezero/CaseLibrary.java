package com.aftermove.game.party.casezero;

/** Static case texts (Arabic). Events are stored in TRUE chronological order; the engine shuffles which label shows which event. */
public final class CaseLibrary {
    private CaseLibrary() {}
    public static final int CASES = 4;
    public static final int EVENTS = 5;

    static final String[] TITLE_AR = {
        "مين بدّل ورقة الامتحان؟",
        "مين سرق آخر قطعة بيتزا؟",
        "مين فصل كهرباء المعمل؟",
        "إزاي اختفى الموبايل من وسط 6 أشخاص؟"
    };
    static final String[] TITLE_EN = {
        "Who swapped the exam paper?",
        "Who stole the last pizza slice?",
        "Who cut the lab power?",
        "How did the phone vanish from among 6 people?"
    };
    static final String[][] EVENTS_AR = {
        {"المدرج اتقفل بعد آخر محاضرة", "الدكتور سابق ورق الأسئلة على المكتب وخرج", "اتسمع صوت باب المكتب بيتفتح", "ورقة الأسئلة اتبدلت بورقة قديمة", "الدكتور رجع ولاحظ الفرق"},
        {"علبة البيتزا وصلت وهي مليانة", "الكل أخد قطعة وسابوا آخر قطعة", "النور اتطفى دقيقة", "العلبة اتلاقت فاضية", "لقوا فتات جبن جنب الكنبة"},
        {"المعمل بدأ تجربة التشغيل", "سخّان القهوة اتشغل مع الأجهزة", "اتسمع صوت طرقعة من لوحة الكهرباء", "كل الأجهزة اتطفت مرة واحدة", "حد لقى القاطع مرفوع"},
        {"الموبايل اتحط على الترابيزة", "الكل انشغل بالتصوير الجماعي", "حد وقّع كوباية", "اتنبهوا إن الترابيزة فاضية", "الموبايل رنّ من تحت الكنبة"}
    };
    static final String[][] EVENTS_EN = {
        {"The lecture hall was locked after the last class", "The doctor left the question papers on the desk and went out", "The office door was heard opening", "The question paper was replaced with an old one", "The doctor came back and noticed the difference"},
        {"The pizza box arrived full", "Everyone took a slice and left the last one", "The lights went off for a minute", "The box was found empty", "Cheese crumbs were found beside the sofa"},
        {"The lab started the power-on test", "The coffee heater was switched on with the devices", "A crack was heard from the electric panel", "All devices went off at once", "Someone found the breaker lifted"},
        {"The phone was put on the table", "Everyone got busy with the group photo", "Someone dropped a cup", "They noticed the table was empty", "The phone rang from under the sofa"}
    };

    public static String titleAr(int c) { return TITLE_AR[c]; }
    public static String titleEn(int c) { return TITLE_EN[c]; }
    /** @param chrono index in true chronological order (0..4) */
    public static String eventAr(int c, int chrono) { return EVENTS_AR[c][chrono]; }
    public static String eventEn(int c, int chrono) { return EVENTS_EN[c][chrono]; }
}
