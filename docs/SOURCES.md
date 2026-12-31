# Sources

## In the app

| Source | Use | License |
| --- | --- | --- |
| AndroidX, CameraX, Jetpack Compose | Camera and screens | Apache-2.0 |
| Google ML Kit face, pose (beta), image labels and barcode | Face, head angle, smile, eyes, body, things in the room, QR codes | Google ML Kit terms (free, not open source) |
| Google ML Kit object detection, selfie segmentation (beta), subject segmentation (beta), document scanner | The main thing in the picture, the new background, the paper scanner | Google ML Kit terms (free, not open source) |
| [Depth Anything V2 Small](https://huggingface.co/onnx-community/depth-anything-v2-small), ONNX version | The 3D shape of own poses. The phone downloads it one time | Apache-2.0 |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) 1.22.0 | Runs the depth model on the phone | MIT |
| [contentauth/c2pa-android](https://github.com/contentauth/c2pa-android) 0.1.2 | "Captured Real" signature | Apache-2.0 or MIT |
| [Bouncy Castle](https://www.bouncycastle.org) | The certificate of the phone | Bouncy Castle License (MIT type) |
| Google Play Billing | Payments (off now) | Android SDK terms (free, not open source) |
| [Haze](https://github.com/chrisbanes/haze) | Glass blur | Apache-2.0 |
| [Lucide](https://lucide.dev), Android package by Composables | Icons (shadcn/ui uses the same set) | ISC |
| [Roborazzi](https://github.com/takahirom/roborazzi), Robolectric | Draw screens in tests | Apache-2.0, MIT |
| [Unsplash Lite Dataset](https://github.com/unsplash/datasets) | The photos that trained the light model. No photo is in the app. See [TRAINING.md](TRAINING.md) | [Unsplash Dataset Terms](https://github.com/unsplash/datasets/blob/master/TERMS.md): training for business use is allowed |
| [PyTorch](https://github.com/pytorch/pytorch) | Trained the light model on GitHub. It is not in the app | BSD-3-Clause |
| Anek Devanagari | Font (English and Hindi) | OFL (files in `design/licenses`) |
| [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) | Made the recordings of the guide (voices af_heart, am_michael, bf_emma). The model is not in the app | Apache-2.0 |
| [faster-whisper](https://github.com/SYSTRAN/faster-whisper) | Checks the recordings on GitHub. It is not in the app | MIT |

## In the iPhone version (`docs/iphone`)

| Source | Use | License |
| --- | --- | --- |
| [MediaPipe Tasks Vision](https://github.com/google-ai-edge/mediapipe) 0.10.35 and its models (pose lite, face landmarker, BlazeFace full range, selfie multiclass) | Face, body and person shape. Do not use 1.x: it sends use data to Google | Apache-2.0 |
| [ONNX Runtime Web](https://github.com/microsoft/onnxruntime) 1.20.1 | Runs the depth model. Users report [too much memory use](https://github.com/microsoft/onnxruntime/issues/26827) on iOS 26 with later versions | MIT |
| [Depth Anything V2 Small](https://huggingface.co/onnx-community/depth-anything-v2-small), ONNX version | The 3D shape of own poses | Apache-2.0 |
| [Lucide](https://lucide.dev) 1.96.0 | Icons | ISC, some MIT |

## For reference

No code from these is in the app now.

| Source | Possible use | License |
| --- | --- | --- |
| [google/jetpack-camera-app](https://github.com/google/jetpack-camera-app) | Video and camera change. We used the same CameraX method, not the code. | Apache-2.0 |
| [android/socialite](https://github.com/android/socialite) | Chat, camera and media in a social app | Apache-2.0 |
| [burhanrashid52/PhotoEditor](https://github.com/burhanrashid52/PhotoEditor) | Text, stickers and drawing | MIT |
| [T8RIN/ImageToolbox](https://github.com/T8RIN/ImageToolbox) | Many filters and image tools | Apache-2.0 |
| [androidx/media](https://github.com/androidx/media) | Video edit: trim, join, effects | Apache-2.0 |
| [GrapheneOS/Camera](https://github.com/GrapheneOS/Camera) | QR codes, privacy | MIT |
| [android/camera-samples](https://github.com/android/camera-samples) | Camera examples | Apache-2.0 |
| [FossifyOrg/Camera](https://github.com/FossifyOrg/Camera), [open-video-editor](https://github.com/devhyper/open-video-editor) | Ideas only. **Do not copy the code**: GPL would control our license. | GPL-3.0 |
| [google-ai-edge/mediapipe-samples](https://github.com/google-ai-edge/mediapipe-samples) | Face filters | Apache-2.0 |
| [meta/astryx](https://github.com/meta/astryx) | Web pages. It is for React, not for Android. | MIT |
| [ui-ux-pro-max-skill](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) | Design checks | MIT |
| [asd-ste100-skill](https://github.com/danyuchn/asd-ste100-skill) | Short, clear docs | MIT |

The check page loads [@contentauth/c2pa-web](https://github.com/contentauth/c2pa-js) 0.17.5 (MIT) from esm.sh. We used [c2patool](https://github.com/contentauth/c2pa-rs) to test the signature. The formula for the full moon is from Jean Meeus, *Astronomical Algorithms*.

shadcn/ui is for the web. We wrote its component style again in `ui/Components.kt`. No shadcn/ui code is in the app.

The `agy` agent (Gemini) made the color, font and motion direction, and the older example people (`p_*`, `b_*`, `c_*`) and the moon in `res/drawable-nodpi`. OpenAI Codex made the newer example people (`s_*`). The people are not real. We drew the background scenes `bg_*` with code.

The masks in `app/src/test/resources/masks` are from the [MediaPipe](https://github.com/google-ai-edge/mediapipe) selfie model (Apache-2.0). Only the tests use them.

We made the 3D pose outlines (`o_*.webp`) from our own example photos, with [Depth Anything V2 Small](https://huggingface.co/onnx-community/depth-anything-v2-small) (Apache-2.0) and the MediaPipe multiclass selfie model. Another project lists that model as Apache-2.0. We did not find the license page from Google. The models are not in the app. The tool is in `design/outlines`.
