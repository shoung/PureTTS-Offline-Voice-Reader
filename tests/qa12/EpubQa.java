package tw.listen.pocket;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
public final class EpubQa {
    static void require(boolean value,String name) {
        if (!value) throw new AssertionError(name);
        System.out.println("PASS "+name);
    }
    public static void main(String[] args) throws Exception {
        Path dir=Paths.get(args[0]);
        for (int version:new int[]{2,3}) {
            try(InputStream in=Files.newInputStream(dir.resolve("章節測試EPUB"+version+".epub"))) {
                Book.Imported b=EpubReader.read(in);
                require(b.title.equals("山河旅記 "+version),"title "+version);
                require(b.author.equals("測試作者"),"author "+version);
                require(b.language.equals("zh-TW"),"language "+version);
                require(b.cover!=null && b.cover.length>8,"cover "+version);
                require(b.titles.length==3 && b.starts.length==3,"chapters "+version);
                require(b.starts[0]==0 && b.starts[1]>0 && b.starts[2]>b.starts[1],"chapter positions "+version);
                require(!b.parts.isEmpty(),"text "+version);
            }
        }
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("../escape.xhtml")); zip.write(1); zip.closeEntry();
        }
        try { EpubReader.read(new ByteArrayInputStream(bytes.toByteArray())); throw new AssertionError("path traversal"); }
        catch(IOException expected) { System.out.println("PASS path traversal"); }
    }
}
