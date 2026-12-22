# Real Photo Studio

An Android camera app that directs you. It gives ideas, then checks light, position, pose and expression. It speaks in English or Hindi. It takes the photo when all is correct.

It is also a full camera: photo, video with a camera change while you record, Pro and Moon modes, QR codes, an editor, and direct share. You can turn the suggestions off.

**[See the app in your browser](https://aayanrehman.github.io/real-photo-studio/)** | **[Get the Android app](https://github.com/aayanrehman/real-photo-studio/releases/latest)** | **[Status](docs/STATUS.md)**

<img src="docs/screens/home.jpg" width="24%" alt="Home"> <img src="docs/screens/guided.jpg" width="24%" alt="Camera"> <img src="docs/screens/video-recording.jpg" width="24%" alt="Video"> <img src="docs/screens/edit-story.jpg" width="24%" alt="Editor">

## Folders

| Folder | Content |
| --- | --- |
| `app/.../director` | Decides what to say and when to take the photo |
| `app/.../camera` | Reads faces and light from the camera |
| `app/.../shoot` | Shoots, ideas, edits, share and storage |
| `app/.../ui` | Screens, colors and fonts |
| `app/src/test` | Tests |
| `design` | Design files and font licenses |
| `docs` | Status, sources, product ideas |

## Build

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The app file is `app/build/outputs/apk/debug/app-debug.apk`.

## Test on a phone

1. On the phone, set **USB debugging** to on.
2. Connect the phone to the laptop.
3. Run `.\gradlew.bat installDebug`.
4. Run `scrcpy` to see and control the phone from the laptop.

## Draw the screens without a phone

Run `.\gradlew.bat recordRoborazziDebug`. The images go to `app/build/screens`.
