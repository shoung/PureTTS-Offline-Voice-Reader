# Third-party notices: NeuTTS Mini 1

NeuTTS Mini 1 is under the [NeuTTS Open License 1.0](LICENSE). The files in this repository also contain the following, each under its own licence.

## Qwen3-TTS (Apache License 2.0)

Parts of [Qwen3-TTS](https://huggingface.co/Qwen/Qwen3-TTS-12Hz-1.7B-Base), Copyright 2026 Alibaba Cloud, are in three of the model files:

| File | What it holds from Qwen3-TTS | Changes |
| --- | --- | --- |
| `neutts-voice-encoder-q8_0.gguf` | the encoder of [Qwen3-TTS-Tokenizer-12Hz](https://huggingface.co/Qwen/Qwen3-TTS-Tokenizer-12Hz) | converted to GGUF and quantised to 8 bits |
| `neutts-decoder-q8_0.gguf` | the two quantiser output projections of Qwen3-TTS's 12 Hz speech tokenizer | unchanged; the file adds an inverse computed from them |
| `neutts-backbone-q8_0.gguf` | Qwen3-TTS's text tokenizer (vocabulary and merges) | unchanged; used only to count tokens for the length limit |

The voice encoder file is Qwen3-TTS's encoder as a whole, and the whole file is under the Apache License 2.0. In the other two files, only the parts listed are.

These parts are licensed under the Apache License, Version 2.0. The full text is in [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt), and at <https://www.apache.org/licenses/LICENSE-2.0>. They are distributed on an "AS IS" basis, without warranties or conditions of any kind.

## Open JTalk's dictionary (BSD 3-Clause)

The folder `japanese` holds Open JTalk's dictionary 1.11 (the NAIST Japanese Dictionary and UniDic), unchanged. Its copyright notices and licence are in [japanese/COPYING](japanese/COPYING).

## Voice recordings (CC BY 4.0 and CC0 1.0)

The built-in voices are not in this repository: they come with the `neutts` package. Each is a short excerpt of one recording, encoded by the model.

| Recordings | Voices | Licence |
| --- | --- | --- |
| [FLEURS](https://huggingface.co/datasets/google/fleurs), Google | 20 of the 22 voices. Some recordings were first cleaned with [NVIDIA NemotronLabs RE-USE](https://huggingface.co/nvidia/NVIDIA-NemotronLabs-RE-USE). | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| [Mozilla Common Voice](https://commonvoice.mozilla.org) | `amelia` and `oscar` | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) |

[VOICES.md](https://github.com/neuphonic/neutts/blob/main/neutts/voices/VOICES.md) names each recording and says which were cleaned.
