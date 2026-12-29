package tw.listen.pocket;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.os.Build;
import android.os.LocaleList;
import java.io.*;
import java.util.*;

/** In-app locale selection on Android 10+, synced with Android 13's per-app settings. */
final class L {
    static final String[] tags={"","zh-Hant","zh-Hans","en","ja","ko","vi"};
    static final String[] names={"跟隨系統","繁體中文","简体中文","English","日本語","한국어","Tiếng Việt"};
    private static final Map<String,String[]> strings=new HashMap<>();
    private static volatile int index=-1;
    static synchronized void init(Context c){
        if(strings.isEmpty())try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("ui.tsv"),"UTF-8"))){
            String line;
            while((line=r.readLine())!=null){
                if(line.isEmpty()||line.startsWith("#"))continue;
                String[] fields=line.split("\t",-1);
                if(fields.length!=6)throw new IOException("Invalid translation: "+fields[0]);
                strings.put(fields[0],fields);
            }
        }catch(IOException e){throw new IllegalStateException(e);}
        String pref=choice(c);
        Locale l=pref.isEmpty()?c.getResources().getConfiguration().getLocales().get(0):Locale.forLanguageTag(pref);
        index=column(l);
    }
    private static int column(Locale l){
        if(l.getLanguage().equals("zh")){
            boolean trad="Hant".equals(l.getScript())||(!"Hans".equals(l.getScript())&&Arrays.asList("TW","HK","MO").contains(l.getCountry()));
            return trad?0:1;
        }
        for(int i=3;i<tags.length;i++)if(tags[i].equals(l.getLanguage()))return i-1;
        return 2;
    }
    static String choice(Context c){
        if(Build.VERSION.SDK_INT>=33){
            LocaleList list=c.getSystemService(LocaleManager.class).getApplicationLocales();
            return list.isEmpty()?"":tags[column(list.get(0))+1];
        }
        return c.getSharedPreferences("interface",0).getString("locale","");
    }
    static void select(Activity a,String code){
        if(choice(a).equals(code))return;
        if(Build.VERSION.SDK_INT>=33){
            a.getSystemService(LocaleManager.class).setApplicationLocales(LocaleList.forLanguageTags(code));
        }else{
            a.getSharedPreferences("interface",0).edit().putString("locale",code).apply();
            a.recreate();
        }
    }
    static Locale locale(){return Locale.forLanguageTag(tags[index<0?3:index+1]);}
    static boolean traditional(){return index==0;}
    static String t(Context c,String s){if(index<0)init(c);return t(s);}
    static String t(String s){
        if(s==null)return "";
        String[] row=strings.get(s);
        return row==null?s:row[index<0?2:index];
    }
    static String fmt(String key,Object... values){return String.format(locale(),t(key),values);}
    static String displayLanguage(String lang){
        if("zh".equals(lang))return t("中文");
        if("en".equals(lang))return t("英文");
        if("ko".equals(lang))return t("韓文");
        if("ja".equals(lang))return t("日文");
        if("vi".equals(lang))return t("越南文");
        return Locale.forLanguageTag(lang).getDisplayLanguage(locale());
    }
}
