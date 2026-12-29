package android.net;
public class Uri implements android.os.Parcelable {
 private final java.net.URI u;
 private Uri(String s) { u=java.net.URI.create(s); }
 public static Uri parse(String s) { return new Uri(s); }
 public String getScheme(){return u.getScheme();}
 public String getAuthority(){return u.getAuthority();}
 public String getLastPathSegment(){String p=u.getPath(); return p==null||p.isEmpty()?null:p.substring(p.lastIndexOf('/')+1);}
}