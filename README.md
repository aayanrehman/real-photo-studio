# Real Photo Studio

An Android camera app that directs you. It checks light, position, pose and expression. It speaks in English or Hindi. It takes the photo when all is correct.

Read [docs/STATUS.md](docs/STATUS.md) first.

## Folders

| Folder | Content |
| --- | --- |
| `app/.../director` | Decides what to say and when to take the photo |
| `app/.../camera` | Reads faces and light from the camera |
| `app/.../shoot` | The four photos, and photo storage |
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
