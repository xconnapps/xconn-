package com.xconn.noorqurantv;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import java.util.ArrayList;
import java.util.List;
/**
 * Weather-app city sync/diagnostic for Ali's receiver weather app
 * ("Weather Forecast", version 2.2, green icon with black cloud).
 * Candidate package com.info.weather.forecast (web search: V2.2/versionCode 12)
 * is NOT icon-confirmed, so treated as candidate only. Only legitimate public
 * interfaces are used: PackageManager visibility (declared <queries>),
 * labels/versions, and EXPORTED content providers. Never reads another app's
 * private data or bypasses the Android sandbox. Manual city remains fallback.
 */
public final class WeatherCityProvider {
    private WeatherCityProvider() {}
    public static final String CANDIDATE_PACKAGE = "com.info.weather.forecast";
    public static final String EXPECTED_LABEL = "Weather Forecast";
    public static final class Detected {
        public String pkg, label, versionName; public int versionCode;
        public String describe(){return label+" - "+pkg+Lang.s(" - إصدار ")+versionName+" ("+versionCode+")";}
    }
    public static final class Result {
        public List<Detected> detected = new ArrayList<>();
        public Data.City city; public String rawCity; public String statusArabic="";
    }
    public static Data.City cityFromWeatherApp(Context ctx){ return null; }
    public static List<Detected> detect(Context ctx){
        List<Detected> out=new ArrayList<>(); PackageManager pm=ctx.getPackageManager();
        addIfPresent(pm,CANDIDATE_PACKAGE,out);
        try{
            Intent main=new Intent(Intent.ACTION_MAIN); main.addCategory(Intent.CATEGORY_LAUNCHER);
            for(ResolveInfo ri: pm.queryIntentActivities(main,0)){
                if(ri.activityInfo==null) continue;
                CharSequence label=ri.loadLabel(pm);
                if(label!=null && EXPECTED_LABEL.equalsIgnoreCase(label.toString().trim()))
                    addIfPresent(pm,ri.activityInfo.packageName,out);
            }
        }catch(Exception ignored){}
        return out;
    }
    private static void addIfPresent(PackageManager pm,String pkg,List<Detected> out){
        if(pkg==null) return;
        for(Detected d:out) if(pkg.equals(d.pkg)) return;
        try{
            PackageInfo pi=pm.getPackageInfo(pkg,0); Detected d=new Detected(); d.pkg=pkg;
            CharSequence l=pm.getApplicationLabel(pi.applicationInfo);
            d.label=l==null?pkg:l.toString();
            d.versionName=pi.versionName==null?"?":pi.versionName; d.versionCode=pi.versionCode;
            out.add(d);
        }catch(Exception ignored){}
    }
    /** Call off UI thread. Tries exported providers only. */
    public static Result sync(Context ctx){
        Result r=new Result(); r.detected=detect(ctx);
        if(r.detected.isEmpty()){
            r.statusArabic=Lang.s("لم يُعثر على تطبيق Weather Forecast ولا على الحزمة المرشحة ")+CANDIDATE_PACKAGE
                +Lang.s(" على هذا الجهاز. تبقى المدينة اليدوية مستخدمة. أرسل لقطة من معلومات التطبيق (الاسم والحزمة) للتأكيد.");
            return r;
        }
        StringBuilder found=new StringBuilder();
        for(Detected d:r.detected){ if(found.length()>0)found.append(Lang.s("؛ ")); found.append(d.describe()); }
        for(Detected d:r.detected){
            String raw=cityFromExportedProviders(ctx,d.pkg);
            if(raw!=null && !raw.trim().isEmpty()){ r.rawCity=raw.trim(); r.city=matchCity(r.rawCity); break; }
        }
        if(r.city!=null){
            r.statusArabic=Lang.s("تم العثور على: ")+found+Lang.s(". حصلنا على المدينة «")+r.rawCity+Lang.s("» من واجهة عامة وتم تعيينها: ")+r.city.label()+".";
        }else if(r.rawCity!=null){
            r.statusArabic=Lang.s("تم العثور على: ")+found+Lang.s(". أعادت واجهة عامة قيمة «")+r.rawCity+Lang.s("» لكنها لا تطابق مدينة معروفة لدينا، فبقيت المدينة اليدوية.");
        }else{
            r.statusArabic=Lang.s("تم العثور على: ")+found+Lang.s(". لكن التطبيق لا يتيح مدينته المختارة عبر واجهة عامة (لا يسمح أندرويد بقراءة بياناته الخاصة)، فتبقى المدينة اليدوية مستخدمة ويمكنك تعديلها أعلاه. للتأكيد أرسل لقطة معلومات التطبيق لتطبيق الطقس تُظهر اسم الحزمة.");
        }
        return r;
    }
    private static String cityFromExportedProviders(Context ctx,String pkg){
        PackageInfo pi;
        try{ pi=ctx.getPackageManager().getPackageInfo(pkg,PackageManager.GET_PROVIDERS|PackageManager.GET_ACTIVITIES|PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS); }
        catch(Exception e){ return null; }
        if(pi.providers==null) return null;
        for(ProviderInfo prov:pi.providers){
            if(!prov.exported||prov.authority==null) continue;
            for(String a:prov.authority.split(";")){ String v=queryProvider(ctx,a.trim()); if(v!=null)return v; }
        }
        return null;
    }
    private static String queryProvider(Context ctx,String authority){
        Cursor cur=null;
        try{
            cur=ctx.getContentResolver().query(Uri.parse("content://"+authority),null,null,null,null);
            if(cur==null) return null;
            String[] cols=cur.getColumnNames(); int rows=0;
            while(cur.moveToNext()&&rows++<20){
                for(int i=0;i<cols.length;i++){
                    String col=cols[i]==null?"":cols[i].toLowerCase();
                    if(!(col.contains("city")||col.contains("location")||col.contains("place")||col.contains("name"))) continue;
                    try{ String v=cur.getString(i);
                        if(v!=null&&v.trim().length()>=2&&v.trim().length()<=60&&matchCity(v.trim())!=null) return v.trim();
                    }catch(Exception ignored){}
                }
            }
        }catch(Exception ignored){} finally{ if(cur!=null)try{cur.close();}catch(Exception ignored){} }
        return null;
    }
    static Data.City matchCity(String raw){
        if(raw==null) return null;
        String s=raw.trim().toLowerCase();
        for(Data.City c:Data.cities()) if(s.equals(c.name.toLowerCase())||s.contains(c.name.toLowerCase())) return c;
        String[][] en={{"mecca","مكة المكرمة"},{"makkah","مكة المكرمة"},{"medina","المدينة المنورة"},{"riyadh","الرياض"},{"jeddah","جدة"},{"dammam","الدمام"},{"khobar","الخبر"},{"taif","الطائف"},{"tabuk","تبوك"},{"abha","أبها"},{"hail","حائل"},{"cairo","القاهرة"},{"dubai","دبي"},{"doha","الدوحة"},{"kuwait","الكويت"},{"amman","عمّان"},{"baghdad","بغداد"},{"damascus","دمشق"},{"beirut","بيروت"}};
        for(String[] pair:en) if(s.contains(pair[0]))
            for(Data.City c:Data.cities()) if(c.name.equals(pair[1])) return c;
        return null;
    }
}
