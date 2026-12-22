# Sources

## In the app

| Source | Use | License |
| --- | --- | --- |
| AndroidX, CameraX, Jetpack Compose | Camera and screens | Apache-2.0 |
| Google ML Kit face detection and barcode scanning | Face, head angle, smile, eyes, QR codes | Google ML Kit terms (free, not open source) |
| [Haze](https://github.com/chrisbanes/haze) | Glass blur | Apache-2.0 |
| [Lucide](https://lucide.dev), Android package by Composables | Icons (shadcn/ui uses the same set) | ISC |
| [Roborazzi](https://github.com/takahirom/roborazzi), Robolectric | Draw screens in tests | Apache-2.0, MIT |
| Anek Devanagari | Font (English and Hindi) | OFL (files in `design/licenses`) |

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
| [contentauth/c2pa-android](https://github.com/contentauth/c2pa-android) | "Captured Real" signature | Apache-2.0 |
| [google-ai-edge/mediapipe-samples](https://github.com/google-ai-edge/mediapipe-samples) | Full body pose, face filters | Apache-2.0 |
| [meta/astryx](https://github.com/meta/astryx) | Verification web page. It is for React, not for Android. | MIT |
| [ui-ux-pro-max-skill](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) | Design checks | MIT |
| [asd-ste100-skill](https://github.com/danyuchn/asd-ste100-skill) | Short, clear docs | MIT |

shadcn/ui is for the web. We wrote its component style again in `ui/Components.kt`. No shadcn/ui code is in the app.

The `agy` agent (Gemini) made the color, font and motion direction, and the example people and the moon in `res/drawable-nodpi`. The people are not real.
