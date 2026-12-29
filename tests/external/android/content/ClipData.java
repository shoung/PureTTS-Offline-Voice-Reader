package android.content;
public class ClipData {
 public static class Item {
  private android.net.Uri uri; private CharSequence text;
  public Item(android.net.Uri u,CharSequence t){uri=u;text=t;}
  public android.net.Uri getUri(){return uri;}
  public CharSequence getText(){return text;}
 }
 private Item[] items;
 public ClipData(Item... i){items=i;}
 public int getItemCount(){return items.length;}
 public Item getItemAt(int i){return items[i];}
}