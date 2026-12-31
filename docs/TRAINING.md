# How the app learned to set the light

Date: 2026-12-30. Model: version 2 (`look-2.json`). Android and iPhone use the same file.

## In short

- The app looks at the picture, as a photographer does. It then selects seven settings together: exposure, face light, shadows, highlights, warmth, contrast and color.
- It learned this from about 21,000 finished photos by photographers. We tested it on 3,000 other photos.
- It is small: 13,000 numbers, 35 KB. It runs on the phone. No photo leaves the phone.
- Good photos stay as they are. The app then says "No change".

## The photos

- We used the [Unsplash Lite Dataset](https://github.com/unsplash/datasets): 25,000 photos. Its [terms](https://github.com/unsplash/datasets/blob/master/TERMS.md) allow the training of models for business use. The owner accepted the terms on 2026-12-30.
- 4,271 of the photos have words for people. We put these first, and photos with a face count three times in the training.
- 20,716 photos were for the training. 3,064 photos were for the test. A photographer is in one group only. We removed photos without color.
- **Rules of the terms:** never publish the photos or their addresses. The photos stayed on the training computer of GitHub, and it deleted them after the work. Only the model and the scores left it.

## The training

1. Take a finished photo. It is the goal.
2. Make it worse with a random change, as a phone does in bad light: too dark, light from behind, flat, faded, too yellow or too blue. One photo in four stays as it is.
3. The model looks at the worse photo and selects the seven settings.
4. The script uses these settings and compares the result with the goal. Faces count four times.
5. Correct the model a little. Do this again for 60 minutes.

The model sees a picture of 45 x 60 points and a map of the faces. It also gets 21 numbers, such as the brightness and the color of the face. It has three small image layers and two number layers. A real setting is the answer, not a hidden filter. So the user can see and undo it.

The idea is from [Exposure](https://github.com/yuanming-hu/exposure) (MIT): learn real settings. [Image-Adaptive 3D LUT](https://github.com/HuiZeng/Image-Adaptive-3DLUT) showed that a very small model is sufficient. We used no code and no model from them. Their photos (MIT-Adobe FiveK), and the photos of [PPR10K](https://github.com/csjliang/PPR10K), are only for research.

## The limits on top

The model gives a wish. Then the app measures the result, and stops a change that goes too far. The rules and their sources are in [HANDOFF.md](HANDOFF.md), "The rules of the light".

- Exposure +1.3 at most. More light gives a photo with noise.
- Only 1 % more of the picture can become pure white.
- A face with good light does not become brighter. So dark skin stays dark skin.
- Neon and an evening keep their color.

## The ideas for good light

The trained model repairs. When nothing is wrong, it changes nothing. A photographer still has ideas for the place, so the app suggests three (since 2026-12-30). Rules make these ideas, not the training.

1. The app measures the place: evening, warm, strong light and shadow, colorful, gray, bright, or even.
2. Each kind of place has three ideas that fit, for example "Warm glow" first in gray light.
3. Each idea has a goal that the app can measure. "Deep and moody": 0.4 stop darker, 0.6 stop more distance from dark to bright, calmer color.
4. The app looks for the smallest settings that reach the goal. So the numbers are different in each place.
5. The limits stay: no white holes, no face that is too dark, exposure +1.3 at most. When the sky stops the exposure, only the face gets the rest.

The user taps an idea to use it, and taps again to go back. The goals are our own choice. We looked at them on 29 example photos, but no photographer tested them.

## The scores

The numbers show how far a photo is from the version of the photographer, from 0 to 255. Lower is better.

**On 3,064 photos of photographers that the model never saw**

| | Version 1 | Version 2 (harder test) |
| --- | --- | --- |
| Worse photos, before | 26.8 | 32.4 |
| Worse photos, after the model | **14.7** | **20.0** |
| Worse photos, after a simple "auto" button | 27.8 | 38.1 |
| Good photos, change by the model | 3.9 | 4.4 |

The two tests are different, so do not compare the columns.

**Both versions on the same 31 example photos of the app, with the limits**

| Problem | No change | Version 1 | Version 2 |
| --- | --- | --- | --- |
| Too dark | 57.5 | 28.2 | **23.7** |
| Dark and faded | 46.0 | 12.5 | **10.5** |
| Dark and yellow | 42.0 | 24.8 | **23.8** |
| Flat | 25.1 | 19.4 | **18.9** |
| Too blue | 11.7 | 11.8 | **7.8** |
| Good photo | 0 | 0 | 0 |

**Skin.** Version 2 on worse photos, how much brighter (+) or darker (−) the face is than in the photo of the photographer: darkest faces +2.3, dark +4.3, light +0.3, lightest −2.1. Each group has only 26 to 28 photos. Check this again with each new version.

## What it cannot do

- A photo that is only too yellow, only faded, or only too strong in color stays as it is. Such a photo can also be a style, for example at sunset.
- It does not repair a photo that is much too bright. The detail in pure white is lost.
- It almost never uses highlights.
- Very dark photos often get +1.3, because this is the limit.
- The problems in the training were made by a computer. Real bad photos from phones can be different.

## Where it is

| | iPhone | Android |
| --- | --- | --- |
| Model | `docs/iphone/js/look-2.json` | `app/src/main/assets/look-2.json` (the same file) |
| Runs the model | `js/look.js` | `camera/TrainedEye.kt` |
| Measures and limits | `js/light.js` | `camera/Light.kt` |
| Ideas for good light | `js/ideas.js` | `camera/Ideas.kt` |
| Live picture | `Studio` in `js/light.js` | `ui/LiveLight.kt` (Android 13 or newer) |
| Photo | the same shader | `camera/Develop.kt` |

`LightTest.kt` checks that both apps give the same settings, and that the photo is the same as the exact calculation.

## Train again

1. Change `tools/look/train.py`. `grade` in it must stay the same as in both apps.
2. Push the branch `train/look`. The workflow "Look model" first does a small try, then the full training (about 65 minutes).
3. Download the result "look": `look.json` (the model), `checks.json` (test answers), `report.json` (the scores).
4. Compare the new and the old model on the same photos. Use the new one only when it is better and good photos stay as they are.
5. Give the model a new file name, for example `look-3.json`. Change the name in `look.js` and `TrainedEye.kt`. An old app must never read a new model.
6. Copy `checks.json` to `app/src/test/resources/light/`.

You accept the terms of Unsplash when you train again.
