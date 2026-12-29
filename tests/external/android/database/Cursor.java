package android.database;
public interface Cursor extends AutoCloseable {
 boolean moveToFirst(); int getColumnIndex(String n); boolean isNull(int i); String getString(int i); void close();
}