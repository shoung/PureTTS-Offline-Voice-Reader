package qa09b;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.lang.reflect.*;
import java.security.MessageDigest;
public final class Baseline extends Instrumentation {
 static final String TEXT="銀行的行長正在行走。這把吉他彈得真好聽，不是子彈。他還沒把書還給我。";
 static String hash(short[] pcm)throws Exception{
  MessageDigest d=MessageDigest.getInstance("SHA-256");
  for(short x:pcm){d.update((byte)x);d.update((byte)(x>>8));}
  return android.util.Base64.encodeToString(d.digest(),android.util.Base64.NO_WRAP);
 }
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){
  Bundle b=new Bundle();Object n=null;Class<?> c=null;
  try{
   Context ctx=getTargetContext();c=ctx.getClassLoader().loadClass("tw.listen.pocket.Narrator");
   Constructor<?> ctor=c.getDeclaredConstructor();ctor.setAccessible(true);n=ctor.newInstance();
   Method m=c.getDeclaredMethod("speak",Context.class,String.class,String.class,String.class);m.setAccessible(true);
   for(String voice:new String[]{"mei","wei","mine"}){
    short[] pcm=(short[])m.invoke(n,ctx,TEXT,"zh",voice);
    if(pcm==null || pcm.length<2400)throw new AssertionError(voice);
    String hash=hash(pcm);
    ctx.getSharedPreferences("qa09b-baseline",0).edit().putString(voice,hash).commit();
    Bundle s=new Bundle();s.putString("stream","OLD "+voice+" "+pcm.length+" "+hash+"\n");sendStatus(0,s);
   }
   b.putString("stream","BASELINE_PASS\n");finish(0,b);
  }catch(Throwable e){b.putString("stream","BASELINE_FAIL "+android.util.Log.getStackTraceString(e));finish(1,b);}
  finally{if(n!=null && c!=null)try{Method m=c.getDeclaredMethod("close");m.setAccessible(true);m.invoke(n);}catch(Throwable ignored){}}
 }
}
