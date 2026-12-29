package tw.listen.pocket;
import java.io.IOException;
final class CoverImage {
    static byte[] thumbnail(byte[] bytes) throws IOException {
        // JVM 保留原始圖片，Android 端驗證縮圖。
        if(bytes.length<8 || bytes[0]!=(byte)137 || bytes[1]!=80) throw new IOException("非 PNG");
        return bytes.clone();
    }
}
