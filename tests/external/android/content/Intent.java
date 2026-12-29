package android.content;
public class Intent {
 public static final String ACTION_SEND="send", ACTION_VIEW="view", EXTRA_STREAM="stream", EXTRA_TEXT="text";
 private String action,type; private android.net.Uri data; private ClipData clip;
 private java.util.Map<String,Object> extras=new java.util.HashMap<>();
 public Intent(String action){this.action=action;}
 public Intent type(String t){type=t;return this;}
 public Intent data(android.net.Uri d){data=d;return this;}
 public Intent clip(ClipData c){clip=c;return this;}
 public Intent extra(String k,Object v){extras.put(k,v);return this;}
 public String getAction(){return action;}
 public String getType(){return type;}
 public android.net.Uri getData(){return data;}
 public ClipData getClipData(){return clip;}
 public boolean hasExtra(String k){return extras.containsKey(k);}
 public android.os.Parcelable getParcelableExtra(String k){return (android.os.Parcelable)extras.get(k);}
 public CharSequence getCharSequenceExtra(String k){return (CharSequence)extras.get(k);}
}