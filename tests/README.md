# 極簡聽書測試

## 0.9 發行驗證

- [雙引擎與 0.8 升級測試](qa09/README.md) 使用版本代碼 9。
- [中文破音字校正、個人聲線與 MP3 測試](qa09b/README.md) 使用版本代碼 10。公開的 `PureTTS-0.9.apk` 與測試用 `PureTTS-0.9-yomi-test.apk` 內容相同。

## 0.8 發行驗證

依 [建置說明](../BUILDING.md) 準備 Android SDK 和 JDK。以下指令會驗證 APK、AAB 的簽章和壓縮檔完整性，並在電腦上執行 TXT、Markdown、外部開啟與 EPUB 解析測試。

```powershell
python -X utf8 tests/qa08_verify.py --apk 極簡聽書.apk --aab PureTTS-0.8.aab
```

介面測試使用獨立 Android 15 模擬器，序號為 `emulator-5580`。將 ADB 放在 `.build/sdk/platform-tools`，先安裝 APK，將介面切到英文並回到有 Settings 按鈕的閱讀畫面。執行 `python -X utf8 tests/qa08_locales.py`，會依序切換六種語言，檢查設定標題與語言選項，最後停在英文。結果寫入 `.build/qa08/locales.log`。

`qa08_fixtures.py` 可產生中英文測試書。`qa08_record.py` 使用固定座標，只適用於測試用的 1080 × 1920 虛擬裝置。錄影前請先確認使用測試書，並關閉私人通知。錄影留在本機。

## 離線匯入測試

在專案根目錄以 PowerShell 和 JDK 21 執行。測試替身只用於電腦上的 Java 測試，APK 的建置只讀取 `app/src/main`。

```powershell
$src = 'app/src/main/java/tw/listen/pocket'
$out = '.build/local-tests'
New-Item -ItemType Directory -Path $out -Force | Out-Null
$stubs = (Get-ChildItem -LiteralPath tests/external -Recurse -Filter '*.java').FullName
javac -encoding UTF-8 -d $out "$src/BookText.java" "$src/Book.java" "$src/IncomingBook.java" tests/BookTextQa.java tests/ParagraphQa.java tests/ItalicQa.java @stubs
if ($LASTEXITCODE) {throw '編譯失敗'}
foreach ($suite in 'BookTextQa','tw.listen.pocket.ParagraphQa','ItalicQa','tw.listen.pocket.IncomingQa') {
    java -cp $out $suite "$out/data"
    if ($LASTEXITCODE) {throw "測試未通過 $suite"}
}
```

這些測試涵蓋 TXT、MD 解析、Android 傳入的檔案與純文字、保存與重開。Android 的選擇器、實際權限授予及來源 App 的實作仍需裝置驗證。

## 1.2.0 新增驗證

[EPUB 2／3 測試](qa12/README.md)涵蓋章節、書名、作者、封面、語言及路徑。獨立的語音測試 APK 由下列指令建立，僅使用正式安裝檔內的語音資源及程式庫。請在專案根目錄使用已啟動的 ARM64 相容測試裝置，指定正確的模擬器序號。

```powershell
python tests/voicecheck/buildqa.py
$adb='.build/sdk/platform-tools/adb.exe'
& $adb -s emulator-5580 install -r .build/qa12/voicecheck/voiceqa.apk
& $adb -s emulator-5580 shell am instrument -w tw.listen.pocket.voiceqa12/tw.listen.pocket.VoiceCheck
```

結果應有中文原聲、新聲線、英文及韓文四個非靜音統計、刪除成功和 VOICE_QA_PASS，且無 FAIL。測試程式使用獨立測試金鑰與套件，無法讀取正式 App 的個人聲線或書籍。
