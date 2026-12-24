# Real Photo Studio

An Android camera app that directs you. It gives ideas, then checks light, position, pose and expression. It speaks in English or Hindi. It knows 8 types of photo: one person, two people, a group, a child, a pet, food, a product, a view. It scans the place and says what to change there. It takes the photo when all is correct, or you press the button. Then it signs the photo, so that anyone can [check](https://aayanrehman.github.io/real-photo-studio/verify/) that nobody changed it.

It is also a full camera: photo with an automatic night mode, video with a camera change while you record, Pro and Moon modes, QR codes, a paper scanner, an editor that changes the background, and direct share. You choose how the suggestions work: off, ask me, or auto.

**[See the app in your browser](https://aayanrehman.github.io/real-photo-studio/)** | **[Get the Android app](https://github.com/aayanrehman/real-photo-studio/releases/latest)** | **[Status](docs/STATUS.md)**

<img src="docs/screens/home.jpg" width="24%" alt="Home"> <img src="docs/screens/guided.jpg" width="24%" alt="Camera"> <img src="docs/screens/video-recording.jpg" width="24%" alt="Video"> <img src="docs/screens/edit-story.jpg" width="24%" alt="Editor">

## Folders

| Folder | Content |
| --- | --- |
| `app/.../director` | Decides what to say and when to take the photo |
| `app/.../camera` | Reads faces, bodies and light. Finds the best photo. Joins the moon photos |
| `app/.../proof` | Signs photos |
| `app/.../pay`, `alerts` | Payments (off now), moon and golden hour alerts |
| `app/.../shoot` | Shoots, ideas, edits, share and storage |
| `app/.../ui` | Screens, colors and fonts |
| `app/src/test` | Tests |
| `design` | Design files and font licenses |
| `docs` | Status, sources, product ideas |

## Build

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

The app file is `app/build/outputs/apk/release/app-arm64-v8a-release.apk`. For old 32-bit phones, use `app-armeabi-v7a-release.apk`.

## Test on a phone

1. On the phone, set **USB debugging** to on.
2. Connect the phone to the laptop.
3. Run `.\gradlew.bat installRelease`.
4. Run `scrcpy` to see and control the phone from the laptop.

## Draw the screens without a phone

Run `.\gradlew.bat recordRoborazziDebug`. The images go to `app/build/screens`.
