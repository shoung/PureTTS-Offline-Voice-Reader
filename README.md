# PureTTS: Offline Voice Reader

![PureTTS – Offline Voice Reader](GooglePlay/graphics/feature-en-US.png)

**[Download the Android APK · 0.9](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/download/v0.9/PureTTS-0.9.apk?download=1)** · [Releases & checksums](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases) · [繁體中文](#極簡聽書) · [Privacy policy](https://shoung.github.io/PureTTS-Offline-Voice-Reader/privacy.html)

A free Android book reader from GetLight Games. Open a book, listen with the screen off, and pick up where you stopped. No account, advertising, analytics SDK or Internet permission. Requires Android 10 or later and a 64-bit ARM processor. The APK includes the models for offline use.

## New in 0.9

Choose Suqing, Linxi or Luchuan from Mili-TTS, or keep your NeuTTS or personal voice. Tap Preview beside a name to hear the current passage without changing your selection. New installations default to Suqing for Mandarin. Updates keep your existing voice.

Mili-TTS uses Mili-Yomi-ZH v2 to identify pronunciations in context. To try it with a NeuTTS Mandarin voice or your own profile, open Settings → AI Chinese pronunciation correction and use Preview current passage to compare. This option starts off. MP3 export uses the setting in effect when export starts. Some readings may still be incorrect.

## Reading and listening

- Open TXT, Markdown, DRM-free EPUB 2/3 or text-based PDF from the file picker or another app. Scanned PDFs need OCR first. Documents with complex layouts may not retain the original reading order.
- Scroll freely, return to the highlighted passage, switch to a dark page, jump through chapters, adjust speed from 1× to 2× or set a sleep timer.
- Tap the voice above the progress bar to preview and select voices. Mandarin has five built-in voices. English and Korean have two each. Japanese, Vietnamese and additional languages use Android speech engines. Network voices may send text to their provider. Voice labels are grouped by region, then by gender when the engine identifies it. Other voices receive a number.
- The interface follows Android by default. Choose Traditional Chinese, Simplified Chinese, English, Japanese, Korean or Vietnamese under Settings → Interface Language.
- To export, select a built-in or personal voice, then open Settings → Export MP3. Choose a **new, empty** file. The app reads the full book from the beginning at normal speed. Output is mono, 24 kHz, 64 kbps (about 29 MB per hour). Playback pauses while exporting. Cancellation can leave an empty file. Export only material you have the right to use.
- Voice Cloning Test is optional. Record yourself reading the displayed Mandarin sentence for about 5–8 seconds. Compare the original and synthesized samples, then apply the profile to Chinese reading. Only one local profile is stored. Do not impersonate another person, deceive others or create harmful content. [Report a voice issue](https://github.com/shoung/PureTTS-Offline-Voice-Reader/issues/new) without posting private text, audio or identity information.

## Install and build

Download the APK above on your phone and open it with Android's package installer. To update an existing GetLight Games build, install over it to keep local books and progress. Version 0.9 uses Android version code 10 and package `tw.listen.pocket`.

[Build instructions](BUILDING.md) · [Test instructions](tests/README.md) · [Third-party notices](NOTICE.md)

## 極簡聽書

[下載 Android 安裝檔](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/download/v0.9/PureTTS-0.9.apk?download=1) · [隱私權政策](https://shoung.github.io/PureTTS-Offline-Voice-Reader/privacy.html)

極簡聽書是擎光遊戲 GetLight Games 製作的免費 Android 閱讀器。支援 Android 10 以上的 ARM64 裝置。內建語音可以直接離線使用，不需註冊。舊版請直接覆蓋安裝，以保留書本、個人聲線和進度。

1. 開啟 TXT、MD、無 DRM 的 EPUB 或可選取文字的 PDF。掃描影像需要先做 OCR。
2. 點進度條上的聲線試聽或切換。中文有五個內建聲線，英文、韓文各有一組內建女聲和男聲。日文、越南文等使用 Android 系統語音，連網聲線可能把文字傳給服務商。
3. 點齒輪設定睡眠定時、切換介面語言，或在「聲音克隆測試」用自己的聲音建立中文聲線。請勿冒用他人身分。
4. 選內建或個人聲線，點「匯出 MP3」，指定新檔案即可從第一段匯出整本書。匯出期間可以取消，取消後儲存位置可能留下空檔案。請只匯出有權使用的內容。

## 0.9 聲線與破音字試聽

1. 直接覆蓋安裝，保留原書、進度及個人聲線。舊版的中文選擇不變，全新安裝預設為蘇晴。
2. 開啟 [試讀本](試讀本-同字不同音.txt)，選擇要聽的段落，再點播放鍵上方的聲線名稱。
3. 按右側「試聽」可聽同一段，按「停止」或另一個聲線的「試聽」可切換。試聽會暫停原本朗讀，不改變已選聲線。點左側名稱才會套用，新聲線從目前段落開頭播放。
4. Mili-TTS 只供中文使用。蘇晴、林溪是女聲，陸川是男聲，三者共用 mili-yomi-zh v2。NeuTTS 的原有男女聲、個人聲線及 Android 系統語音仍可選。個人聲線繼續由 NeuTTS 合成。
5. 內建兩種引擎與個人聲線可匯出整本 MP3，系統語音僅供播放。首次選用 Mili 聲線時會從 APK 複製必要模型，不需連線。
6. 選 NeuTTS 女聲、男聲或我的聲線，到「設定 → AI 中文破音字校正」。先用「同段試聽」聽原音，再開啟校正重聽。開關預設關閉，會保留上次選擇。開啟後以共用的 Mili-Yomi-ZH v2 協助選音，由原聲線合成，不必重新錄製。切換時清除舊緩衝並回到目前段落開頭，整本匯出沿用開始時的選擇。原本三個 Mili 聲線始終使用神經判讀，系統語音和其他語言維持原來設定。

Android 一般不允許直接降版。若要保留裝置資料，請勿解除安裝或清除應用程式資料。

[下載校正對照試讀本](試讀本-NeuTTS校正對照.txt) · [歷史版本 0.8](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/tag/v0.8)

## 客服 · Support

[hello@getlight.cc](mailto:hello@getlight.cc) · GetLight Games

## License

The original application code is available under the [MIT License](LICENSE). Mili-TTS, Mili-Yomi-ZH, NeuTTS, model weights, voice samples, runtime data, fonts and dependencies have their own terms. See [NOTICE.md](NOTICE.md) before redistributing. The MIT license does not grant rights to third-party materials or the GetLight Games brand.
