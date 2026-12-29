package tw.listen.pocket;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;

/** A provider file, or a single text share. Never dereference a local path or URL. */
final class IncomingBook {
    final Uri uri;
    final String body, mime;

    IncomingBook(Uri uri, String body, String mime) {
        this.uri=uri;
        this.body=body;
        this.mime=mime;
    }
    static Uri from(Intent intent) {
        if (intent==null) return null;
        boolean send=Intent.ACTION_SEND.equals(intent.getAction());
        if (!send && !Intent.ACTION_VIEW.equals(intent.getAction())) return null;
        Uri file=null;
        if (send && intent.hasExtra(Intent.EXTRA_STREAM)) {
            Object stream=intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (!(stream instanceof Uri)) return null;
            file=(Uri)stream;
        }
        if (file==null) file=intent.getData();
        ClipData clip=intent.getClipData();
        if (file==null && clip!=null && clip.getItemCount()==1)
            file=clip.getItemAt(0).getUri();
        if (file==null || !"content".equals(file.getScheme()) ||
            file.getAuthority()==null || file.getAuthority().isEmpty()) return null;
        return file;
    }
    static String text(Intent intent) {
        if (intent==null || !Intent.ACTION_SEND.equals(intent.getAction()) ||
                intent.hasExtra(Intent.EXTRA_STREAM) || intent.getData()!=null) return null;
        String type=intent.getType();
        if (!"text/plain".equals(type) && !markdown(type)) return null;
        CharSequence value=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        ClipData clip=intent.getClipData();
        if (clip!=null) {
            if (clip.getItemCount()!=1 || clip.getItemAt(0).getUri()!=null) return null;
            if (value==null) value=clip.getItemAt(0).getText();
        }
        if (value==null || value.length()>8*1024*1024) return null;
        String body=value.toString().trim();
        return body.isEmpty()?null:body;
    }
    static boolean document(String name) {
        if (name==null) return false;
        String lower=name.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".epub") || lower.endsWith(".pdf");
    }
    static boolean markdown(String mime) {
        return "text/markdown".equals(mime) || "text/x-markdown".equals(mime)
            || "text/md".equals(mime) || "application/markdown".equals(mime)
            || "application/x-markdown".equals(mime);
    }
}
