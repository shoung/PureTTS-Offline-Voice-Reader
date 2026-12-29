# 中文破音字校正測試

只在隔離的 Android 15 模擬器安裝 QA 套件。它會建立測試書、替換測試用個人聲線及變更測試進度，不能用在有個人資料的手機上。測試套件與正式 APK 分開封裝，不要散布測試套件。

1. 安裝先前的 PureTTS-0.9-test.apk。透過 `python tests/qa09b/build.py` 建立同簽章的 instrumentation，再安裝產生的 probe.apk。
2. 依序啟動 qa09b.Seed 和 qa09b.Baseline。Seed 使用內建聲音建立合成參考音，Baseline 儲存原本三個 NeuTTS 中文聲線讀取固定短文的 PCM 摘要。
3. 使用 adb install -r 覆蓋 PureTTS-0.9-yomi-test.apk。確認書本、段落及個人聲線仍在。
4. 啟動 qa09b.Probe。它呼叫正式套件的 Narrator 及 Mp3Export，對三種聲線分別測試開與關，檢查關閉時的 PCM 與升級前相同，並確認 Mili 三個聲線的輸出不受此設定影響。另比對啟用時的 PCM、生成的六個 MP3 和 PureTTS-Yomi 日誌。
5. 校正計數中 calls 是成功判讀次數，accepted 是有效的候選字數，changed 是實際替換的拼音數，rc=0 表示合成成功。沒有改音的句子屬正常情形。文字和原始錄音不會寫入這份日誌。
6. 在正式 APP 手動切換「設定 → AI 中文破音字校正」，以「同段試聽」比較，再重開 APP 檢查偏好與進度。
