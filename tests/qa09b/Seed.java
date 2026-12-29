package qa09b;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.lang.reflect.*;
import java.util.*;
public final class Seed extends Instrumentation {
 private Method method(Class<?> c,String n,Class<?>... p)throws Exception{
  Method m=c.getDeclaredMethod(n,p);m.setAccessible(true);return m;
 }
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){
  Bundle b=new Bundle();Object n=null;Class<?> nc=null;
  try{
   Context ctx=getTargetContext();ClassLoader cl=ctx.getClassLoader();
   nc=cl.loadClass("tw.listen.pocket.Narrator");
   Constructor<?> ctor=nc.getDeclaredConstructor();ctor.setAccessible(true);n=ctor.newInstance();
   String prompt="清晨的陽光穿過窗邊，我們慢慢讀完這一頁文字。";
   short[] pcm=(short[])method(nc,"speak",Context.class,String.class,String.class,String.class).invoke(n,ctx,prompt,"zh","mei");
   if(pcm==null || pcm.length<24000)throw new AssertionError("reference");
   method(nc,"createClone",Context.class,short[].class,String.class).invoke(n,ctx,Arrays.copyOf(pcm,Math.min(pcm.length,480000)),prompt);
   Class<?> ic=cl.loadClass("tw.listen.pocket.IncomingBook");
   Constructor<?> ix=ic.getDeclaredConstructor(android.net.Uri.class,String.class,String.class);ix.setAccessible(true);
   Object incoming=ix.newInstance(null,"銀行的行長正在行走。\n他還沒把書還給我。\n這把吉他彈得真好聽，不是子彈。","text/plain");
   Class<?> book=cl.loadClass("tw.listen.pocket.Book");
   Object obj=method(book,"read",Context.class,ic,List.class).invoke(null,ctx,incoming,new ArrayList<>());
   Field id=book.getDeclaredField("id");id.setAccessible(true);long value=id.getLong(obj);
   ctx.getSharedPreferences("page",0).edit().putLong("id",value).putInt("part",1).putString("voice:zh","mine").commit();
   b.putString("stream","SEED_PASS id="+value+"\n");finish(0,b);
  }catch(Throwable e){b.putString("stream","SEED_FAIL "+android.util.Log.getStackTraceString(e));finish(1,b);}
  finally{if(n!=null)try{method(nc,"close").invoke(n);}catch(Throwable ignored){}}
 }
}
