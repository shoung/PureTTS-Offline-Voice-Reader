package tw.listen.pocket;
public class ReadingService {
 static class Entry { String title; int count; long id; Entry(Book b){title=b.title;count=b.parts.size();id=b.id;} }
}