package tw.listen.pocket;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;

final class Book {
    final String title;
    final long id;
    final String author, language;
    final String[] chapterTitles;
    final int[] chapterStarts;
    final ArrayList<String> parts;
    private static final int MAX_PARTS = 300000;
    private static final int OLD_MAGIC = 0x54455831, PAR_MAGIC = 0x54455832, MAGIC = 0x54455833;

    private Book(String title, long id, ArrayList<String> parts) {
        this(title,id,parts,"","",new String[0],new int[0]);
    }

    private Book(String title, long id, ArrayList<String> parts, String author, String language,
                 String[] chapterTitles, int[] chapterStarts) {
        this.author=author;
        this.language=language;
        this.chapterTitles=chapterTitles;
        this.chapterStarts=chapterStarts;
        this.title = title;
        this.id = id;
        this.parts = parts;
    }

    static Book read(Context c, IncomingBook source, java.util.List<ReadingService.Entry> history) throws IOException {
        String text=null, name;
        Imported imported=null;
        if (source.uri!=null) {
            Uri uri=source.uri;
            if (!"content".equals(uri.getScheme())) throw new IOException("請使用系統選檔器開啟書本");
            name=uri.getLastPathSegment();
            try (Cursor cur = c.getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cur!=null && cur.moveToFirst()) {
                    int col=cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (col>=0 && !cur.isNull(col) && !cur.getString(col).trim().isEmpty())
                        name=cur.getString(col);
                }
            } catch (IllegalArgumentException | UnsupportedOperationException ignored) {
                // Some providers allow opening a stream but do not expose metadata.
            }
            if (name==null || name.trim().isEmpty()) name="無題";
            name=name.substring(name.lastIndexOf('/')+1).trim();
            if (!name.contains(".")) {
                String mime=source.mime;
                if (mime==null || "application/octet-stream".equals(mime))
                    mime=c.getContentResolver().getType(uri);
                if ("text/plain".equals(mime)) name+=".txt";
                else if (IncomingBook.markdown(mime)) name+=".md";
                else if ("application/epub+zip".equals(mime)||"application/epub".equals(mime)) name+=".epub";
                else if ("application/pdf".equals(mime)||"application/x-pdf".equals(mime)) name+=".pdf";
            }
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                if (IncomingBook.document(name)) imported=readDocument(c,in,name);
                else text = BookText.read(in, name);
            }
        } else {
            if (source.body==null) throw new IOException("沒有可朗讀的文字");
            String suffix=IncomingBook.markdown(source.mime)?".md":".txt";
            try (InputStream in=new ByteArrayInputStream(source.body.getBytes(StandardCharsets.UTF_8))) {
                text=BookText.read(in,"分享文字"+suffix);
            }
            int end=text.indexOf('\n');
            String first=text.substring(0,end<0?text.length():end).trim().replace('/','／');
            if (first.codePointCount(0,first.length())>24) first=first.substring(0,first.offsetByCodePoints(0,24))+"…";
            name=(first.isEmpty()?"分享文字":first)+suffix;
        }
        ArrayList<String> parts = imported==null ? BookText.split(text) : imported.parts;
        if (parts.isEmpty()) throw new IOException("這個檔案沒有可朗讀的文字");
        if (parts.size() > MAX_PARTS) throw new IOException("段落太多，請分成較小的檔案");
        int start = name.lastIndexOf('/') + 1;
        int end = name.lastIndexOf('.');
        String title = name.substring(start, end > start ? end : name.length()).trim();
        if (title.length() > 180) title = title.substring(0, 180);
        if (imported!=null && !imported.title.isEmpty()) title=imported.title;
        if (title.isEmpty()) title = "無題";
        long id = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        // Reopening the same text through the picker should also resume. A revised
        // edition with the same name must keep a separate place in the history.
        for (ReadingService.Entry entry : history) {
            if (entry.count != parts.size() || !entry.title.equals(title)) continue;
            try {
                Book match = readFile(saved(c, entry.id), parts);
                if (match != null && match.id == entry.id) { id = match.id; break; }
            } catch (IOException ignored) { /* A damaged copy cannot be matched. */ }
        }
        Book book = imported==null ? new Book(title,id,parts) :
            new Book(title,id,parts,imported.author,imported.language,imported.titles,imported.starts);
        book.store(c);
        if (imported!=null && imported.cover!=null) {
            AtomicFile f=new AtomicFile(cover(c,id));
            FileOutputStream raw=f.startWrite();
            try {
                raw.write(imported.cover);
                f.finishWrite(raw);
            } catch (IOException | RuntimeException e) { f.failWrite(raw); throw e; }
        }
        return book;
    }

    static File cover(Context c, long id) {
        return new File(new File(c.getNoBackupFilesDir(),"books"),Long.toString(id)+".cover.png");
    }

    static void delete(Context c, long id) {
        removeFile(saved(c,id).getBaseFile());
        removeFile(cover(c,id));
        try {
            Book old=restore(c);
            if(old!=null && old.id==id)removeFile(legacy(c).getBaseFile());
        } catch(IOException ignored) { /* Preserve an unreadable legacy record. */ }
    }

    private static void removeFile(File f) {
        f.delete();
        new File(f.getPath()+".bak").delete();
        new File(f.getPath()+".new").delete();
    }

    static final class Imported {
        String title="", author="", language="";
        String[] titles=new String[0];
        int[] starts=new int[0];
        BookText.Parts parts=new BookText.Parts(64);
        byte[] cover;
    }

    // Basic text import also works in standalone Java builds.
    private static Imported readDocument(Context c, InputStream in, String name) throws IOException {
        try {
            Class<?> reader=Class.forName("tw.listen.pocket.BookDocument");
            return (Imported)reader.getDeclaredMethod("read",Context.class,InputStream.class,String.class)
                .invoke(null,c,in,name);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable cause=e.getCause();
            if (cause instanceof IOException) throw (IOException)cause;
            throw new IOException("無法解析書籍",cause);
        } catch (ReflectiveOperationException e) {
            throw new IOException("無法載入書籍解析器",e);
        }
    }

    private static AtomicFile saved(Context c, long id) {
        File dir = new File(c.getNoBackupFilesDir(), "books");
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory())
            throw new IllegalStateException("無法建立書籍資料夾");
        return new AtomicFile(new File(dir, Long.toString(id)));
    }

    private static AtomicFile legacy(Context c) {
        return new AtomicFile(new File(c.getNoBackupFilesDir(), "current-book"));
    }

    private void store(Context c) throws IOException {
        AtomicFile file = saved(c, id);
        FileOutputStream raw = file.startWrite();
        try {
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(raw));
            out.writeInt(MAGIC);
            out.writeLong(id);
            out.writeUTF(title);
            out.writeUTF(author);
            out.writeUTF(language);
            out.writeInt(chapterTitles.length);
            for (int i=0;i<chapterTitles.length;i++) {
                out.writeUTF(chapterTitles[i]);
                out.writeInt(chapterStarts[i]);
            }
            out.writeInt(parts.size());
            for (int i=0; i<parts.size(); i++) {
                out.writeBoolean(BookText.startsParagraph(parts, i));
                out.writeUTF(parts.get(i));
            }
            out.flush();
            file.finishWrite(raw);
        } catch (IOException | RuntimeException e) {
            file.failWrite(raw);
            throw e;
        }
    }

    static Book restore(Context c) throws IOException { return readFile(legacy(c)); }

    static Book restore(Context c, long id) throws IOException {
        Book book = readFile(saved(c, id));
        if (book != null) {
            if (book.id != id) throw new IOException("閱讀紀錄不完整");
            return book;
        }
        book = restore(c);
        if (book == null || book.id != id) return null;
        book.store(c);
        return book;
    }

    private static Book readFile(AtomicFile file) throws IOException {
        return readFile(file, null);
    }

    private static Book readFile(AtomicFile file, ArrayList<String> compare) throws IOException {
        if (!file.getBaseFile().exists() && !new File(file.getBaseFile() + ".bak").exists()) return null;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(file.openRead()))) {
            int magic = in.readInt();
            if (magic != MAGIC && magic != PAR_MAGIC && magic != OLD_MAGIC) throw new IOException("閱讀紀錄格式錯誤");
            long id = in.readLong();
            String title = in.readUTF();
            String author="", language="";
            String[] titles=new String[0];
            int[] starts=new int[0];
            if (magic==MAGIC) {
                author=in.readUTF(); language=in.readUTF();
                int n=in.readInt();
                if (n<0 || n>MAX_PARTS) throw new IOException("章節紀錄錯誤");
                titles=new String[n]; starts=new int[n];
                for (int i=0;i<n;i++) {
                    titles[i]=in.readUTF(); starts[i]=in.readInt();
                    if (starts[i]<0 || (i>0 && starts[i]<=starts[i-1])) throw new IOException("章節紀錄錯誤");
                }
            }
            int size = in.readInt();
            if (starts.length>0 && starts[starts.length-1]>=size) throw new IOException("章節紀錄錯誤");
            if (size < 1 || size > MAX_PARTS) throw new IOException("閱讀紀錄不完整");
            if (compare != null && compare.size() != size) return null;
            BookText.Parts parts = compare == null ? new BookText.Parts(size) : null;
            for (int i=0; i<size; i++) {
                boolean paragraph = magic != OLD_MAGIC ? in.readBoolean() : true;
                String part = in.readUTF();
                if (compare == null) parts.addPart(part, paragraph);
                else if (!part.equals(compare.get(i))) return null;
            }
            return new Book(title,id,compare == null ? parts : compare,author,language,titles,starts);
        }
    }
}
