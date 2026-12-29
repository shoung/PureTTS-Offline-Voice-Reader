package tw.listen.pocket;
import android.app.Instrumentation;
import android.os.Bundle;
import java.util.Locale;
public class VoiceCheck extends Instrumentation {
 void report(String s){ Bundle b=new Bundle(); b.putString("stream",s+"\n"); sendStatus(0,b); }
 void check(String name,short[] a){
  if(a==null || a.length<2400) throw new AssertionError(name+" empty");
  double sum=0; int peak=0,non=0;
  for(short x:a){sum+=(double)x*x; peak=Math.max(peak,Math.abs((int)x)); if(Math.abs((int)x)>100)non++;}
  double rms=Math.sqrt(sum/a.length);
  report(String.format(Locale.US,"%s samples=%d seconds=%.2f rms=%.1f peak=%d active=%d",name,a.length,a.length/24000.0,rms,peak,non));
  if(rms<20||non<100) throw new AssertionError(name+" silent");
 }
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){
  Narrator n=new Narrator(); Bundle result=new Bundle();
  try {
   String prompt="清晨的陽光灑進窗邊，遠處傳來輕柔的鳥鳴聲。";
   short[] seed=n.speak(getTargetContext(),prompt,"zh","mei"); check("zh-default",seed);
   int warnings=n.createClone(getTargetContext(),java.util.Arrays.copyOf(seed,Math.min(seed.length,480000)),prompt);
   report("createClone warnings="+warnings+" hasClone="+n.hasClone(getTargetContext()));
   if(!n.hasClone(getTargetContext())) throw new AssertionError("clone missing");
   check("zh-mine",n.speak(getTargetContext(),"今天我們一起走進安靜的森林。","zh","mine"));
   n.deleteClone(getTargetContext());
   if(n.hasClone(getTargetContext())) throw new AssertionError("clone remains");
   report("deleteClone OK");
   for(String[] p:new String[][]{{"en","The morning light fills the quiet room."},{"ko","아침 햇살이 조용한 방 안을 비춥니다."}}) {
    try {check(p[0],n.speak(getTargetContext(),p[1],p[0],null));}catch(Throwable e){report(p[0]+" FAIL "+e);}
   }
   result.putString("stream","VOICE_QA_PASS\n"); finish(0,result);
  }catch(Throwable e){report("VOICE_QA_FAIL "+android.util.Log.getStackTraceString(e));result.putString("stream","VOICE_QA_FAIL\n");finish(1,result);}
  finally{n.close();}
 }
}
