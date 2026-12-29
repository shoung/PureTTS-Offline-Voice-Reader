package tw.listen.pocket;
import java.util.*;
public class ParagraphQa {
 public static void main(String[] args) {
  List<String> p=BookText.split("清晨的霧沿著溪谷慢慢散開，石階上還留著夜裡的雨水。我推開書屋的木門，聽見門軸輕輕響了一聲。\n第二段很短。\n第三段也很短。");
  if(p.size()<4) throw new AssertionError("分段不足 "+p.size());
  if(!BookText.startsParagraph(p,0) || BookText.startsParagraph(p,1)) throw new AssertionError("第一段內部誤判");
  int second=p.indexOf("第二段很短。"), third=p.indexOf("第三段也很短。");
  if(second<0 || third<0 || !BookText.startsParagraph(p,second) || !BookText.startsParagraph(p,third)) throw new AssertionError("遺失自然段");
  if(!BookText.startsParagraph(Arrays.asList("一般清單"),0)) throw new AssertionError("一般清單相容性");
  System.out.println("自然段界線通過，共 "+p.size()+" 個朗讀片段");
 }
}
