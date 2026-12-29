import tw.listen.pocket.BookText;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class ItalicQa {
 public static void main(String[] a) throws Exception {
  String s=BookText.read(new ByteArrayInputStream("*斜體* 與 _文字_ 以及 **粗體**。".getBytes(StandardCharsets.UTF_8)),"test.md");
  if (!s.equals("斜體 與 文字 以及 粗體。")) throw new AssertionError(s);
  System.out.println("Italic OK");
 }
}
