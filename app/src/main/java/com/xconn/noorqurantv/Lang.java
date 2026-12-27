package com.xconn.noorqurantv;

import android.content.Context;
import java.util.HashMap;
import java.util.Map;

/**
 * UI language (v1.8): العربية / English / Français for the main interface.
 * Arabic remains the language of Qur'an and adhkar texts; when English or
 * French is chosen, ayah and adhkar translations are shown alongside.
 */
public final class Lang {
    private Lang() {}
    public static final String AR = "ar", EN = "en", FR = "fr";

    public static String code(Context c) {
        String v = Prefs.sp(c).getString("ui_lang", AR);
        return (EN.equals(v) || FR.equals(v)) ? v : AR;
    }
    public static boolean rtl(Context c) { return AR.equals(code(c)); }
    public static String name(String code) {
        return EN.equals(code) ? "English" : FR.equals(code) ? "Français" : "العربية";
    }
    /** Quran.com translation resource id for the chosen language (0 = Arabic). */
    public static int translationId(Context c) {
        String l = code(c);
        if (EN.equals(l)) return 20; // Saheeh International
        if (FR.equals(l)) return 31; // Muhammad Hamidullah
        return 0;
    }

    private static final Map<String, String[]> M = new HashMap<>();
    static {
        // key, ar, en, fr
        String[][] rows = {
            {"home","الرئيسية","Home","Accueil"},
            {"surahs","السور","Surahs","Sourates"},
            {"reciters","القرّاء","Reciters","Récitateurs"},
            {"search","البحث","Search","Recherche"},
            {"adhkar","الأذكار والأدعية","Adhkar & Duas","Adhkar et invocations"},
            {"prayer","مواقيت الصلاة","Prayer times","Heures de prière"},
            {"live","بث مباشر","Live","En direct"},
            {"sources","المصادر","Sources","Sources"},
            {"settings","الإعدادات","Settings","Réglages"},
            {"tagline","قراءة، استماع، بحث، مواقيت الصلاة","Read, listen, search, prayer times","Lire, écouter, rechercher, prières"},
            {"next_prayer","الصلاة القادمة","Next prayer","Prochaine prière"},
            {"surahs_title","سور القرآن الكريم","Surahs of the Holy Quran","Sourates du Saint Coran"},
            {"choose_surah","اختر سورة للقراءة أو الاستماع","Choose a surah to read or listen","Choisissez une sourate à lire ou écouter"},
            {"reciters_title","القرّاء والتلاوات","Reciters & recitations","Récitateurs et récitations"},
            {"search_reciter","ابحث عن قارئ أو رواية...","Search reciter or riwayah...","Rechercher un récitateur..."},
            {"search_btn","بحث","Search","Chercher"},
            {"listen","استماع","Listen","Écouter"},
            {"read_surah","قراءة السورة","Read surah","Lire la sourate"},
            {"choose_reciter","اختيار قارئ","Choose reciter","Choisir un récitateur"},
            {"play","تشغيل","Play","Lecture"},
            {"pause","إيقاف مؤقت","Pause","Pause"},
            {"prev_surah","السورة السابقة","Previous surah","Sourate précédente"},
            {"next_surah","السورة التالية","Next surah","Sourate suivante"},
            {"current_ayah","الآية الحالية","Current ayah","Verset actuel"},
            {"translation","الترجمة","Translation","Traduction"},
            {"close","إغلاق","Close","Fermer"},
            {"watch_prayer","مشاهدة الصلاة","Watch the prayer","Regarder la prière"},
            {"open_adhkar","فتح الأذكار","Open adhkar","Ouvrir les adhkar"},
            {"open_hisn","فتح حصن المسلم","Open Hisn al-Muslim","Ouvrir Hisn al-Muslim"},
            {"language","لغة الواجهة","Interface language","Langue de l'interface"},
            {"makkah_live","بث مباشر من الحرم المكي","Live from the Holy Mosque (Makkah)","En direct de la Mosquée sacrée (La Mecque)"},
            {"madinah_live","بث مباشر من المسجد النبوي","Live from the Prophet's Mosque (Madinah)","En direct de la Mosquée du Prophète (Médine)"},
            {"loading","جارٍ التحميل...","Loading...","Chargement..."},
            {"ayah","آية","ayahs","versets"},
            {"makki","مكية","Makki","Mecquoise"},
            {"madani","مدنية","Madani","Médinoise"},
            {"results","النتائج المعروضة","Results shown","Résultats affichés"},
            {"resume_title","متابعة الاستماع","Resume listening","Reprendre l'écoute"},
            {"resume_q","هل تريد الاستمرار من حيث توقفت أم البدء من الأول؟","Continue where you stopped or start over?","Continuer où vous vous êtes arrêté ou recommencer ?"},
            {"resume_continue","الاستمرار من حيث توقفت","Continue where I stopped","Continuer"},
            {"resume_restart","البدء من الأول","Start over","Recommencer"},
        };
        for (String[] r : rows) M.put(r[0], r);
    }

    public static String t(Context c, String key) {
        String[] r = M.get(key);
        if (r == null) return key;
        String l = code(c);
        return EN.equals(l) ? r[2] : FR.equals(l) ? r[3] : r[1];
    }
}
