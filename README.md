# PureTTS: Offline Voice Reader

![PureTTS – Offline Voice Reader](GooglePlay/graphics/feature-en-US.png)

**[Download the Android APK · 0.8](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/download/v0.8/PureTTS-0.8.apk?download=1)** · [Releases & checksums](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases) · [繁體中文](#極簡聽書) · [Privacy policy](https://shoung.github.io/PureTTS-Offline-Voice-Reader/privacy.html)

A free Android book reader from GetLight Games. Open a book, listen with the screen off, and pick up where you stopped. No account, advertising, analytics SDK or Internet permission. Requires Android 10 or later and a 64-bit ARM processor. The APK includes the models for offline use.

## Reading and listening

- Open TXT, Markdown, DRM-free EPUB 2/3 or text-based PDF from the file picker or another app. Scanned PDFs need OCR first. Documents with complex layouts may not retain the original reading order.
- Scroll freely, return to the highlighted passage, switch to a dark page, jump through chapters, adjust speed from 1× to 2× or set a sleep timer.
- Tap the voice above the progress bar to preview and select voices. Chinese, English and Korean each have two built-in voices. Japanese, Vietnamese and additional languages use Android speech engines. Network voices may send text to their provider. Voice labels are grouped by region, then by gender when the engine identifies it. Other voices receive a number.
- The interface follows Android by default. Choose Traditional Chinese, Simplified Chinese, English, Japanese, Korean or Vietnamese under Settings → Interface Language.
- To export, select a built-in or personal voice, then open Settings → Export MP3. Choose a **new, empty** file. The app reads the full book from the beginning at normal speed. Output is mono, 24 kHz, 64 kbps (about 29 MB per hour). Playback pauses while exporting. Cancellation can leave an empty file. Export only material you have the right to use.
- Voice Cloning Test is optional. Record yourself reading the displayed Mandarin sentence for about 5–8 seconds. Compare the original and synthesized samples, then apply the profile to Chinese reading. Only one local profile is stored. Do not impersonate another person, deceive others or create harmful content. [Report a voice issue](https://github.com/shoung/PureTTS-Offline-Voice-Reader/issues/new) without posting private text, audio or identity information.

## Install and build

Download the APK above on your phone and open it with Android's package installer. To update an existing GetLight Games build, install over it to keep local books and progress. Version 0.8 uses Android version code 8 and package `tw.listen.pocket`.

[Build instructions](BUILDING.md) · [Test instructions](tests/README.md) · [Third-party notices](NOTICE.md)

## 極簡聽書

[下載 Android 安裝檔](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/download/v0.8/PureTTS-0.8.apk?download=1) · [隱私權政策](https://shoung.github.io/PureTTS-Offline-Voice-Reader/privacy.html)

極簡聽書是擎光遊戲 GetLight Games 製作的免費 Android 閱讀器。支援 Android 10 以上的 ARM64 裝置。內建語音可以直接離線使用，不需註冊。舊版請直接覆蓋安裝，以保留書本、個人聲線和進度。

1. 開啟 TXT、MD、無 DRM 的 EPUB 或可選取文字的 PDF。掃描影像需要先做 OCR。
2. 點進度條上的聲線試聽或切換。中文、英文、韓文各有一組內建女聲和男聲。日文、越南文等使用 Android 系統語音，連網聲線可能把文字傳給服務商。
3. 點齒輪設定睡眠定時、切換介面語言，或在「聲音克隆測試」用自己的聲音建立中文聲線。請勿冒用他人身分。
4. 選內建或個人聲線，點「匯出 MP3」，指定新檔案即可從第一段匯出整本書。匯出期間可以取消，取消後儲存位置可能留下空檔案。請只匯出有權使用的內容。

## 客服 · Support

[hello@getlight.cc](mailto:hello@getlight.cc) · GetLight Games

## License

The original application code is available under the [MIT License](LICENSE). NeuTTS, model weights, voice samples, runtime data, fonts and dependencies have their own terms. See [NOTICE.md](NOTICE.md) before redistributing. The MIT license does not grant rights to third-party materials or the GetLight Games brand.
