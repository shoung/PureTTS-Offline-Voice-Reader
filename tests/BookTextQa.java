import tw.listen.pocket.BookText;
import java.io.*;
import java.nio.charset.*;
import java.util.*;

public class BookTextQa {
    static int passed, failed;
    interface Test { void run() throws Exception; }
    static void test(String name, Test t) {
        try { t.run(); passed++; System.out.println("通過 " + name); }
        catch (Throwable e) { failed++; System.out.println("失敗 " + name + " " + e); }
    }
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    static String read(byte[] b, String name) throws Exception { return BookText.read(new ByteArrayInputStream(b), name); }
    static String utf(String s, String name) throws Exception { return read(s.getBytes(StandardCharsets.UTF_8), name); }
    static void rejects(String name) throws Exception {
        try { utf("內容", name); throw new AssertionError("應拒絕副檔名"); } catch (IOException expected) {}
    }
    public static void main(String[] args) {
        test("UTF8 換行", () -> check(utf("  第一行\r\n第二行\r第三行  ", "書.TXT").equals("第一行\n第二行\n第三行"), "換行"));
        test("UTF8 BOM", () -> check(utf("\ufeff繁體中文", "a.txt").equals("繁體中文"), "BOM"));
        test("UTF16 BOM", () -> check(read("\ufeff繁體中文".getBytes(StandardCharsets.UTF_16LE), "a.txt").equals("繁體中文"), "UTF16"));
        test("Big5", () -> check(read("今天的故事與世界".getBytes(Charset.forName("Big5")), "a.txt").equals("今天的故事與世界"), "Big5"));
        test("Markdown", () -> {
            String s=utf("---\ntitle: 私密\n---\n# 故事\n> **你好**， [世界](https://example.com)。\n- [x] 完成\n```java\nsecret()\n```\n![圖](image.png)", "a.md");
            check(s.contains("故事") && s.contains("你好") && s.contains("世界") && s.contains("完成"), "遺失正文");
            check(!s.contains("https") && !s.contains("secret") && !s.contains("title") && !s.contains("**") && !s.contains("image.png"), "殘留語法");
        });
        test("拒絕格式", () -> { rejects("a.pdf"); rejects("a.txt.exe"); rejects(null); });
        test("空白標點", () -> { check(BookText.split(null).isEmpty(), "null"); check(BookText.split(" \n\t ").isEmpty(), "空白"); check(BookText.split("！！！").isEmpty(), "標點"); });
        test("中英文標點", () -> {
            List<String> p=BookText.split("這是一段用來測試斷句功能的繁體中文故事。接下來還有更多適合朗讀的故事內容！\nHello world, this is a sentence. Another sentence follows here.");
            check(p.size()>=3 && p.get(0).endsWith("。"), "斷句");
            check(String.join("",p).contains("Another sentence follows here."), "英文遺失");
        });
        test("長文", () -> {
            for (String s : new String[]{"繁體中文故事".repeat(120), "LongEnglishWord".repeat(100), "😀故事".repeat(100)}) {
                List<String> p=BookText.split(s);
                check(p.size()>1 && String.join("",p).equals(s), "內容遺失");
                for (String part:p) check(!part.isBlank(), "空段");
            }
        });
        test("小數與引號", () -> {
            List<String> p=BookText.split("這個數值是 3.14 而且很好理解。『下一句話。』");
            check(String.join("",p).contains("3.14") && p.get(p.size()-1).endsWith("。』"), "標點");
        });
        System.out.println("結果 通過 " + passed + " 失敗 " + failed);
        if (failed>0) System.exit(1);
    }
}

