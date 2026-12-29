package qa09b;
import android.app.Instrumentation;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import java.lang.reflect.*;
import java.security.MessageDigest;
import java.util.*;
public final class Probe extends Instrumentation {
 private void report(String s){Bundle b=new Bundle();b.putString("stream",s+"\n");sendStatus(0,b);}
 private Method method(Class<?> c,String n,Class<?>... p)throws Exception {
  Method m=c.getDeclaredMethod(n,p);m.setAccessible(true);return m;
 }
 private String hash(short[] pcm)throws Exception {
  MessageDigest d=MessageDigest.getInstance("SHA-256");
  for(short x:pcm){d.update((byte)x);d.update((byte)(x>>8));}
  return android.util.Base64.encodeToString(d.digest(),android.util.Base64.NO_WRAP);
 }
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){
  Bundle result=new Bundle(); Object narrator=null; Class<?> nc=null;
  try {
   Context ctx=getTargetContext();ClassLoader cl=ctx.getClassLoader();
   nc=cl.loadClass("tw.listen.pocket.Narrator");
   Constructor<?> nc0=nc.getDeclaredConstructor();nc0.setAccessible(true);narrator=nc0.newInstance();
   Method speak=method(nc,"speak",Context.class,String.class,String.class,String.class,boolean.class);
   Method old=method(nc,"speak",Context.class,String.class,String.class,String.class);
   if(!(Boolean)method(nc,"hasClone",Context.class).invoke(narrator,ctx))throw new AssertionError("clone");
   report("Existing clone preserved");
   String sentence="銀行的行長正在行走。這把吉他彈得真好聽，不是子彈。他還沒把書還給我。";
   for(String voice:new String[]{"mei","wei","mine"})for(boolean on:new boolean[]{false,true}){
    short[] pcm=(short[])speak.invoke(narrator,ctx,sentence,"zh",voice,on);
    if(pcm==null || pcm.length<2400)throw new AssertionError(voice+" "+on);
    long energy=0;for(short x:pcm)energy+=(long)x*x;
    if(energy==0)throw new AssertionError("silence");
    String digest=hash(pcm);
    if(!on) {
     String baseline=ctx.getSharedPreferences("qa09b-baseline",0).getString(voice,"");
     report("OLD_MATCH "+voice+" "+digest.equals(baseline));
     if(!digest.equals(baseline))throw new AssertionError("baseline mismatch "+voice);
    }
    report("PCM "+voice+" correction="+on+" samples="+pcm.length+" energy="+energy+" sha256="+digest);
   }
   for(String voice:new String[]{"mili-suqing","mili-linxi","mili-luchuan"}){
    short[] off=(short[])speak.invoke(narrator,ctx,"銀行的行長正在行走。","zh",voice,false);
    short[] on=(short[])speak.invoke(narrator,ctx,"銀行的行長正在行走。","zh",voice,true);
    if(off==null || on==null || off.length==0 || !Arrays.equals(off,on))throw new AssertionError("Mili changed "+voice);
    report("MILI_UNCHANGED "+voice+" samples="+off.length);
   }
   Class<?> book=cl.loadClass("tw.listen.pocket.Book");
   Constructor<?> bc=book.getDeclaredConstructor(String.class,long.class,ArrayList.class);bc.setAccessible(true);
   Object b=bc.newInstance("QA09B",123L,new ArrayList<String>(Arrays.asList(sentence,"他把空調的溫度調低，再回到書桌前，繼續調查事情的原委。")));
   Class<?> export=cl.loadClass("tw.listen.pocket.Mp3Export");
   Class<?> progress=cl.loadClass("tw.listen.pocket.Mp3Export$Progress");
   Object callback=Proxy.newProxyInstance(cl,new Class<?>[]{progress},(p,m,a)->m.getName().equals("cancelled")?Boolean.FALSE:null);
   Method run=method(export,"run",Context.class,Uri.class,book,String.class,String.class,boolean.class,progress);
   for(String voice:new String[]{"mei","wei","mine"})for(boolean on:new boolean[]{false,true}){
    String name=voice+"-"+(on?"on":"off")+"-"+System.currentTimeMillis();
    Uri uri=Uri.parse("content://tw.listen.pocket.qa09b.output/"+name);
    run.invoke(null,ctx,uri,b,"zh",voice,on,callback);
    long bytes=0;try(java.io.InputStream in=ctx.getContentResolver().openInputStream(uri)){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)bytes+=n;}
    if(bytes<1024)throw new AssertionError("short MP3 "+name);
    report("MP3 "+name+" bytes="+bytes);
   }
   result.putString("stream","QA09B_PASS\n");finish(0,result);
  }catch(Throwable e){report(android.util.Log.getStackTraceString(e));result.putString("stream","QA09B_FAIL\n");finish(1,result);}
  finally{if(narrator!=null)try{method(nc,"close").invoke(narrator);}catch(Throwable ignored){}}
 }
}
