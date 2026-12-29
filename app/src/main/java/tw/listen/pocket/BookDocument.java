package tw.listen.pocket;

import android.content.Context;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class BookDocument {
    private BookDocument() {}
    static Book.Imported read(Context c, InputStream in, String name) throws IOException {
        if (in==null) throw new IOException("無法讀取檔案");
        if (name.toLowerCase(Locale.ROOT).endsWith(".epub")) return EpubReader.read(in);
        return PdfReader.read(c,in);
    }

    static final class Limited extends FilterInputStream {
        private final long limit;
        private long count;
        Limited(InputStream in,long limit) { super(in); this.limit=limit; }
        private void add(int n) throws IOException {
            if (n>0 && (count+=n)>limit) throw new IOException("檔案超過大小限制");
        }
        @Override public int read() throws IOException { int v=in.read(); if(v>=0)add(1); return v; }
        @Override public int read(byte[] b,int off,int len) throws IOException {
            int n=in.read(b,off,len); add(n); return n;
        }
        @Override public long skip(long n) throws IOException {
            long total=0; byte[] b=new byte[8192];
            while(total<n) { int r=read(b,0,(int)Math.min(b.length,n-total)); if(r<=0)break; total+=r; }
            return total;
        }
    }

    static String shortText(String s,int max) {
        if(s==null)return "";
        s=s.replace('\u0000',' ').trim().replaceAll("\\s+"," ");
        return s.length()>max?s.substring(0,max):s;
    }

    static String language(String s) {
        if(s==null || s.trim().isEmpty()) return "";
        try {
            String tag=new Locale.Builder().setLanguageTag(s.trim().replace('_','-')).build().toLanguageTag();
            return "und".equals(tag)?"":tag;
        } catch (RuntimeException e) { return ""; }
    }

    static final class Chapters {
        final Book.Imported book=new Book.Imported();
        final ArrayList<String> titles=new ArrayList<>();
        final ArrayList<Integer> starts=new ArrayList<>();
        int chars;
        void add(String title,String text) throws IOException {
            if(text==null || text.trim().isEmpty())return;
            if(text.length()>8*1024*1024-chars)throw new IOException("文字超過大小限制");
            chars+=text.length();
            ArrayList<String> split=BookText.split(text);
            if(split.isEmpty())return;
            if(book.parts.size()+split.size()>300000 || titles.size()>=300000)
                throw new IOException("段落太多，請分成較小的檔案");
            starts.add(book.parts.size());
            titles.add(shortText(title,180).isEmpty()?"第 "+titles.size()+" 章":shortText(title,180));
            for(int i=0;i<split.size();i++)
                book.parts.addPart(split.get(i),i==0 || BookText.startsParagraph(split,i));
        }
        Book.Imported finish() {
            book.titles=titles.toArray(new String[0]);
            book.starts=new int[starts.size()];
            for(int i=0;i<starts.size();i++)book.starts[i]=starts.get(i);
            return book;
        }
    }
}
