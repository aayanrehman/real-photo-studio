# Start here in a new session

Read this file, then [STATUS.md](STATUS.md) and [CHANGELOG.md](../CHANGELOG.md).

## State

- Build 9 is released. 146 tests pass. Nobody tested the app on a real phone.
- The app name is still "Real Photo Studio".

## Open questions for the owner

1. The name. Suggestion: Asli. Others: Khichik, Truframe, Sachcam. Do not rename the app before the owner selects one.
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