package tw.listen.pocket;

import java.text.Collator;
import java.util.*;

/** Use vendor-provided labels only. Android has no mandatory voice gender field. */
final class VoiceNames {
    static String builtIn(String id){
        switch(id){
            case "mili-suqing":return L.t("蘇晴");
            case "mili-linxi":return L.t("林溪");
            case "mili-luchuan":return L.t("陸川");
            case "mine":return L.t("我的聲線");
            case "mei":case "amelia":case "minji":return L.t("女聲");
            case "wei":case "oscar":case "junho":return L.t("男聲");
            default:return L.t("系統聲音");
        }
    }
    private static String region(SystemNarrator.Option opt){
        Locale locale=Locale.forLanguageTag(opt.language);
        String region=locale.getDisplayCountry(L.locale());
        if(region.isEmpty())region=locale.getDisplayLanguage(L.locale());
        if("yue".equals(locale.getLanguage()))region+=" · "+L.t("粵語");
        return region;
    }
    static void append(List<ReadingService.VoiceOption> output,List<SystemNarrator.Option> data){
        Collator order=Collator.getInstance(L.locale());
        Map<String,Integer> sequence=new HashMap<>();
        data.sort(Comparator.comparing(VoiceNames::region,order).thenComparingInt(v->v.gender)
            .thenComparing(v->v.network).thenComparing(v->v.engine).thenComparing(v->v.name));
        for(SystemNarrator.Option opt:data){
            String area=region(opt);
            String gender=L.t(opt.gender==0?"女聲":opt.gender==1?"男聲":"聲線");
            int number=sequence.merge(area+"|"+opt.gender,1,Integer::sum);
            String label=area+" · "+gender+" "+number;
            String detail=opt.provider+" · "+L.t(opt.network?"需網路":"離線");
            output.add(new ReadingService.VoiceOption(opt.id(),label,detail,opt.network));
        }
    }
}
