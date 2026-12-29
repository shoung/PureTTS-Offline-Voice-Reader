package android.content;
public class Context {
 public final ContentResolver resolver=new ContentResolver();
 public final java.io.File dir;
 public Context(java.io.File d){dir=d;}
 public ContentResolver getContentResolver(){return resolver;}
 public java.io.File getNoBackupFilesDir(){return dir;}
}