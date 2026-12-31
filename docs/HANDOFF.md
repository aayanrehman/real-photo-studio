# Start here in a new session


## Now (2026-12-31)

1. Android: build 39 is the newest (the trained light, the light ideas, the timer in the Guided mode, no outline and no reference photo on the camera). The virtual phone also taps an idea and checks that the photo gets it. The tester got the links by email on 2026-12-31. Wait for the answer. No real Android phone has run the trained light yet. On the virtual phone, the light of one photo takes 2 to 6 seconds. The 3D shape takes about 20 seconds on the virtual phone. The speed on a real phone is not known. Release the next build only when the owner says "send". The main folder can have changes of a different agent (agy) in `Voice.kt`, `TalkTest.kt` and the manifest, from before build 30. They are not in the release. Ask the owner before you use or remove them.
2. iPhone: the web app, with the same new features, is online at https://aayanrehman.github.io/real-photo-studio/iphone/. The user tests it on their iPhone. Wait for the result, then repair. See "iPhone version" below.
3. The name is open. The owner likes the feel of "Asli": a wide social app where things are real, against the wrong use of AI. The tester got a new list by email on 2026-12-26: Asli, Asliyat, Sachmuch, Hubahu, Sabut, Realsies, Unfaked, Ungenerated, Humanmade, Wasthere, Swearsies. Trademarks and domains are not checked. After the choice, change the app label, the share text, the README, the website and the pictures.
4. The smeared photo from the tester: we never saw it. Ask for it again.
5. Make `docs/readme/poses.jpg` again. It shows the old outline. The repository has no LICENSE file. Ask the user which one.

## iPhone: photos, profile, settings

`js/you.js` has the You tab. Each photo goes into the app at once (IndexedDB stores `photos` and `files`); "Retake" deletes it. A web page cannot write to Photos: the user must tap "Save Image" in the menu of the iPhone. Only a real app can save alone. That needs an Apple Developer account (the owner must buy it). GitHub has Mac computers that can build it. There are no accounts; the profile is only on the phone.

## Camera assistant

The owner asked for it on 2026-12-30: suggestions before the photo, with a movement that shows the work.

- The owner changed the plan on 2026-12-30: the light is the main thing, "the job of a professional photographer". The pictures are only a reference library, with no outline on the live picture. The outline is a setting (`shape3d`, off).
- iPhone: `js/light.js` has all of the light. `readLight` measures in stops, `planLight` finds the smallest setting that brings the picture into the range, and `measure` checks the result. `grade` (JavaScript) and the shader in `Studio` do the same work. Keep them the same. The live picture and the photo use the same shader.
- The owner did not like the first version (2026-12-30): a sun on the picture, moving controls, and a small change on each photo. Do not add these again. Good light gets no change. The only movement is the real new picture that replaces the real old one.

- The place can change at any moment. The photo freezes the frame of the press, measures that frame, and gets its own light (`develop` in `js/app.js`, `Tuner.final`). The live picture follows a new place in about one second. During the timer the light follows too, but the frame stays. A light set by hand is for one place, and a clearly different light ends it. "Reset" and "Undo" stay.

### The light ideas

- The owner asked for it on 2026-12-30: good light must not only say "good". `ideasFor` (`js/ideas.js`, `camera/Ideas.kt`) gives three full sets of settings for the place. `LightTest` checks that both apps give the same numbers. The method is in [TRAINING.md](TRAINING.md).
- An idea never starts alone. It stays until the user taps it again, or until the light is clearly different. The photo then uses exactly the settings of the idea.
- The ideas are in a low row at the bottom for 9 seconds, so that the face stays visible. Then it is a small button, "Ideas".
- There is no reference photo on the camera screen, in both apps (the owner, 2026-12-30). The user sees it on the page of the pose, before the camera.

### The trained model

All facts about the training, the scores and the limits are in [TRAINING.md](TRAINING.md).

`js/look.js` runs a small model (13,000 numbers, 35 KB, about 10 ms). It gives exposure, face light, shadows, highlights, warmth, contrast and color together. `planTrained` in `js/light.js` then stops each change that goes too far, with the rules below. Without the model, the rules work alone.
- It learned from finished photos in the Unsplash Lite Dataset. The owner accepted the terms on 2026-12-30. Never publish the photos. The training is in `tools/look/train.py`. It runs when you push the branch `train/look` (workflow "Look model"). A change outside `docs` on `main` makes a new Android app.
- Version 1, on 3,064 photos of photographers that it never saw: the error of spoiled photos goes from 26.8 to 14.7 (0 to 255). A usual "auto" button gives 27.8. Good photos change by 3.9. It used exposure and contrast, and almost no color.
- Version 2 is live (`js/look-2.json`). It also uses face light, shadows, warmth and color. On 31 example photos, version 1 and version 2 leave these errors: dark 28.2 and 23.7, flat 19.4 and 18.9, too blue 11.8 and 7.8, dark and faded 12.5 and 10.5. All 31 good photos stay as they are.
- Version 2 does not repair a photo that is only too yellow, only faded, only too strong in color, or much too bright. It almost never uses highlights.
- Give each new model a new file name. An old `look.js` must never read a new model. `oneWay` in the file says that face light, shadows and highlights use a sigmoid.
- The groups for dark and light skin are small (26 to 28 photos each), so check them again with each version.
- Do not use the models of Image-Adaptive-3DLUT, PPR10K or Exposure. Their photos (MIT-Adobe FiveK, PPR10K) are only for research, and the Android app has a paywall.

### The rules of the light

The numbers are in `RULES` in `js/light.js`.
- Exposure is for the face. Zones IV to VI are for faces, from dark to light skin ([DSLR Cinema, chapter 3](https://www.oreilly.com/library/view/dslr-cinema/9780240815510/xhtml/ch03.xhtml), from a search result; read it before you change the rule).
- A dark face with bright points on the skin has good light, and stays as it is. This rule is ours, not from a source. It protects dark skin.
- The exposure stops when 1 % more of the picture becomes pure white. The face gets the rest, as with a reflector, up to 0.8 stop.
- Between the two sides of a face, 2:1 to 4:1 is a usual portrait ([Digital Photography School](https://digital-photography-school.com/lighting-ratios-to-make-or-break-your-portrait/)). [Google Portrait Light](https://research.google/blog/portrait-light-enhancing-portrait-lighting-with-machine-learning/) uses about 2:1. The app acts from 3.5:1.
- Three stops from dark to bright is flat, and four is normal ([Neil van Niekerk](https://neilvn.com/tangents/?p=1709)).
- Safari gives a web page zoom, white balance lock and torch, but no exposure (WebKit `MediaTrackCapabilities.idl`, read on 2026-12-30). So the exposure is a change of the pixels, 1.3 stops at most. `ImageCapture.takePhoto` could give a better photo than a video frame. Nobody has tried it on a real iPhone.
- Android has the same light: see "The light on Android" below. `ui/Tuned.kt` is the sign. `CameraScreen.tune` adds a change, and writes it in the log (tag `Tune`). `poseZoom` in `ui/Tips.kt` is the zoom for a pose, the same rule as `zoomFor` on the iPhone.
- All numbers are real. Do not add a graph or a "work" animation without real data.
- All changes are automatic, and the user can undo each one.
- What the user undoes or sets by hand stays as it is until the camera closes.

### The light on Android

- `FrameAnalyzer` gives a small color picture about three times in one second. `LightPlanner` in `camera/Light.kt` selects the light when the picture is calm, and again in about one second when the place changes. It works also during the timer.
- `AutoLight` still sets the exposure of the camera itself (light behind, white face). The model then measures the picture that comes from the camera. So the two do not work against each other.
- The photo has the last word. `light()` in `CameraScreen` finds the faces in the new photo, measures it, and `Develop.kt` changes all points with tables. In a guided burst, all photos get the same light. A long-press burst gets its light after the finger goes up.
- The live picture needs Android 13 (`RuntimeShader`). Older phones show the usual picture, and the photo gets the light.
- No model light: night mode, Pro, moon, video, "Ask me" and "Off", and after the user moves the brightness or taps "Undo".
- The settings are in the photo file (EXIF user comment, `LIGHT_NOTE`), and the C2PA signature says `c2pa.color_adjustments`. So the seal stays honest.
- There is no Light desk with sliders on Android. The user can undo the light, or use the editor.
- The scan line and the light graph are gone. The owner called them fake animation.

## Voices, poses and the seal

- **Voices.** `design/voices/make.py` reads the English lines from the code of both apps and records them with Kokoro-82M. It runs on GitHub: push the branch `voices` (workflow `voices.yml`). It records only new lines, and it adds the files to that branch. Merge that branch after it. The apps look for the longest known piece of each text (`pieces` in `Recordings.kt` and `voice.js`). If one word has no recording, the phone reads the text. So: after you change a line, record again.
- **Poses.** The words are in `Guides.kt` and `docs/iphone/js/guides.js`. Keep them the same. Each new pose needs a photo, an outline (`design/outlines`) and a measured face in `CoachTest`.
- **Seal.** `shoot/Seal.kt` and `docs/iphone/js/seal.js` draw the same seal. On Android, only a signed photo gets it, and only on a copy. The count is the number of photos that the user kept. Do not invent numbers.

## Own poses: the 3D outline

`camera/Depth.kt` runs Depth Anything V2 Small with ONNX Runtime. The app downloads the model (27 MB) one time, for the first own pose, and checks its SHA-256. `drawOutline` in `camera/PoseOutline.kt` is the same method as `design/outlines/draw.html`. The mask has only 256 points on a side, so `sharpen` moves its edge to the edge in the depth and in the photo. Without the internet, the outline has only the edge. `PoseBook.redraw` gives the 3D shape later. `OutlineSheetTest` draws a comparison with the built-in outlines (set `OUTLINE_RAW`). Keep ONNX Runtime at 1.22: newer versions are two times as large.

`opensFront` in `shoot/Guides.kt` selects the camera. The app remembers a change by the user for each pose (preferences `cameras`).

Read this file, then [STATUS.md](STATUS.md) and [CHANGELOG.md](../CHANGELOG.md).

## State

- Build 10 adds the poses, the four steps, the 3D outlines and the smaller app file. Build 11 adds the more exact scan, the automatic settings and the calm animation. Build 12 adds the new words and voices (`director/Talk.kt`, `Voice.kt`), the couple and group poses, and the filters. 232 tests pass. `camera/Selfie.kt` flips the pixels of a selfie; a mirror mark in the file is not sufficient, because other apps ignore it. Nobody tested the app on a real phone.
- The app name is still "Real Photo Studio".

- 15 example photos in New York (SoHo) style are in the app (`s_*`). The owner does not want many more. The older test photos are in `app/src/test/resources/photos`.

## Open questions for the owner


1. The name. See "Now". Do not rename the app before the owner selects one.
2. AI that makes new pictures (new scene from words, moving photo, object removal). It needs a paid server, and photos leave the phone.
3. Keep the product document (`PRD.md`) public or not.

4. The paid photos. Now they are traditional, formal and full length (`PAID_SHOTS` in `Plans.kt`). "Copy a photo" is free, but the PRD says Pro.

## Only the owner can supply

- Phone tests: a group, a pet, food, a new background, a sideways photo.
- Google Play Console, with the products `matrimony_pack` and `yearly`.
- Facebook App ID, for Stories.
- A trusted C2PA certificate.
- 10 to 20 people who agree to about 200 test photos.

## Decisions

- Suggestions have three levels: Off, Ask me, Auto. Tips must be specific to the place, not general.
- The light rule never uses the brightness of the skin alone.
- No Ultra HDR and no phone-brand camera modes now. They conflict with the signature or the live checks.
- Filters, styles, stickers, text and a new background remove the Captured Real badge.
- The badge needs the certificate of this phone and a camera source in all versions of the photo (`CapturedReal.owns`). C2PA data alone is not enough.
- Each pose has a 3D outline (`o_*.webp`), made from the depth of its example photo. The owner asked for it on 2026-12-24. A plain flat cutout looked strange to the owner. `design/outlines` makes the files. The outline stays at a fixed place, and a selfie mirrors it.
- Example photos show mixed people in street style. Indian clothes are a moderate part: only in "Weddings and festivals", and never first. `ContentTest` checks this.
- Automatic brightness compares the light without our own exposure change (`sceneEv`). Without this, the app reacts to itself.
- The owner does not want short commands that repeat ("Take a step back"). Add new sentences to `Talk.kt`. The owner wants few selfies and more poses for couples and groups. Photos for four more group poses are missing: steps for two, steps for four, a look at each other, three with a chair.
- The poses use fixed steps. The app only checks them. `CoachTest` checks that the framing accepts the example photo.
- The release has two app files: `real-photo-studio.apk` (64-bit) and `real-photo-studio-old-phones.apk` (32-bit).
- The paywall locks a photo, not a pack. The first photo of each pack is free.

## Build on the owner's laptop

The tools are in `%LOCALAPPDATA%\Programs\android-toolchain`. The laptop has 8 GB of memory: run one Gradle build at a time, then stop it.

```powershell
$env:Path = "C:\Program Files\Git\cmd;$env:Path"
$b = "$env:LOCALAPPDATA\Programs\android-toolchain"
$env:JAVA_HOME = "$b\jdk\jdk-21.0.13.1+2"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
& "$b\gradle\gradle-9.9.4\bin\gradle.bat" recordRoborazziDebug lintDebug --parallel --continue --console=plain -q
& "$b\gradle\gradle-9.9.4\bin\gradle.bat" --stop
```

- Screens go to `app/build/screens`. The preview page uses 822 px wide JPG copies in `docs/screens`.
- A push to `main` builds the app and makes a release. `gh` is in `$b\gh\bin`.
- Before a commit, look for secrets. The key template in `CapturedRealTest.kt` is not a secret.
## The release app is different from the debug app

- The release build removes code that looks unused. Builds 11 and 12 passed all tests, but the app closed at the start: the build removed constructors that Android calls by name (`WorkDatabase_Impl` and the ML Kit registrars).
- `app/proguard-rules.pro` keeps them. Check this file when you add or update a library.
- Build 14 opened, but it closed when the camera saw a person: the native body model (`libxeno_native.so`) finds Java classes by name, and the build had removed 234 of them. The rules now keep all of ML Kit.
- `scripts/start-test.sh` uses the release app on a virtual phone with a person in front of the camera: photo, scan, guided pose, front camera, video. GitHub does not publish a build that fails this test. The screens are in the artifact `screens`.

## Shape, light and voice (build 16)

- The photo camera always runs in 4:3. `PhotoShape` cuts the picture on the screen, and `setCropAspectRatio` cuts the photo. Do not start the camera again for a shape: that resets the zoom and the light.
- The marks and the outline use the full 3:4 picture, also when the screen shows a part of it.
- `camera/AutoLight.kt` moves the brightness in small steps, only when "Auto" is on. It stops when the user moves the brightness.
- `camera/NightStack.kt` compares blocks, not pixels. `NightFaceTest` checks that a head that moves does not smear.
- `Voice.say` waits for the end of a sentence. Only the newest words wait. Use `now = true` only for a direction such as "Stop".
- `scripts/start-test.sh` also checks the shape of the saved photos.

## Rewards

- `ui/Joy.kt` has the movements: `gives` (press), `pops` (a step is done), `arrives` (small picture), `Sparks`. All stop when the phone has animations off.
- A reward always follows something real: a kept photo, a finished step, a finished set. Do not show invented scores.
- `JoyTest` checks them. Set `JOY_FRAMES=1` to write all frames to `app/build/screens/joy`.

## Poses of the user

- `camera/ReferencePhoto.kt` (`readPose`) reads a picture. `poseFrame` puts the person in the middle of a 3:4 frame, because the guide expects that. A screenshot is taller and a film picture is wider.
- `camera/PoseOutline.kt` makes the 3D outline on the phone. See "Own poses: the 3D outline" above.
- `shoot/MyPoses.kt` (`PoseBook`) keeps three files for each pose in `files/poses`: JSON, picture, outline. The id starts with `mine-`. There is no server.
- A saved pose uses `Director`, not `Coach`, because it has no written steps.
- `MainActivity` accepts only `content:` pictures from other apps, and not from this app.
- A push to `qa/**` runs all tests and does not release. Only `main` releases.

- The build number is the GitHub run number. Runs on `qa/**` use numbers too, so the public builds can skip some (17 and 18 were tests).

- A push that changes only `docs/` or `.md` files does not make a build. The README pictures are in `docs/readme`. They have no app name in the headlines.

## iPhone version

- The web app is in `docs/iphone`. It has no build step. `js/brain.js` has the guide rules from Android, and `js/guides.js` has the poses. Change both when Android changes.
- When you replace a file in `vendor/`, give it a new path. Files there stay in the cache of the phone.
- Not tested on a real iPhone. Test first: camera start, camera change, Save, voice, add a pose. The largest risk is the memory when the user adds a pose.
