package tw.listen.pocket;
import android.app.Instrumentation;
import android.os.Bundle;
public class Seed extends Instrumentation {
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){
  Narrator n=new Narrator(); Bundle b=new Bundle();
  try {
   String text="清晨的陽光穿過窗邊，我們慢慢讀完這一頁文字。";
   short[] pcm=n.speak(getTargetContext(),text,"zh","mei");
   if(pcm==null || pcm.length<24000)throw new AssertionError("seed audio");
   int flags=n.createClone(getTargetContext(),java.util.Arrays.copyOf(pcm,Math.min(pcm.length,480000)),text);
   if(!n.hasClone(getTargetContext()))throw new AssertionError("clone");
   b.putString("stream","SEED_PASS samples="+pcm.length+" flags="+flags+"\n");finish(0,b);
  }catch(Throwable e){b.putString("stream","SEED_FAIL "+android.util.Log.getStackTraceString(e));finish(1,b);}finally{n.close();}
 }
}
