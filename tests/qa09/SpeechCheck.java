package tw.listen.pocket;
import android.app.Instrumentation;
import android.os.Bundle;
import java.util.Arrays;
import java.util.Locale;
public class SpeechCheck extends Instrumentation {
 void report(String s){Bundle b=new Bundle();b.putString("stream",s+"\n");sendStatus(0,b);}
 void check(String id,short[] a){
  if(a==null || a.length<2400)throw new AssertionError(id+" empty");
  double sum=0;int peak=0,active=0;
  for(short x:a){sum+=(double)x*x;peak=Math.max(peak,Math.abs((int)x));if(Math.abs((int)x)>100)active++;}
  double rms=Math.sqrt(sum/a.length);
  report(String.format(Locale.US,"%s samples=%d rms=%.1f peak=%d active=%d",id,a.length,rms,peak,active));
  if(rms<20 || active<100)throw new AssertionError(id+" silent");
 }
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){Narrator n=new Narrator();Bundle b=new Bundle();try{
  String s="銀行旁邊的行人正在慢慢前進。這是一段聲線比較測試。";
  short[][] audio=new short[3][];String[] ids={"mili-suqing","mili-linxi","mili-luchuan"};
  for(int i=0;i<3;i++){audio[i]=n.speak(getTargetContext(),s,"zh",ids[i]);check(ids[i],audio[i]);
   for(int j=0;j<i;j++)if(Arrays.equals(audio[i],audio[j]))throw new AssertionError("identical voices");}
  check("neu-mei",n.speak(getTargetContext(),s,"zh","mei"));
  check("mine",n.speak(getTargetContext(),s,"zh","mine"));
  b.putString("stream","SPEECH_QA_PASS\n");finish(0,b);
 }catch(Throwable e){b.putString("stream","SPEECH_QA_FAIL "+android.util.Log.getStackTraceString(e));finish(1,b);}finally{n.close();}}
}
