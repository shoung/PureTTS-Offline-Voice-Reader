# Credits and third-party terms

GetLight Games licenses its original Android application source and build scripts under the [MIT License](LICENSE). The following components retain their own terms. The app icon, calligraphy, illustration and names are project branding. Do not imply endorsement by the authors.

- Mili-TTS Mandarin voices, Mili Yomi v2 and Chibi runtime. See [Apache 2.0](engine/mili/LICENSE), [notices and build changes](engine/mili/NOTICE.txt) and [third-party licenses](engine/mili/THIRD_PARTY.txt). The neural weights are unmodified.
- NeuTTS Mini 1 by Neuphonic. The [model license](models/LICENSE) is the NeuTTS Open License 1.1 and contains commercial-use conditions. See the [model notices](models/THIRD_PARTY_NOTICES.md) and [repository notices](models/THIRD_PARTY_NOTICES.hf-model-repo.md), including the voice encoder attribution. The neural weights are unmodified.
- NeuTTS v2.0.0 runtime. See [runtime license](engine/licenses/NeuTTS-LICENSE.txt), [third-party notices](engine/THIRD_PARTY_NOTICES.md), [individual license files](engine/licenses/) and [build changes](engine/BUILD.md). Android integration builds an ARM64 CPU-only runtime with ICU data, three CPU tiers, Japanese disabled in the native engine, and telemetry disabled.
- Six original encoded stock voices. Mei and Wei (Mandarin), Amelia and Oscar (English), Minji and Junho (Korean). See the [upstream credits, recording identifiers and preprocessing notes](engine/licenses/VOICES.md) for Google FLEURS and Common Voice. The app changes display names only. These files are not MIT-licensed application code.
- [Noto Serif TC](app/src/main/assets/OFL.txt), SIL Open Font License.
- [PDFBox Android and Bouncy Castle](engine/pdf/NOTICE.txt). [Apache License 2.0](models/Apache-2.0.txt).
- [Jump3r 1.0.5](engine/mp3/NOTICE.md), an unmodified Java port of LAME under [LGPL 2.1 or later](engine/mp3/LGPL-2.1.txt). The [corresponding source archive](engine/mp3/jump3r-1.0.5-sources.jar) is included here and in the APK. For a modified library, follow the relinking instructions in the notice and update the pinned library checksum in build.py.

The release includes the above notices under assets/licenses and the font license in assets/OFL.txt. The app does not grant rights to books, recordings, likenesses or any other material a reader supplies.
