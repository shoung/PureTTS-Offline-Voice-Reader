package tw.listen.pocket;
import android.content.*;
import android.net.Uri;
import java.util.*;
import java.io.*;
public class IncomingQa {
 static int n;
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);n++;System.out.println("PASS "+msg);}
 interface Action {void run() throws Exception;}
 static void fails(Action a,String msg)throws Exception {try{a.run();throw new AssertionError(msg);}catch(IOException expected){check(true,msg);}}
 public static void main(String[] args)throws Exception {
  Uri file=Uri.parse("content://provider/books/one"), other=Uri.parse("file:///tmp/a.txt");
  ClipData clip=new ClipData(new ClipData.Item(file,null));
  check(IncomingBook.from(null)==null,"null intent");
  check(IncomingBook.from(new Intent(Intent.ACTION_VIEW).data(file))==file,"view data");
  check(IncomingBook.from(new Intent(Intent.ACTION_SEND).extra(Intent.EXTRA_STREAM,file))==file,"send stream");
  check(IncomingBook.from(new Intent(Intent.ACTION_SEND).clip(clip))==file,"send clip");
  check(IncomingBook.from(new Intent(Intent.ACTION_VIEW).data(other))==null,"reject file scheme");
  check(IncomingBook.from(new Intent(Intent.ACTION_VIEW).data(Uri.parse("https://example.org/a.txt")))==null,"reject https");
  check(IncomingBook.from(new Intent(Intent.ACTION_VIEW).data(Uri.parse("content:/a.txt")))==null,"reject missing authority");
  check(IncomingBook.from(new Intent("other").data(file))==null,"reject action");
  check(IncomingBook.from(new Intent(Intent.ACTION_SEND).clip(new ClipData(new ClipData.Item(file,null),new ClipData.Item(file,null))))==null,"reject multi clip");
  check("正文".equals(IncomingBook.text(new Intent(Intent.ACTION_SEND).type("text/plain").extra(Intent.EXTRA_TEXT," 正文 "))),"plain text");
  check("# 標題".equals(IncomingBook.text(new Intent(Intent.ACTION_SEND).type("text/markdown").clip(new ClipData(new ClipData.Item(null,"# 標題"))))),"markdown clip");
  check(IncomingBook.text(new Intent(Intent.ACTION_SEND).type("text/plain").extra(Intent.EXTRA_STREAM,file).extra(Intent.EXTRA_TEXT,"caption"))==null,"file wins");
  check(IncomingBook.text(new Intent(Intent.ACTION_SEND).type("text/html").extra(Intent.EXTRA_TEXT,"hi"))==null,"reject html");
  check(IncomingBook.text(new Intent(Intent.ACTION_SEND).type("text/plain").extra(Intent.EXTRA_TEXT,"  "))==null,"reject blank");
  File dir=new File(args[0]);dir.mkdirs(); Context c=new Context(dir); List<ReadingService.Entry> history=new ArrayList<>();
  c.resolver.name="故事.txt";c.resolver.body="第一句。第二句。";
  IncomingBook input=new IncomingBook(file,null,"text/plain");
  Book first=Book.read(c,input,history);
  check(first.title.equals("故事") && first.parts.equals(BookText.split(c.resolver.body)),"provider text and title");
  check(Book.restore(c,first.id).parts.equals(first.parts),"persist and restore");
  history.add(new ReadingService.Entry(first));
  Book again=Book.read(c,input,history);check(again.id==first.id,"same content resumes");
  c.resolver.body="不同內容。";Book changed=Book.read(c,input,history);check(changed.id!=first.id,"changed edition separated");
  c.resolver.name="opaque";c.resolver.type="text/markdown";c.resolver.body="# 標題\n**正文**。";
  Book md=Book.read(c,new IncomingBook(file,null,"application/octet-stream"),history);
  check(md.title.equals("opaque") && String.join("",md.parts).contains("正文") && !String.join("",md.parts).contains("**"),"opaque markdown");
  Book shared=Book.read(c,new IncomingBook(null,"# 標題\n**正文**。","text/markdown"),history);
  check(String.join("",shared.parts).contains("正文") && !String.join("",shared.parts).contains("**"),"shared markdown");
  fails(()->Book.read(c,new IncomingBook(other,null,null),history),"reject local file");
  c.resolver.name="bad.pdf";fails(()->Book.read(c,input,history),"reject unsupported extension");
  c.resolver.name="empty.txt";c.resolver.body="  ";fails(()->Book.read(c,input,history),"reject empty file");
  c.resolver.body=null;fails(()->Book.read(c,input,history),"unavailable provider");
  System.out.println("TOTAL "+n);
 }
}