package tw.listen.pocket;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.Arrays;
import java.util.function.BiConsumer;

/** In-memory mono voice capture and playback. All callbacks run on the main thread. */
final class VoiceRecorder {
    private static final int RATE=24000, SECONDS=12;
    private final Handler main=new Handler(Looper.getMainLooper());
    private long generation;
    private boolean stopping;
    private AudioRecord recorder;
    private AudioTrack player;

    VoiceRecorder() {}

    synchronized void start(BiConsumer<short[],String> done) {
        cancelLocked();
        final long token=generation;
        stopping=false;
        new Thread(()->capture(token,done),"voice-capture").start();
    }

    synchronized void stop() {
        stopping=true;
        if(recorder!=null) {
            try { recorder.stop(); } catch(RuntimeException ignored) {}
        }
    }

    synchronized void play(short[] pcm,Runnable done) {
        cancelLocked();
        final long token=generation;
        // The caller may reuse its buffer while playback is running.
        final short[] data=pcm==null?null:Arrays.copyOf(pcm,pcm.length);
        new Thread(()->playback(token,data,done),"voice-playback").start();
    }

    synchronized void close() { cancelLocked(); }

    private void cancelLocked() {
        generation++;
        stopping=true;
        if(recorder!=null) {
            try { recorder.stop(); } catch(RuntimeException ignored) {}
            try { recorder.release(); } catch(RuntimeException ignored) {}
            recorder=null;
        }
        if(player!=null) {
            try { player.pause(); } catch(RuntimeException ignored) {}
            try { player.flush(); } catch(RuntimeException ignored) {}
            try { player.release(); } catch(RuntimeException ignored) {}
            player=null;
        }
    }

    private synchronized boolean active(long token) { return generation==token; }
    private synchronized boolean ending(long token) { return generation!=token || stopping; }
    private void deliver(long token,BiConsumer<short[],String> done,short[] data,String error) {
        if(done==null)return;
        main.post(()->{ if(active(token))done.accept(data,error); });
    }

    private void capture(long token,BiConsumer<short[],String> done) {
        AudioRecord local=null;
        int rate=0;
        short[] samples=null;
        int used=0;
        String error="無法啟動麥克風，請確認錄音權限與裝置設定";
        try {
            for(int candidate:new int[]{RATE,48000,44100}) {
                if(ending(token))break;
                int min=AudioRecord.getMinBufferSize(candidate,AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
                if(min<=0)continue;
                AudioRecord attempt=null;
                try {
                    attempt=new AudioRecord(MediaRecorder.AudioSource.MIC,candidate,
                        AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,4096));
                    if(attempt.getState()!=AudioRecord.STATE_INITIALIZED) { attempt.release(); continue; }
                    synchronized(this) {
                        if(ending(token)) { attempt.release();deliver(token,done,null,"錄音太短，請重新錄製");return; }
                        recorder=attempt;
                        local=attempt;
                        local.startRecording();
                        if(local.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)
                            throw new IllegalStateException();
                    }
                    rate=candidate;
                    break;
                } catch(SecurityException e) { throw e; }
                  catch(RuntimeException e) {
                    synchronized(this) {
                        if(recorder==attempt)recorder=null;
                        if(attempt!=null)try { attempt.release(); } catch(RuntimeException ignored) {}
                    }
                    local=null;
                }
            }
            if(local==null || rate==0) {
                deliver(token,done,null,error);
                return;
            }
            samples=new short[rate*SECONDS];
            boolean interrupted=false;
            while(used<samples.length && !ending(token)) {
                int n=local.read(samples,used,Math.min(2048,samples.length-used));
                if(n>0)used+=n;
                else if(ending(token))break;
                else if(n<0) { interrupted=true; break; }
            }
            if(!active(token))return;
            if(interrupted) {
                deliver(token,done,null,"錄音中斷，請重新錄製");
                return;
            }
            short[] pcm=resample(samples,used,rate);
            error=quality(pcm);
            deliver(token,done,error.isEmpty()?pcm:null,error);
        } catch(SecurityException e) {
            deliver(token,done,null,"沒有麥克風權限，請允許錄音");
        } catch(RuntimeException e) {
            if(active(token))deliver(token,done,null,"錄音失敗，請確認麥克風可用");
        } finally {
            synchronized(this) {
                if(local!=null && recorder==local) {
                    recorder=null;
                    try { local.stop(); } catch(RuntimeException ignored) {}
                    try { local.release(); } catch(RuntimeException ignored) {}
                }
            }
        }
    }

    private static short[] resample(short[] src,int n,int rate) {
        if(rate==RATE)return Arrays.copyOf(src,n);
        int size=(int)((long)n*RATE/rate);
        short[] out=new short[size];
        for(int i=0;i<size;i++) {
            double from=(double)i*rate/RATE;
            double to=(double)(i+1)*rate/RATE;
            int first=(int)from, last=Math.min(n-1,(int)Math.ceil(to)-1);
            double sum=0, weight=0;
            for(int j=first;j<=last;j++) {
                double w=Math.min(to,j+1.0)-Math.max(from,j);
                sum+=src[j]*w; weight+=w;
            }
            out[i]=(short)Math.round(sum/weight);
        }
        return out;
    }

    private static String quality(short[] pcm) {
        if(pcm.length<RATE) return "錄音太短，請至少錄製一秒";
        double sum=0;
        int clipped=0;
        for(short sample:pcm) {
            sum+=(double)sample*sample;
            if(Math.abs((int)sample)>=32700)clipped++;
        }
        if(Math.sqrt(sum/pcm.length)<120) return "錄音音量太低或沒有聲音，請靠近麥克風重錄";
        if((double)clipped/pcm.length>0.05) return "錄音爆音嚴重，請離麥克風遠一些重錄";
        return "";
    }

    private void playback(long token,short[] pcm,Runnable done) {
        AudioTrack local=null;
        boolean published=false;
        try {
            if(pcm==null || pcm.length==0 || !active(token))return;
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)return;
            local=new AudioTrack(AudioManager.STREAM_MUSIC,RATE,AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,Math.max(min,4096),AudioTrack.MODE_STREAM);
            if(local.getState()!=AudioTrack.STATE_INITIALIZED)return;
            synchronized(this) {
                if(!active(token))return;
                player=local;
                published=true;
                local.play();
            }
            int pos=0;
            while(pos<pcm.length && active(token)) {
                int n=local.write(pcm,pos,Math.min(2048,pcm.length-pos));
                if(n<=0)break;
                pos+=n;
            }
            long deadline=SystemClock.elapsedRealtime()+((long)pos*1000/RATE)+2000;
            while(active(token) && (local.getPlaybackHeadPosition() & 0xffffffffL)<pos &&
                SystemClock.elapsedRealtime()<deadline) SystemClock.sleep(20);
        } catch(RuntimeException ignored) {
            // Completion is also delivered when the output device fails.
        } finally {
            synchronized(this) {
                if(local!=null) {
                    if(player==local) {
                        player=null;
                        try { local.stop(); } catch(RuntimeException ignored) {}
                        try { local.release(); } catch(RuntimeException ignored) {}
                    } else if(!published) {
                        // A track created before publication still needs releasing.
                        try { local.release(); } catch(RuntimeException ignored) {}
                    }
                }
            }
            if(done!=null)main.post(()->{ if(active(token))done.run(); });
        }
    }
}
