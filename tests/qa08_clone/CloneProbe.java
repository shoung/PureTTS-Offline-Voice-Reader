package qa08;

import android.app.Instrumentation;
import android.os.Bundle;
import java.lang.reflect.*;
import java.util.Arrays;

public final class CloneProbe extends Instrumentation {
    private void report(String s) {
        Bundle b=new Bundle();
        b.putString("stream",s+"\n");
        sendStatus(0,b);
    }
    private Method method(Class<?> c,String name,Class<?>... types) throws Exception {
        Method m=c.getDeclaredMethod(name,types);
        m.setAccessible(true);
        return m;
    }
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        Object n=null;
        Class<?> c=null;
        try {
            android.content.Context ctx=getTargetContext();
            c=ctx.getClassLoader().loadClass("tw.listen.pocket.Narrator");
            Constructor<?> ctor=c.getDeclaredConstructor(); ctor.setAccessible(true); n=ctor.newInstance();
            Method speak=method(c,"speak",android.content.Context.class,String.class,String.class,String.class);
            String prompt="清晨的陽光穿過窗邊，我們慢慢讀完這一頁文字。";
            short[] seed=(short[])speak.invoke(n,ctx,prompt,"zh","mei");
            if(seed==null || seed.length<24000)throw new AssertionError("short reference");
            int flags=(Integer)method(c,"createClone",android.content.Context.class,short[].class,String.class)
                .invoke(n,ctx,Arrays.copyOf(seed,Math.min(seed.length,480000)),prompt);
            if(!(Boolean)method(c,"hasClone",android.content.Context.class).invoke(n,ctx))
                throw new AssertionError("clone missing");
            short[] mine=(short[])speak.invoke(n,ctx,"山間的風輕輕吹過。","zh","mine");
            if(mine==null || mine.length<2400)throw new AssertionError("short clone audio");
            report("CLONE_PASS reference="+seed.length+" output="+mine.length+" flags="+flags);
            result.putString("stream","CLONE_PASS\n");
            finish(0,result);
        } catch(Throwable e) {
            report(android.util.Log.getStackTraceString(e));
            result.putString("stream","CLONE_FAIL\n"); finish(1,result);
        } finally {
            if(n!=null && c!=null)try { method(c,"close").invoke(n); } catch(Exception ignored) {}
        }
    }
}
