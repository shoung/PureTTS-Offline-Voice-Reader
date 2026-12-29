package android.util;
public class AtomicFile {
 private java.io.File f;
 public AtomicFile(java.io.File f){this.f=f;}
 public java.io.File getBaseFile(){return f;}
 public java.io.FileOutputStream startWrite() throws java.io.IOException{return new java.io.FileOutputStream(f);}
 public void finishWrite(java.io.FileOutputStream s) throws java.io.IOException{s.close();}
 public void failWrite(java.io.FileOutputStream s) throws java.io.IOException{s.close();}
 public java.io.FileInputStream openRead() throws java.io.IOException{return new java.io.FileInputStream(f);}
}