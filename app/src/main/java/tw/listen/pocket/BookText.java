package tw.listen.pocket;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;

/** Offline TXT and Markdown import and speech segmentation. */
public final class BookText {
    private BookText() {}
    private static final int FILE = 16 * 1024 * 1024;
    private static final int TEXT = 8 * 1024 * 1024;

    public static String read(InputStream in, String displayName) throws IOException {
        if (in == null) throw new IOException("無法讀取檔案");
        String name = displayName == null ? "" : displayName.toLowerCase(Locale.ROOT);
        if (!name.endsWith(".txt") && !name.endsWith(".md")) throw new IOException("請選擇 TXT、MD、EPUB 或 PDF 檔案");
        byte[] bytes = bounded(in, FILE);
        String text = normalize(decode(bytes));
        return name.endsWith(".md") ? markdown(text) : text;
    }

    private static byte[] bounded(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            if (n == 0) continue;
            if (out.size() > limit - n) throw new IOException("檔案超過大小限制");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static String decode(byte[] b) throws IOException {
        if (b.length >= 3 && (b[0]&255)==239 && (b[1]&255)==187 && (b[2]&255)==191)
            return new String(b, 3, b.length-3, StandardCharsets.UTF_8);
        if (b.length >= 2 && (b[0]&255)==255 && (b[1]&255)==254)
            return new String(b, 2, b.length-2, StandardCharsets.UTF_16LE);
        if (b.length >= 2 && (b[0]&255)==254 && (b[1]&255)==255)
            return new String(b, 2, b.length-2, StandardCharsets.UTF_16BE);
        String utf = strict(b, "UTF-8");
        if (utf != null) return utf;
        String big = strict(b, "Big5"), gb = strict(b, "GB18030");
        if (big == null) big = strict(b, "windows-950");
        if (big == null && gb == null) return new String(b, StandardCharsets.UTF_8);
        if (big == null) return gb;
        if (gb == null) return big;
        return chineseScore(big) >= chineseScore(gb) ? big : gb;
    }
    private static String strict(byte[] b, String charset) {
        try {
            return Charset.forName(charset).newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();
        } catch (Exception e) { return null; }
    }
    private static int chineseScore(String s) {
        // Common characters help distinguish overlapping Big5 and GB byte sequences.
        String common = "的一是在不了有和人這这中大為为上個个國国我以要他時时來来用們们生到作地於于出就分對对成會会可主發发年動动同工也能下過过子說说產产種种面而方後后多定行學学法所民得經经之頭头進进著着等部度家電电视力裡里如水化高自二理起小物現现實实加量都兩两體体制機机當当使點点從从業业本去把性好應应開开它合還还因由其些然前外天政四日那社義义事平形相全表間间樣样與与關关各重新線线內内數数正心反你明看原又麼么利比或但質质氣气第向道命此變变條条只沒没結结解問问意建月公無无軍军很情者最立代想已通並并提直題题程展五果料象員员位入常文總总次品式活設设及管特件長长求老安世界書书聽听讀读";
        int n = 0;
        for (int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            if (common.indexOf(c)>=0) n+=3;
            else if (c>=0x4e00 && c<=0x9fff) n++;
            else if (c==0xfffd || (c>=0xe000 && c<=0xf8ff)) n-=5;
        }
        return n;
    }

    private static String normalize(String s) throws IOException {
        s = s.replace("\r\n", "\n").replace('\r','\n').replace("\u0000", "");
        if (s.length() > TEXT) throw new IOException("文字超過大小限制");
        return s.trim();
    }

    private static String markdown(String text) {
        int first = 0;
        if (text.startsWith("---\n")) {
            int p=4;
            for (int i=0; i<200 && p<text.length(); i++) {
                int end=text.indexOf('\n',p);
                if (end<0) end=text.length();
                String t=text.substring(p,end).trim();
                if (t.equals("---") || t.equals("...")) { first=Math.min(end+1,text.length()); break; }
                p=end+1;
            }
        }
        StringBuilder out=new StringBuilder();
        char fence=0;
        int fenceSize=0;
        for (int p=first; p<text.length();) {
            int end=text.indexOf('\n',p);
            if (end<0) end=text.length();
            String line=text.substring(p,end).trim();
            p=end+1;
            int run=0;
            char marker=line.isEmpty()?0:line.charAt(0);
            if (marker=='\u0060' || marker=='~') {
                while (run<line.length() && line.charAt(run)==marker) run++;
            }
            if (fence!=0) {
                if (marker==fence && run>=fenceSize && line.substring(run).trim().isEmpty()) fence=0;
                continue;
            }
            if (run>=3) { fence=marker; fenceSize=run; continue; }
            int quote=0;
            while (quote<line.length() && (line.charAt(quote)=='>' || Character.isWhitespace(line.charAt(quote)))) quote++;
            if (quote>0) line=line.substring(quote).trim();
            if (line.isEmpty()) continue;
            if (separator(line)) continue;
            // Link reference definitions have no spoken content.
            int ref=line.indexOf("]:");
            if (line.startsWith("[") && ref>0 && ref<256) continue;
            int n=0;
            while (n<line.length() && line.charAt(n)=='#') n++;
            if (n>0 && n<=6 && n<line.length() && Character.isWhitespace(line.charAt(n))) {
                line=line.substring(n).trim();
                int tail=line.length();
                while (tail>0 && line.charAt(tail-1)=='#') tail--;
                if (tail<line.length() && tail>0 && Character.isWhitespace(line.charAt(tail-1)))
                    line=line.substring(0,tail).trim();
            } else {
                int digitEnd=0;
                while (digitEnd<line.length() && line.charAt(digitEnd)>='0' && line.charAt(digitEnd)<='9') digitEnd++;
                if (digitEnd>0 && digitEnd<line.length() && (line.charAt(digitEnd)=='.' || line.charAt(digitEnd)==')') &&
                    digitEnd+1<line.length() && Character.isWhitespace(line.charAt(digitEnd+1))) {
                    line=line.substring(digitEnd+1).trim();
                } else if (line.length()>1 && (line.charAt(0)=='-' || line.charAt(0)=='*' || line.charAt(0)=='+') &&
                    Character.isWhitespace(line.charAt(1))) {
                    line=line.substring(1).trim();
                }
                if (line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] "))
                    line=line.substring(4).trim();
            }
            String readable=inline(line).trim();
            if (hasSpeech(readable)) out.append(readable).append('\n');
        }
        return out.toString().trim();
    }
    private static boolean separator(String s) {
        char c=s.charAt(0);
        if (c!='-' && c!='*' && c!='_' && c!='=') return false;
        int n=0;
        for (int i=0;i<s.length();i++) {
            char x=s.charAt(i);
            if (x==c) n++;
            else if (!Character.isWhitespace(x)) return false;
        }
        return n>=3;
    }
    // Limit delimiter lookahead so malformed input remains linear in practice.
    private static int nearby(String s, char c, int start, int max) {
        int end=Math.min(s.length(),start+max);
        for (int i=start;i<end;i++) if (s.charAt(i)==c) return i;
        return -1;
    }
    private static String inline(String s) {
        StringBuilder out=new StringBuilder();
        // Remember closing positions. Looking only ahead leaves the last marker
        // of a single-emphasis span in the text sent to the speech engine.
        int star=-1, underscore=-1, tilde=-1;
        int i=0;
        while (i<s.length()) {
            char c=s.charAt(i);
            boolean url=s.regionMatches(true,i,"https://",0,8) || s.regionMatches(true,i,"http://",0,7) ||
                s.regionMatches(true,i,"www.",0,4);
            if (url) {
                while (i<s.length() && !Character.isWhitespace(s.charAt(i)) &&
                    "，。！？、；：」』）<>".indexOf(s.charAt(i))<0) i++;
                continue;
            }
            if (c=='[' || (c=='!' && i+1<s.length() && s.charAt(i+1)=='[')) {
                boolean image=c=='!';
                int label=i+(image?2:1), close=nearby(s,']',label,2048);
                if (close>=0 && close+1<s.length()) {
                    char next=s.charAt(close+1);
                    if (next=='(' || next=='[') {
                        int dest=nearby(s,next=='('?')':']',close+2,4096);
                        if (dest>=0) {
                            if (!image) out.append(s, label, close);
                            i=dest+1; continue;
                        }
                    }
                }
            }
            if (c=='<') {
                int close=nearby(s,'>',i+1,2048);
                if (close>=0) {
                    String tag=s.substring(i+1,close).trim().toLowerCase(Locale.ROOT);
                    if (tag.equals("br") || tag.equals("br/") || tag.equals("/p") || tag.equals("/div"))
                        out.append(' ');
                    if (!tag.isEmpty() && (Character.isLetter(tag.charAt(0)) || tag.charAt(0)=='/' ||
                        tag.charAt(0)=='!' || tag.startsWith("http://") || tag.startsWith("https://"))) {
                        i=close+1; continue;
                    }
                }
            }
            if (c=='&') {
                int close=nearby(s,';',i+1,16);
                if (close>=0) {
                    String value=entity(s.substring(i+1,close));
                    if (value!=null) { out.append(value); i=close+1; continue; }
                }
            }
            if (c=='\u0060' || c=='*' || c=='~' || c=='_') {
                // Preserve underscores within words and isolated arithmetic symbols.
                boolean wordInside=c=='_' && i>0 && i+1<s.length() &&
                    Character.isLetterOrDigit(s.charAt(i-1)) && Character.isLetterOrDigit(s.charAt(i+1));
                if (!wordInside) {
                    int pair=c=='*'?star:c=='_'?underscore:tilde;
                    if (c=='\u0060' || i==pair) { i++; continue; }
                    int close=nearby(s,c,i+1,512);
                    if (close>=0 || (i>0 && s.charAt(i-1)==c)) {
                        if (c=='*') star=close;
                        else if (c=='_') underscore=close;
                        else tilde=close;
                        i++; continue;
                    }
                }
            }
            if (c=='\\' && i+1<s.length() && "\\\u0060*_{}[]()#+-.!>~".indexOf(s.charAt(i+1))>=0) {
                out.append(s.charAt(i+1)); i+=2; continue;
            }
            out.append(c); i++;
        }
        return out.toString();
    }
    static String entity(String e) {
        if (e.equals("amp")) return "&";
        if (e.equals("lt")) return "<";
        if (e.equals("gt")) return ">";
        if (e.equals("quot")) return "\"";
        if (e.equals("apos")) return "'";
        if (e.equals("nbsp")) return " ";
        if (e.equals("mdash")) return "—";
        if (e.equals("hellip")) return "…";
        try {
            if (e.startsWith("#")) {
                int cp=e.startsWith("#x") || e.startsWith("#X") ?
                    Integer.parseInt(e.substring(2),16) : Integer.parseInt(e.substring(1));
                if (Character.isValidCodePoint(cp) && !(cp>=0xd800 && cp<=0xdfff))
                    return new String(Character.toChars(cp));
            }
        } catch (NumberFormatException ignored) {}
        return null;
    }
    private static boolean hasSpeech(String s) {
        for (int i=0;i<s.length();) {
            int cp=s.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return true;
            i+=Character.charCount(cp);
        }
        return false;
    }

    /** Speech segments need not correspond to typographic paragraphs. */
    static final class Parts extends ArrayList<String> {
        private final BitSet starts = new BitSet();
        Parts(int capacity) { super(capacity); }
        void addPart(String text, boolean newParagraph) {
            if (newParagraph || isEmpty()) starts.set(size());
            add(text);
        }
    }
    static boolean startsParagraph(List<String> parts, int index) {
        return !(parts instanceof Parts) || ((Parts)parts).starts.get(index);
    }

    /** Split in reading order, keeping punctuation with its preceding text. */
    public static ArrayList<String> split(String text) {
        Parts result=new Parts(64);
        if (text==null || text.trim().isEmpty()) return result;
        String s=text.replace("\r\n","\n").replace('\r','\n').trim();
        int start=0;
        boolean paragraph=true;
        while (start<s.length()) {
            while (start<s.length() && Character.isWhitespace(s.codePointAt(start))) {
                if (s.charAt(start)=='\n') paragraph=true;
                start+=Character.charCount(s.codePointAt(start));
            }
            if (start>=s.length()) break;
            int pos=start, bytes=0, chars=0, preferred=-1, soft=-1, end=-1;
            boolean han=false;
            while (pos<s.length()) {
                int cp=s.codePointAt(pos), len=Character.charCount(cp);
                int size=cp<=0x7f?1:cp<=0x7ff?2:cp<=0xffff?3:4;
                if (cp>=0x2e80) han=true;
                if ((han && chars>=65) || (!han && bytes+size>130)) {
                    end=preferred>start?preferred:soft>start?soft:pos;
                    break;
                }
                pos+=len; bytes+=size; chars++;
                boolean decimal=cp=='.' && pos<s.length() && pos>start+1 &&
                    Character.isDigit(s.charAt(pos-2)) && Character.isDigit(s.charAt(pos));
                boolean hard=!decimal && (cp=='。' || cp=='！' || cp=='？' || cp=='!' || cp=='?' || cp=='.' || cp=='\n');
                boolean comma=cp=='，' || cp=='、' || cp=='；' || cp=='：' || cp==',' || cp==';' || cp==' ';
                if (hard) {
                    while (pos<s.length() && isCloser(s.codePointAt(pos))) pos+=Character.charCount(s.codePointAt(pos));
                    if (chars>=12 || cp=='\n' || pos==s.length()) { end=pos; break; }
                    preferred=pos;
                } else if (comma && chars>=25) soft=pos;
            }
            if (end<0) end=s.length();
            if (end<=start) end=start+Character.charCount(s.codePointAt(start));
            String part=s.substring(start,end).trim();
            if (hasSpeech(part)) {
                result.addPart(part,paragraph);
                paragraph=false;
            }
            if (s.charAt(end-1)=='\n') paragraph=true;
            start=end;
        }
        return result;
    }
    private static boolean isCloser(int cp) {
        return cp=='」' || cp=='』' || cp=='”' || cp=='’' || cp=='）' || cp==')' || cp==']' || cp=='】' || cp=='》' || cp=='"' || cp=='\'';
    }
}
