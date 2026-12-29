package tw.listen.pocket;

import android.content.Context;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;

final class PdfReader {
    private PdfReader() {}
    static Book.Imported read(Context c,InputStream in) throws IOException {
        PDFBoxResourceLoader.init(c.getApplicationContext());
        MemoryUsageSetting memory=MemoryUsageSetting.setupTempFileOnly(128L*1024*1024);
        memory.setTempDir(c.getCacheDir());
        BookDocument.Chapters chapters=new BookDocument.Chapters();
        try(PDDocument doc=PDDocument.load(new BookDocument.Limited(in,64L*1024*1024),memory)) {
            if(doc.isEncrypted())throw new IOException("此 PDF 含有密碼或 DRM 保護，無法匯入");
            int pages=doc.getNumberOfPages();
            if(pages<1 || pages>2000)throw new IOException("PDF 頁數超過限制或沒有頁面");
            PDDocumentInformation info=doc.getDocumentInformation();
            if(info!=null) {
                chapters.book.title=BookDocument.shortText(info.getTitle(),180);
                chapters.book.author=BookDocument.shortText(info.getAuthor(),180);
            }
            // Traverse the page tree once, retaining only the current page's raw text.
            StringWriter current=new StringWriter();
            PDFTextStripper stripper=new PDFTextStripper(){
                @Override protected void endPage(com.tom_roush.pdfbox.pdmodel.PDPage page) throws IOException {
                    super.endPage(page);
                    chapters.add("第 "+getCurrentPageNo()+" 頁",current.toString());
                    current.getBuffer().setLength(0);
                }
            };
            stripper.setSortByPosition(true);
            stripper.writeText(doc,current);
            if(chapters.book.parts.isEmpty())throw new IOException("此 PDF 沒有文字，掃描影像需要先進行 OCR");
            return chapters.finish();
        } catch(IOException e) {
            String type=e.getClass().getSimpleName();
            if(type.contains("Password"))throw new IOException("此 PDF 含有密碼或 DRM 保護，無法匯入",e);
            throw e;
        }
    }
}
