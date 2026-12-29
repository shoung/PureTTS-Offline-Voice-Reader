# EPUB JVM 測試

在專案根目錄執行。封面縮圖使用 JVM 測試替身，實際縮圖及 PDF 解析須於 Android 驗證。

```powershell
python -X utf8 tests/qa12/fixtures.py .build/qa12/fixtures
$src='app/src/main/java/tw/listen/pocket'
$out='.build/qa12/classes'
New-Item -ItemType Directory -Force $out | Out-Null
$stubs=(Get-ChildItem tests/external -Recurse -Filter '*.java').FullName
$qa=(Get-ChildItem tests/qa12 -Filter '*.java').FullName
javac -encoding UTF-8 -d $out "$src/BookText.java" "$src/Book.java" "$src/IncomingBook.java" "$src/BookDocument.java" "$src/EpubReader.java" @qa @stubs
if ($LASTEXITCODE) {throw '編譯失敗'}
java -cp $out tw.listen.pocket.EpubQa .build/qa12/fixtures
if ($LASTEXITCODE) {throw '測試失敗'}
```
