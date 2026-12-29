package tw.listen.pocket;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

final class EpubReader {
    private static final int ENTRY=4*1024*1024, TOTAL=96*1024*1024, KEPT=64*1024*1024;
    private final Map<String,byte[]> files=new HashMap<>();
    private final Map<String,List<Link>> links=new HashMap<>();
    private static final class Link {
        final String fragment, title;
        Link(String f,String t) { fragment=f; title=t; }
    }
    static Book.Imported read(InputStream in) throws IOException {
        EpubReader reader=new EpubReader();
        reader.unpack(in);
        return reader.parse();
    }
    private void unpack(InputStream in) throws IOException {
        ZipInputStream zip=new ZipInputStream(new BookDocument.Limited(in,48L*1024*1024));
        long total=0, kept=0;
        int count=0;
        byte[] buf=new byte[8192];
        Set<String> names=new HashSet<>();
        try {
            ZipEntry e;
            while((e=zip.getNextEntry())!=null) {
                if(++count>4096)throw new IOException("EPUB 檔案項目太多");
                String name=e.getName();
                String checked=e.isDirectory() && name.endsWith("/")?name.substring(0,name.length()-1):name;
                if(checked.startsWith("/") || checked.indexOf('\\')>=0 || checked.indexOf('\u0000')>=0 ||
                    !checked.equals(clean(checked)) || !names.add(checked)) throw new IOException("EPUB 路徑錯誤");
                if(e.getSize()>TOTAL || (e.getSize()>1024*1024 && e.getCompressedSize()>0 &&
                    e.getSize()/e.getCompressedSize()>200)) throw new IOException("EPUB 壓縮比例異常");
                String lower=name.toLowerCase(Locale.ROOT);
                boolean keep=!e.isDirectory() && (lower.endsWith(".xml") || lower.endsWith(".opf") || lower.endsWith(".ncx") ||
                    lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm") ||
                    lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
                    lower.endsWith(".webp") || lower.endsWith(".gif"));
                ByteArrayOutputStream out=keep?new ByteArrayOutputStream():null;
                int size=0,n;
                while((n=zip.read(buf))!=-1) {
                    if(n==0)continue;
                    total+=n; size+=n;
                    if(total>TOTAL || (keep && (size>ENTRY || kept+n>KEPT)))
                        throw new IOException("EPUB 解壓內容超過大小限制");
                    if(keep) { out.write(buf,0,n); kept+=n; }
                }
                if(e.getCompressedSize()>0 && size>1024*1024 && size/e.getCompressedSize()>200)
                    throw new IOException("EPUB 壓縮比例異常");
                if(keep)files.put(name,out.toByteArray());
            }
        } catch (ZipException e) {
            throw new IOException("EPUB 壓縮檔損毀或含有加密保護",e);
        }
        byte[] encryption=files.get("META-INF/encryption.xml");
        if(encryption!=null) {
            Document doc=xml(encryption);
            NodeList methods=doc.getElementsByTagNameNS("*","EncryptionMethod");
            if(methods.getLength()==0)throw new IOException("此 EPUB 含有加密保護，無法匯入");
            for(int i=0;i<methods.getLength();i++) {
                String alg=((Element)methods.item(i)).getAttribute("Algorithm");
                if(!alg.equals("http://www.idpf.org/2008/embedding") &&
                   !alg.equals("http://ns.adobe.com/pdf/enc#RC")) throw new IOException("此 EPUB 含有 DRM 保護，無法匯入");
            }
        }
    }
    private static String clean(String p) {
        ArrayDeque<String> stack=new ArrayDeque<>();
        for(String part:p.split("/")) {
            if(part.isEmpty() || part.equals("."))continue;
            if(part.equals("..")) { if(stack.isEmpty())return ""; stack.removeLast(); }
            else stack.addLast(part);
        }
        return String.join("/",stack);
    }
    private static String resolve(String base,String ref) throws IOException {
        try {
            URI r=new URI(ref.trim().replace(" ","%20"));
            if(r.isAbsolute() || r.getRawAuthority()!=null || r.getPath()==null ||
                r.getPath().startsWith("/") || r.getPath().indexOf('\\')>=0 ||
                r.getPath().indexOf('\u0000')>=0) throw new IOException("EPUB 外部路徑不可使用");
            String path=r.getPath().isEmpty()?base:
                base.substring(0,base.lastIndexOf('/')+1)+r.getPath();
            String normalized=clean(path);
            if(normalized.isEmpty())throw new IOException("EPUB 路徑錯誤");
            return normalized+(r.getFragment()==null?"":"#"+r.getFragment());
        } catch(URISyntaxException e) { throw new IOException("EPUB 路徑錯誤",e); }
    }
    private static String path(String s) { int p=s.indexOf('#'); return p<0?s:s.substring(0,p); }
    private byte[] file(String name) throws IOException {
        byte[] data=files.get(name);
        if(data==null)throw new IOException("EPUB 缺少必要內容");
        return data;
    }
    private static Document xml(byte[] bytes) throws IOException {
        String s=new String(bytes,StandardCharsets.UTF_8).replace("\uFEFF","");
        // EPUB 2 NCX and EPUB 3 navigation may declare a standard external DTD.
        if(s.toUpperCase(Locale.ROOT).contains("<!ENTITY") ||
            java.util.regex.Pattern.compile("(?is)<!DOCTYPE[^>]*\\[").matcher(s).find())
            throw new IOException("EPUB XML 含有不允許的實體");
        s=s.replaceFirst("(?is)<!DOCTYPE\\s+[^>]*>","");
        try {
            DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setExpandEntityReferences(false);
            DocumentBuilder b=f.newDocumentBuilder();
            b.setEntityResolver((publicId,systemId)->new InputSource(new StringReader("")));
            return b.parse(new InputSource(new StringReader(s.replace("&nbsp;","&#160;"))));
        } catch(Exception e) { throw new IOException("EPUB XML 格式錯誤",e); }
    }
    private static NodeList nodes(Document d,String local) { return d.getElementsByTagNameNS("*",local); }
    private static String value(Document d,String local) {
        NodeList n=nodes(d,local);
        return n.getLength()==0?"":BookDocument.shortText(n.item(0).getTextContent(),180);
    }
    private Book.Imported parse() throws IOException {
        Document container=xml(file("META-INF/container.xml"));
        NodeList root=nodes(container,"rootfile");
        if(root.getLength()==0)throw new IOException("EPUB 缺少書籍索引");
        String opf=path(resolve("root",((Element)root.item(0)).getAttribute("full-path")));
        Document doc=xml(file(opf));
        BookDocument.Chapters chapters=new BookDocument.Chapters();
        chapters.book.title=value(doc,"title");
        chapters.book.author=value(doc,"creator");
        chapters.book.language=BookDocument.language(value(doc,"language"));
        Map<String,String> manifest=new HashMap<>();
        String nav=null,ncx=null,cover=null;
        NodeList items=nodes(doc,"item");
        if(items.getLength()>4096)throw new IOException("EPUB 索引過大");
        for(int i=0;i<items.getLength();i++) {
            Element el=(Element)items.item(i);
            String href=path(resolve(opf,el.getAttribute("href")));
            manifest.put(el.getAttribute("id"),href);
            String props=" "+el.getAttribute("properties")+" ";
            if(props.contains(" nav ")) nav=href;
            if(props.contains(" cover-image ")) cover=href;
            if("application/x-dtbncx+xml".equals(el.getAttribute("media-type")))ncx=href;
        }
        if(cover==null) {
            NodeList meta=nodes(doc,"meta");
            for(int i=0;i<meta.getLength();i++) {
                Element e=(Element)meta.item(i);
                if("cover".equals(e.getAttribute("name")))cover=manifest.get(e.getAttribute("content"));
            }
        }
        if(cover!=null && files.containsKey(cover)) {
            try { chapters.book.cover=CoverImage.thumbnail(files.get(cover)); }
            catch(Exception ignored) { /* A damaged cover does not prevent reading. */ }
        }
        if(nav!=null) readNav(nav);
        else if(ncx!=null) readNcx(ncx);
        NodeList spine=nodes(doc,"itemref");
        if(spine.getLength()>4096)throw new IOException("EPUB 章節過多");
        for(int i=0;i<spine.getLength();i++) {
            Element e=(Element)spine.item(i);
            if("no".equals(e.getAttribute("linear")))continue;
            String target=manifest.get(e.getAttribute("idref"));
            if(target==null)throw new IOException("EPUB 章節索引錯誤");
            Html html=html(file(target));
            List<Link> list=links.get(target);
            TreeMap<Integer,String> boundaries=new TreeMap<>();
            if(list!=null) for(Link link:list) {
                Integer offset=link.fragment.isEmpty()?0:html.anchors.get(link.fragment);
                if(offset!=null && !boundaries.containsKey(offset))boundaries.put(offset,link.title);
            }
            if(boundaries.isEmpty())boundaries.put(0,html.heading);
            String body=html.text.toString();
            if(boundaries.firstKey()>0) boundaries.put(0,html.heading);
            List<Integer> positions=new ArrayList<>(boundaries.keySet());
            for(int j=0;j<positions.size();j++) {
                int start=positions.get(j), end=j+1<positions.size()?positions.get(j+1):body.length();
                chapters.add(boundaries.get(start),body.substring(start,end));
            }
        }
        return chapters.finish();
    }
    private void addLink(String base,String href,String title) throws IOException {
        if(href.isEmpty())return;
        String full=resolve(base,href), p=path(full);
        String frag=full.length()==p.length()?"":full.substring(p.length()+1);
        List<Link> list=links.get(p);
        if(list==null) { list=new ArrayList<>(); links.put(p,list); }
        list.add(new Link(frag,BookDocument.shortText(title,180)));
    }
    private void readNav(String nav) throws IOException {
        Document d=xml(file(nav));
        NodeList navs=nodes(d,"nav");
        for(int i=0;i<navs.getLength();i++) {
            Element n=(Element)navs.item(i);
            String type=n.getAttribute("epub:type");
            if(type.isEmpty())type=n.getAttribute("type");
            if(!type.isEmpty() && !Arrays.asList(type.split("\\s+")).contains("toc"))continue;
            NodeList a=n.getElementsByTagNameNS("*","a");
            for(int j=0;j<a.getLength();j++) {
                Element el=(Element)a.item(j);
                addLink(nav,el.getAttribute("href"),el.getTextContent());
            }
            break;
        }
    }
    private void readNcx(String ncx) throws IOException {
        Document d=xml(file(ncx));
        NodeList points=nodes(d,"navPoint");
        for(int i=0;i<points.getLength();i++) {
            Element el=(Element)points.item(i);
            String title="",src="";
            for(Node child=el.getFirstChild();child!=null;child=child.getNextSibling()) {
                if(!(child instanceof Element))continue;
                String tag=child.getLocalName();
                if("navLabel".equals(tag))title=child.getTextContent();
                if("content".equals(tag))src=((Element)child).getAttribute("src");
            }
            addLink(ncx,src,title);
        }
    }

    private static final class Html {
        final StringBuilder text=new StringBuilder();
        final Map<String,Integer> anchors=new HashMap<>();
        String heading="";
    }
    private static boolean block(String tag) {
        return Arrays.asList("p","div","section","article","li","ul","ol","br","hr","h1","h2","h3",
            "h4","h5","h6","blockquote","tr","table","pre","figcaption","chapter").contains(tag);
    }
    private static Html html(byte[] bytes) {
        String s=new String(bytes,StandardCharsets.UTF_8);
        Html out=new Html();
        String skip="";
        int heading=-1;
        for(int i=0;i<s.length();) {
            if(!skip.isEmpty()) {
                String close="</"+skip;
                int end=i;
                while(end<s.length() && !s.regionMatches(true,end,close,0,close.length()))end++;
                if(end==s.length())break;
                i=end;
            }
            char c=s.charAt(i);
            if(c=='<') {
                if(s.startsWith("<!--",i)) {
                    int end=s.indexOf("-->",i+4); i=end<0?s.length():end+3; continue;
                }
                int end=s.indexOf('>',i+1);
                if(end<0)break;
                if(end-i>4096) { i=end+1; continue; }
                String raw=s.substring(i+1,end).trim();
                boolean closing=raw.startsWith("/");
                int start=closing?1:0, stop=start;
                while(stop<raw.length() && (Character.isLetterOrDigit(raw.charAt(stop)) || raw.charAt(stop)==':'))stop++;
                String tag=raw.substring(start,stop).toLowerCase(Locale.ROOT);
                i=end+1;
                if(!skip.isEmpty()) { if(closing && tag.equals(skip))skip=""; continue; }
                if(!closing && Arrays.asList("script","style","rt","rp","head","svg","math").contains(tag)) {
                    if(!raw.endsWith("/"))skip=tag;
                    continue;
                }
                if(block(tag) && out.text.length()>0 && out.text.charAt(out.text.length()-1)!='\n')out.text.append('\n');
                if(!closing) {
                    String id=attribute(raw,"id");
                    if(id.isEmpty() && tag.equals("a"))id=attribute(raw,"name");
                    if(!id.isEmpty() && !out.anchors.containsKey(id))out.anchors.put(id,out.text.length());
                    if(tag.length()==2 && tag.charAt(0)=='h' && tag.charAt(1)>='1' && tag.charAt(1)<='6' &&
                        out.heading.isEmpty())heading=out.text.length();
                } else if(heading>=0 && tag.length()==2 && tag.charAt(0)=='h') {
                    out.heading=BookDocument.shortText(out.text.substring(heading),180); heading=-1;
                }
                continue;
            }
            if(!skip.isEmpty()) { i++; continue; }
            if(c=='&') {
                int end=-1;
                for(int j=i+1;j<s.length() && j-i<=16;j++) {
                    if(s.charAt(j)==';') { end=j; break; }
                }
                if(end>=0 && end-i<=16) {
                    String val=BookText.entity(s.substring(i+1,end));
                    if(val!=null) { out.text.append(val); i=end+1; continue; }
                }
            }
            if(Character.isWhitespace(c)) {
                if(out.text.length()>0) {
                    char last=out.text.charAt(out.text.length()-1);
                    if(last!=' ' && last!='\n')out.text.append(' ');
                }
            } else out.text.append(c);
            i++;
        }
        return out;
    }
    private static String attribute(String raw,String key) {
        int i=0;
        while(i<raw.length() && !Character.isWhitespace(raw.charAt(i)))i++;
        while(i<raw.length()) {
            while(i<raw.length() && Character.isWhitespace(raw.charAt(i)))i++;
            int start=i;
            while(i<raw.length() && !Character.isWhitespace(raw.charAt(i)) && raw.charAt(i)!='=')i++;
            String name=raw.substring(start,i);
            while(i<raw.length() && Character.isWhitespace(raw.charAt(i)))i++;
            if(i>=raw.length() || raw.charAt(i)!='=') { if(i==start)i++; continue; }
            i++;
            while(i<raw.length() && Character.isWhitespace(raw.charAt(i)))i++;
            char quote=i<raw.length()?raw.charAt(i):0;
            if(quote=='"' || quote=='\'')i++; else quote=0;
            start=i;
            while(i<raw.length() && (quote!=0?raw.charAt(i)!=quote:!Character.isWhitespace(raw.charAt(i))))i++;
            String val=raw.substring(start,i);
            if(i<raw.length())i++;
            if(name.equalsIgnoreCase(key))return val.replace("&amp;","&").replace("&quot;","\"");
        }
        return "";
    }
}
