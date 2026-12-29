# 0.9 雙引擎驗收

只在隔離的 Android 15 模擬器進行。測試套件名為 tw.listen.pocket.qa09，使用獨立測試簽章。device.py 只會連到 emulator-5582。不要在使用者自己的手機上安裝測試工具。

## 語音測試

1. 在根目錄以 `python tests/qa09/build_seed.py` 建置使用 0.8 模型的測試 APK，再以 adb 安裝 `.build/qa09/seed/seed.apk`。執行 `am instrument -w tw.listen.pocket.qa09/tw.listen.pocket.Seed`。測試會用內建女聲合成參考音，在測試套件內建立個人聲線。
2. 執行 `python tests/qa09/build_seed.py --mili`，用 adb install -r 更新同一測試套件。執行 `am instrument -w tw.listen.pocket.qa09/tw.listen.pocket.SpeechCheck`。三個 Mili 輸出均應有聲且內容互異。還會檢查 NeuTTS 女聲和原先儲存的個人聲線。
3. 檢視 Android 的 PureTTS-Mili 記錄。neural-yomi=v2 active 表示強制載入的破音字模型已啟用。固定測試句檢查彈奏與子彈的讀音，未使用實際書籍內容。

## 手動測試

先在模擬器上安裝原版 0.8，開啟 qa09-book.txt，記下段落及聲線並建立測試用聲線。直接覆蓋安裝 PureTTS-0.9-test.apk，檢查進度、聲線和個人聲線仍在。選不同的 Mili 列試聽，確認選取狀態不變。選用其中一個聲線，播放並匯出 MP3，再驗證解碼。最後另測全新安裝時的蘇晴預設值。
