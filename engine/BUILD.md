# NeuTTS Mini 1 Android 原生函式庫

0.9 版（版本代碼 10）由擎光遊戲 GetLight Games 修改中文語音前端。tools/build_neutts_yomi.py 以本機上游 zh_g2p.cpp 產生修改副本，保留正規化後的位置，並為經使用者啟用的中文朗讀提供逐字拼音回呼。無法對應、低信心或詞典未知的候選保留原讀音。語音參考逐字稿及建立聲線程序維持原路徑。修改來源見 engine/mili/neutts_yomi.inc 及 assisted_sink.inc，輸出位在 engine/optimized/arm64-v8a/yomi。

## 來源與授權

- 官方來源 https://github.com/neuphonic/neutts ，標籤 v2.0.0，提交 79e7b13ae74996e6883f3b716d037cafda5a306a。
- ggml 子模組提交 d9fe7bff3d2bf4d077e25c654486d02c321734aa。
- ICU 78.3 官方原始碼封存 SHA-256 為 3a2e7a47604ba702f345878308e6fefeca612ee895cf4a5f222e7955fabfe0c0。
- NeuTTS 授權原文位於 licenses/NeuTTS-LICENSE.txt。第三方授權與聲明位於 licenses/。上游 README 將授權稱為 1.1，但此版本的 LICENSE 原文標示 v1.0，散布時應檢視實際授權條款。
- 中文音色與逐字稿直接取自上游 wei、mei、hao。來源、授權及資料集資訊見 licenses/VOICES.md。

## 建置方式

使用 Android NDK r28c、CMake 3.31.6 與 Ninja 1.12.1，目標 arm64-v8a、API 24。使用靜態 C++ 執行階段，關閉日文及遙測。使用上游 baseline CPU backend。完整 ICU 資料直接以 .incbin 嵌入，取代上游預設需要執行主機 icupkg 的精簡資料流程。

工作區的 native-build/neutts 為上游原始碼。native-build/icu-src/icu 為已核對的 ICU 原始碼。native-build/configure_icu_cross.py 記錄了 ICU 交叉編譯的 CMake 調整。native-build/run_configure_ascii.py 記錄了 CMake 設定參數。Windows 建置時需使用 ASCII 路徑，否則 CMake 可能異常終止。

建置輸出經 NDK 的 llvm-strip --strip-unneeded 精簡。ELF 為 AArch64，所有 LOAD 段對齊 0x4000。動態相依僅 libc.so、libm.so、libdl.so。此產物尚需搭配合法取得的模型權重，在 Android 裝置進行實際合成驗證。

## 三層 CPU 版本

engine/optimized/arm64-v8a/libneutts.so 使用上游的 CPU 分層與 HWCAP 執行期選擇。baseline 使用編譯器的預設 arm64 指令集，a11 使用 armv8.2-a+fp16，a13 使用 armv8.2-a+fp16+dotprod。三個 ggml CPU 靜態庫各自重新命名符號後連結。建置流程記錄於 native-build/build_tiers.py。

相較於 engine/lib/arm64-v8a/libneutts.so 的單一 baseline，三層版本會依裝置能力選擇 CPU 程式碼。小米 13T 是否實際選到 a13 及其速度仍須在裝置上確認。兩者的 27 個公開符號完全相同。三層版本的 LOAD 段皆為 16 KB 對齊，動態相依僅 libc.so、libm.so、libdl.so。
