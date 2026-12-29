package qa09b;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
public final class OutputProvider extends ContentProvider {
 public boolean onCreate(){return true;}
 public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
  String name=uri.getLastPathSegment();
  if(name==null || !name.matches("[a-z0-9-]+"))throw new FileNotFoundException();
  File f=new File(getContext().getFilesDir(),name);
  try { if(!f.exists() && !f.createNewFile())throw new FileNotFoundException(); }
  catch(IOException e){throw new FileNotFoundException(e.toString());}
  return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode));
 }
 public String getType(Uri u){return "audio/mpeg";}
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
