# Building PureTTS 0.9 for Android on Windows

## Mili-TTS and local builds

The published 0.9 APK includes the same NeuTTS assets as 0.8. To restore all
four additional GGUF files and the NeuTTS data from the verified release package,
run `python tools/restore_assets.py PureTTS-0.9.apk`. The build 10
package also provides the matching `engine/optimized/arm64-v8a/yomi/libneutts.so`.
To build this library from source, follow the three-tier native build below,
map the checkout to the original Y: build path and run
`python tools/build_neutts_yomi.py`. This compiles a modified copy of the
Mandarin frontend, reuses the existing native archives, and retains the
unchanged earlier library separately. If needed, obtain
the three standalone Mandarin Q8_0 voices and the Q8_0 yomi from the
[pinned weights](https://huggingface.co/kevinzhow/mili-tts/tree/5e3e9c79d4d21f04d1265e3c804919a327c05246)
and place them in `models/mili`. The packaging script pins all four checksums.

The local archive `engine/mili/libchibi_tts_ffi.a` can be reused without
compiling Rust again. For a fresh build, use Rust 1.97.1 and the
`aarch64-linux-android` target. On an ASCII build path, run
`python tools/build_mili.py` with cargo on PATH. On Windows with a Unicode
project path, use the portable GNU toolchain under `.build/mili09`
with RUSTUP_HOME set to its rustup directory, CARGO_HOME to its cargo
directory, host `x86_64-pc-windows-gnu` and the same Android target.
Run `./tools/rebuild_mili.ps1` in PowerShell. It temporarily maps an unused
drive to pass an ASCII sysroot to the host linker. The source script
checks out pinned Chibi and Mili revisions into the build folder and
uses the neural-yomi feature. The JNI code validates the sample rate and
WAV header and requires the neural model before returning a usable engine.

The application uses the Android SDK directly, Java 8 source, Python 3.10+,
and a JDK with `javac`, `java`, `jarsigner` and `keytool` on PATH.
JDK 21 was used for the original build. No Gradle installation is required.

## SDK and tools

Install Android SDK Command-line Tools from
https://developer.android.com/studio#command-line-tools-only .
Using `sdkmanager`, install `platforms;android-36`,
`build-tools;35.0.0`, `ndk;28.2.13676358` and `cmake;3.31.6`.
Accept the Android SDK licenses through `sdkmanager --licenses`.
Copy the installed build-tools directory to `.build/sdk/android-15`,
the platform directory to `.build/sdk/android-36`, the NDK directory
to `.build/sdk/android-ndk-r28c` and the CMake directory to
`.build/sdk/cmake`. The CMake directory must contain `bin/ninja.exe`.
The name android-15 is the archive directory name of build-tools 35.0.0.

The platform archive is available directly from
https://dl.google.com/android/repository/platform-36_r02.zip .
Its SHA-256 is
`37607369a28c5b640b3a7998868d45898ecb777565a0e85f9acf36f29631d2e`
and its SHA-1 matches Google's SDK repository metadata
`2c1a80dd4d9f7d0e6dd336ec603d9b5c55a6f576`.
Download bundletool 1.18.2 from
https://github.com/google/bundletool/releases/download/1.18.2/bundletool-all-1.18.2.jar
to `.build/bundletool-all-1.18.2.jar`.
SHA-256 `378b5434cd1378bef6b2bc527b8c7f0ff2584b273830335bce54d6d0813c8584`.

## Runtime inputs from the 0.9 release

The quickest way to get the exact native library, language data and weights
is to download [PureTTS-0.9.apk](https://github.com/shoung/PureTTS-Offline-Voice-Reader/releases/download/v0.9/PureTTS-0.9.apk?download=1).
Run `python tools/restore_assets.py PureTTS-0.9.apk` at the repository root.
The script verifies the APK hash and extracts only the build inputs.
It never installs or executes the APK. To build the runtime from source
instead, see below. You may also obtain the language data from the matching
upstream checkout. Keep the model, runtime, data and font licenses intact.

Provide the three model files in `models/`. The backbone and decoder
are from the public mirror revision
https://huggingface.co/sivasub987/nekospeak-neutts-mini-1/tree/f39d1476439bb32058841e0c0c30831088ed7ffe .
The voice encoder is from
https://huggingface.co/JRufer/neutts-mini-1/tree/1d5e0b2f0a472761d0b1b4727b63cde357b13bd0 .
Keep the model license and notice files in `models/` as well.
`build.py` verifies the SHA-256 of each model before packaging.
Review the applicable model license before redistribution.

PDFBox Android 2.0.27.0 and Bouncy Castle 1.72 are in `engine/pdf/`.
The original artifacts are available from Maven Central at
https://repo.maven.apache.org/maven2/com/tom-roush/pdfbox-android/2.0.27.0/
and https://repo.maven.apache.org/maven2/org/bouncycastle/ .
The exact binary hashes are pinned in `build.py`.

The MP3 encoder is jump3r 1.0.5 from
https://repo.maven.apache.org/maven2/de/sciss/jump3r/1.0.5/ .
Place the binary and source JARs in `engine/mp3/`. Their SHA-256 values
are `89a5894eee514f9e86a61f01d59b2665af6eddcc25b01accc86514bae16f0054`
and `bbd353fcb01d6192b7faf00939cbb4f65e31c6911de4972007af0dd9775614e9`.
The LGPL text is in `engine/mp3/LGPL-2.1.txt`. Retain the source and
license notices when distributing.

The six encoded stock voices and their transcripts come from NeuTTS
v2.0.0, commit `79e7b13ae74996e6883f3b716d037cafda5a306a`, under
`neutts/voices/` in https://github.com/neuphonic/neutts .
Their source and licensing details are in `engine/licenses/VOICES.md`.
Other runtime input hashes are recorded in `engine/SHA256SUMS.txt`.

## Rebuilding the native runtime

The packaged runtime is `engine/optimized/arm64-v8a/libneutts.so`.
To rebuild it from public source, use an ASCII-only workspace path.
Windows users can map the workspace to an unused drive with `subst`
and run the commands from that drive. Install Git and the SDK tools above.

1. Clone https://github.com/neuphonic/neutts into `native-build/neutts`,
   check out `79e7b13ae74996e6883f3b716d037cafda5a306a`, and initialize
   its submodules recursively. The ggml submodule commit is
   `d9fe7bff3d2bf4d077e25c654486d02c321734aa`.
2. Download
   https://github.com/unicode-org/icu/releases/download/release-78.3/icu4c-78.3-sources.tgz .
   Verify SHA-256
   `3a2e7a47604ba702f345878308e6fefeca612ee895cf4a5f222e7955fabfe0c0`
   and extract it under `native-build/icu-src/` so that
   `native-build/icu-src/icu/source/data/in/icudt78l.dat` exists.
   The archive's top-level directory is `icu`.
3. Run `python tools/configure_icu_cross.py` once on the fresh checkout.
   This uses the complete ICU data archive for cross-compilation.
4. Run `python tools/build_native_tiers.py`. It builds and seals the
   baseline, FP16 and dot-product CPU tiers with NDK r28c, links the
   runtime and strips the result into the path above. Review the log at
   `native-build/tiers-build.log`. Native builds can take considerable time.

The native build uses API 24 and static libc++. The packaged Java app
requires API 29. Check ELF LOAD segments with the NDK's `llvm-readelf -l`;
each must have 0x4000 alignment or greater. Native binary hashes can vary
with build paths and tool versions. Record new hashes and retain all
applicable upstream notices if distributing a rebuilt runtime.

## Signing and packaging

Keep the original identity for updates. Only on a new, independent project
without an existing key, create a signing identity with the JDK. Use a unique password
and save just its text in `.build/signing/pass` (UTF-8 without BOM).
Keep both files private and outside version control.

```powershell
New-Item -ItemType Directory -Force .build/signing
keytool -genkeypair -storetype PKCS12 -keystore .build/signing/reader.p12 -alias reader -keyalg RSA -keysize 3072 -validity 10000
```

Builds signed with a different key cannot update the published application.
For local experiments, use a separate emulator or device.

Run `python build.py` from the repository root. It creates
`PureTTS-0.9-yomi-test.apk` and leaves earlier packages intact. Optional `--bundle` also
creates `PureTTS-0.9-yomi-test.aab`. APK signing is checked with
apksigner and 16 KB alignment with zipalign. The AAB uses the same
certificate, requests 16 KB native-library alignment, and is checked by
bundletool validate. Bundletool also generates local APK splits and
estimates compressed download size. The build fails if its maximum
estimate exceeds 200,000,000 bytes. Play Console remains authoritative
for the actual download size and policy checks.
