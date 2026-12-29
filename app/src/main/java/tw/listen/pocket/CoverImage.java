package tw.listen.pocket;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

final class CoverImage {
    private CoverImage() {}
    static byte[] thumbnail(byte[] bytes) throws IOException {
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(opts.outWidth<1 || opts.outHeight<1 || (long)opts.outWidth*opts.outHeight>100000000L)
            return null;
        int sample=1;
        while(Math.max(opts.outWidth,opts.outHeight)/sample>512)sample*=2;
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=sample;
        Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(image==null)return null;
        Bitmap scaled=image;
        try {
            int w=image.getWidth(), h=image.getHeight();
            if(Math.max(w,h)>256) {
                float ratio=256f/Math.max(w,h);
                scaled=Bitmap.createScaledBitmap(image,Math.max(1,Math.round(w*ratio)),
                    Math.max(1,Math.round(h*ratio)),true);
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(!scaled.compress(Bitmap.CompressFormat.PNG,100,out))return null;
            return out.toByteArray();
        } finally {
            if(scaled!=image)scaled.recycle();
            image.recycle();
        }
    }
}
