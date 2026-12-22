# Status

Date: 2026-12-22

## The app can

- Guide four photos: portrait, formal, candid, full length.
- Check light, position, pose and smile.
- Speak in English or Hindi.
- Take the photo when all is correct.
- Save the photos to the phone gallery.

## New

- Glass panels on the home, camera and review screens.
- A body outline shows where to stand.
- A live checklist: light, position, pose, look.
- A button turns the voice off.

## Not tested

- We did not test the app on a real phone.
- The light and pose limits are first estimates.
- The full-length photo checks the face only. It does not check the body.

## Next

1. Test on your phone.
2. Correct the limits.
3. Add the "Captured Real" proof.
4. Add body pose.

## How it works

Camera frame → face and light data → one cue → voice → photo.

The rules are in `director/Director.kt`. Change the photos in `shoot/Shots.kt`.
