<p align="center">
  <a href="https://aayanrehman.github.io/real-photo-studio/"><img src="docs/readme/hero.jpg" width="100%" alt="You, on your best day. Three phones show the home screen and two guided poses with a green outline."></a>
</p>

<h1 align="center">Real Photo Studio</h1>

<p align="center">
  A camera app that directs you.<br>
  It finds a pose for the place, shows you where to stand, and takes the photo when all is correct.
</p>

<p align="center">
  <a href="https://github.com/aayanrehman/real-photo-studio/releases/latest"><img src="https://img.shields.io/badge/Get_the_Android_app-181208?style=for-the-badge&logo=android&logoColor=FFB938" alt="Get the Android app"></a>
  <a href="https://aayanrehman.github.io/real-photo-studio/iphone/"><img src="https://img.shields.io/badge/Try_it_on_iPhone-181208?style=for-the-badge&logo=apple&logoColor=FFB938" alt="Try it on iPhone"></a>
  <a href="https://aayanrehman.github.io/real-photo-studio/iphone/"><img src="https://img.shields.io/badge/Open_on_iPhone-181208?style=for-the-badge&logo=apple&logoColor=FFB938" alt="Open on iPhone"></a>
  <a href="https://aayanrehman.github.io/real-photo-studio/"><img src="https://img.shields.io/badge/See_it_in_your_browser-FFB938?style=for-the-badge" alt="See it in your browser"></a>
</p>

<p align="center">
  <a href="https://github.com/aayanrehman/real-photo-studio/actions/workflows/android.yml"><img src="https://github.com/aayanrehman/real-photo-studio/actions/workflows/android.yml/badge.svg?branch=main" alt="Test result"></a>
  <img src="https://img.shields.io/github/v/release/aayanrehman/real-photo-studio?label=release&color=1F4D3A" alt="Newest release">
  <img src="https://img.shields.io/badge/Android-9_or_newer-1F4D3A" alt="Android 9 or newer">
</p>

<br>

<p align="center">
  <img src="docs/readme/guide.jpg" width="49%" alt="Step into the outline. One instruction at a time, on the screen and by voice.">
  <img src="docs/readme/scan.jpg" width="49%" alt="Scan the place first. It finds the best light and the poses that fit.">
</p>
<p align="center">
  <img src="docs/readme/poses.jpg" width="49%" alt="Save any pose you like. The app makes the outline and keeps it.">
  <img src="docs/readme/group.jpg" width="49%" alt="Bring everyone. Poses for couples and groups, each with its own spacing.">
</p>
<p align="center">
  <img src="docs/readme/edit.jpg" width="49%" alt="Change the photo, not your face. New backgrounds, looks, text and crop.">
  <img src="docs/readme/moon.jpg" width="49%" alt="A full camera, too. Night, video, Pro and Moon.">
</p>

## Watch it work

<p align="center">
  <img src="docs/readme/demo.svg" width="100%" alt="The guide corrects a pose step by step: the place, the pose, one arm. Then the outline becomes green.">
</p>

## 23 poses, and yours

Each pose has a photo, a 3D outline, and its own steps for the place, the body, the hands and the face.

<p align="center">
  <img src="docs/readme/gallery.jpg" width="100%" alt="All 23 poses. Each card shows the photo on one side and the 3D outline on the other side.">
</p>

## What it does

| Feature | What you get |
| --- | --- |
| **Poses** | 23 poses for one person, two people and groups. Filter by occasion, people and style. |
| **Your poses** | Add a pose from your library, the camera, or another app. Use it again at any time. |
| **3D outline** | Move into the outline. A mark shows the part to correct. Green means that all is correct. |
| **Voice** | It speaks slowly, in English or Hindi. It says one thing at a time. |
| **Place scan** | Turn around once. The app reads the light, the background and the things around you. |
| **8 types of photo** | One person, two people, group, child, pet, food, product, view. Each has its own rules. |
| **Automatic settings** | It sets the light for the face and the shape for the pose. You can turn this off. |
| **Full camera** | Night, video up to 4K, Pro with RAW, Moon, filters, QR codes, paper scanner. |
| **Editor** | New background, looks, text, stickers, light and crop. It does not change your face. |
| **Captured Real** | The app signs each photo. [Anyone can check](https://aayanrehman.github.io/real-photo-studio/verify/) that nobody changed it. |

## Your photos stay on your phone

The phone reads the picture and does all the work. The app does not send your photos to a server. You decide when to share one.

## Install

### iPhone (first test version)

1. Open [this page](https://aayanrehman.github.io/real-photo-studio/iphone/) in Safari.
2. Tap Share, then **Add to Home Screen**.
3. Open it from the Home Screen.

It has the poses, the guided camera, the voice and your own poses. The other features are only in the Android app now.

### Android

1. Open the [newest release](https://github.com/aayanrehman/real-photo-studio/releases/latest) on your Android phone.
2. Download `real-photo-studio.apk`. For an old 32-bit phone, use `real-photo-studio-old-phones.apk`.
3. Open the file. If the phone asks, allow the install.

A new version installs over the old one. You keep your photos and poses.

**iPhone:** open [this page](https://aayanrehman.github.io/real-photo-studio/iphone/) in Safari. Tap Share, then **Add to Home Screen**. It has the poses, the guide, the voice, the photo mode and your own poses. The other parts are only on Android.

> [!NOTE]
> This is a test version. Before each release, GitHub runs all tests and opens the app on a virtual phone. Tests on real phones are in progress. See the [status](docs/STATUS.md) for the limits.

## Help us test

Did something look wrong? [Tell us here](https://github.com/aayanrehman/real-photo-studio/issues/new?template=feedback.yml). It takes one minute.

## How it works

1. The camera reads the face, the body, the light and the place.
2. The app selects the one thing that matters most now.
3. The voice and the outline show you how to correct it.
4. When all is correct, it takes the photo and signs it.

Built with Kotlin, Jetpack Compose, CameraX and ML Kit.

<details>
<summary><b>For developers</b></summary>

### Build

You need JDK 21 and the Android SDK.

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

The app file is `app/build/outputs/apk/release/app-arm64-v8a-release.apk`. For old 32-bit phones, use `app-armeabi-v7a-release.apk`.

### Test on a phone

1. On the phone, set **USB debugging** to on.
2. Connect the phone to the computer.
3. Run `.\gradlew.bat installRelease`.
4. Run `scrcpy` to see and control the phone from the computer.

### Draw the screens without a phone

Run `.\gradlew.bat recordRoborazziDebug`. The images go to `app/build/screens`.

### Folders

| Folder | Content |
| --- | --- |
| `app/.../director` | Decides what to say and when to take the photo |
| `app/.../camera` | Reads faces, bodies and light. Finds the best photo |
| `app/.../shoot` | Poses, ideas, edits, share and storage |
| `app/.../proof` | Signs photos |
| `app/.../pay`, `alerts` | Payments (off now), moon and golden hour alerts |
| `app/.../ui` | Screens, colors, fonts and motion |
| `app/src/test` | Tests |
| `design` | Design files and font licenses |
| `docs` | Website, status, sources, product ideas |

</details>

## More

[Changes](CHANGELOG.md) · [Status and limits](docs/STATUS.md) · [Sources and licenses](docs/SOURCES.md)

<sub>The people in the example photos are AI-made.</sub>
