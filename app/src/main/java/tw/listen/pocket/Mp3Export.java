package tw.listen.pocket;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import de.sciss.jump3r.mp3.*;
import de.sciss.jump3r.mpg.*;

/** Streaming mono MP3 encoder. All methods run on the export worker. */
final class Mp3Export {
    interface Progress {
        boolean cancelled();
        void update(int completed, int total);
    }

    // The low-level API avoids javax.sound.sampled, which Android does not provide.
    private static final class Encoder implements Closeable {
        final Lame lame=new Lame();
        final LameGlobalFlags flags;
        final byte[] output=new byte[16384];
        final int[] samples=new int[4096];
        boolean open;
        Encoder() throws IOException {
            GainAnalysis ga=new GainAnalysis(); BitStream bs=new BitStream();
            Presets presets=new Presets(); QuantizePVT qp=new QuantizePVT();
            Quantize q=new Quantize(); VBRTag vbr=new VBRTag(); Version version=new Version();
            ID3Tag id3=new ID3Tag(); Reservoir reservoir=new Reservoir(); Takehiro take=new Takehiro();
            Parse parse=new Parse(); GetAudio audio=new GetAudio();
            MPGLib mpg=new MPGLib(); Interface decoder=new Interface(); Common common=new Common();
            lame.setModules(ga,bs,presets,qp,q,vbr,version,id3,mpg);
            bs.setModules(ga,mpg,version,vbr); id3.setModules(bs,version); presets.setModules(lame);
            q.setModules(bs,reservoir,qp,take); qp.setModules(take,reservoir,lame.enc.psy);
            reservoir.setModules(bs); take.setModules(qp); vbr.setModules(lame,bs,version);
            audio.setModules(parse,mpg); parse.setModules(version,id3,presets);
            mpg.setModules(decoder,common); decoder.setModules(vbr,common);
            flags=lame.lame_init();
            flags.num_channels=1; flags.in_samplerate=24000; flags.out_samplerate=24000;
            flags.mode=MPEGMode.MONO; flags.brate=64; flags.quality=5;
            flags.write_id3tag_automatic=false; flags.bWriteVbrTag=false; flags.findReplayGain=false;
            if (lame.lame_init_params(flags)<0) throw new IOException("MP3 encoder initialization failed");
            open=true;
        }
        void write(short[] pcm, OutputStream out) throws IOException {
            for (int offset=0;offset<pcm.length;) {
                int count=Math.min(samples.length,pcm.length-offset);
                for (int i=0;i<count;i++) samples[i]=pcm[offset+i]<<16;
                int n=lame.lame_encode_buffer_int(flags,samples,samples,count,output,0,output.length);
                if (n<0) throw new IOException("MP3 encoding failed");
                out.write(output,0,n); offset+=count;
            }
        }
        void finish(OutputStream out) throws IOException {
            int n=lame.lame_encode_flush(flags,output,0,output.length);
            if (n<0) throw new IOException("MP3 flush failed");
            out.write(output,0,n);
        }
        @Override public void close() { if (open) { open=false; lame.lame_close(flags); } }
    }

    static void run(Context context, Uri destination, Book book, String language, String voice, Progress progress) throws IOException {
        run(context,destination,book,language,voice,false,progress);
    }
    static void run(Context context, Uri destination, Book book, String language, String voice, boolean correction, Progress progress) throws IOException {
        if (destination==null || !"content".equals(destination.getScheme())) throw new IOException("Invalid destination");
        // Never truncate an existing nonempty document. Some providers do not expose a size.
        try (InputStream in=context.getContentResolver().openInputStream(destination)) {
            if (in==null || in.read()!=-1) throw new IOException("Destination must be empty");
        }
        if (progress.cancelled()) throw new InterruptedIOException("Cancelled");
        boolean touched=false;
        Narrator narrator=new Narrator();
        try {
            try (Encoder encoder=new Encoder()) {
                OutputStream stream=context.getContentResolver().openOutputStream(destination,"wt");
                if (stream==null) throw new IOException("Cannot open destination");
                touched=true;
                try (OutputStream out=new BufferedOutputStream(stream,32768)) {
                    int total=book.parts.size();
                    for (int i=0;i<total;i++) {
                        if (progress.cancelled()) throw new InterruptedIOException("Cancelled");
                        short[] pcm=narrator.speak(context,book.parts.get(i),language,voice,correction);
                        if (pcm==null || pcm.length==0) throw new IOException("Speech synthesis failed");
                        if (progress.cancelled()) throw new InterruptedIOException("Cancelled");
                        encoder.write(pcm,out);
                        progress.update(i+1,total);
                    }
                    if (progress.cancelled()) throw new InterruptedIOException("Cancelled");
                    encoder.finish(out);
                }
            }
        } catch (IOException | RuntimeException | LinkageError | OutOfMemoryError e) {
            if (touched) {
                // The document was empty before this job. Do not delete provider documents.
                try (OutputStream ignored=context.getContentResolver().openOutputStream(destination,"wt")) { }
                catch (Exception cleanup) { e.addSuppressed(cleanup); }
            }
            throw e;
        } finally { narrator.close(); }
    }
    static void clearCompletedDestination(Context context, Uri destination) {
        // Called only after run successfully wrote to a document verified empty on entry.
        try (OutputStream ignored=context.getContentResolver().openOutputStream(destination,"wt")) { }
        catch (Exception e) { android.util.Log.w("PocketReader","Could not clear cancelled export",e); }
    }
    private Mp3Export() { }
}
