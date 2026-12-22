# Real Photo Studio

An Android camera app that directs you. It gives ideas, then checks light, position, pose and expression. It speaks in English or Hindi. It takes the photo when all is correct.

**[See the app in your browser](https://aayanrehman.github.io/real-photo-studio/)** | **[Get the Android app](https://github.com/aayanrehman/real-photo-studio/releases/latest)** | **[Status](docs/STATUS.md)**

<img src="docs/screens/home.jpg" width="24%" alt="Home"> <img src="docs/screens/guided.jpg" width="24%" alt="Camera"> <img src="docs/screens/pro.jpg" width="24%" alt="Pro mode"> <img src="docs/screens/ideas-outfits.jpg" width="24%" alt="Ideas">

## Folders

| Folder | Content |
| --- | --- |
| `app/.../director` | Decides what to say and when to take the photo |
| `app/.../camera` | Reads faces and light from the camera |
| `app/.../shoot` | Shoots, ideas, edits and photo storage |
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
