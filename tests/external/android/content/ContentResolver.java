package android.content;
public class ContentResolver {
 public String name,type,body;
 public android.database.Cursor query(android.net.Uri u,String[] p,String s,String[] a,String o){
  if(name==null) return null;
  return new android.database.Cursor(){
   public boolean moveToFirst(){return true;}
   public int getColumnIndex(String n){return 0;}
   public boolean isNull(int i){return false;}
   public String getString(int i){return name;}
   public void close(){}
  };
 }
 public String getType(android.net.Uri u){return type;}
 public java.io.InputStream openInputStream(android.net.Uri u) throws java.io.IOException {
  if(body==null) throw new java.io.FileNotFoundException();
  return new java.io.ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
 }
}