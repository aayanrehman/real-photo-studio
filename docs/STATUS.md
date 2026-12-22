# Status

Date: 2026-12-22

## The app can

- Show ideas that work at this hour. It has 19 ideas: poses, outfits, light, places, expression.
- Guide 5 shoots: matrimony, LinkedIn, dating, everyday, passport.
- Speak in English or Hindi. It takes the photo when all is correct.
- Copy the pose of a photo that you select.
- Take usual photos: flash, timer, grid, zoom, tap to focus, brightness.
- Change ISO, shutter, focus and color in Pro mode. Each control explains itself.
- Take the moon with a short exposure.
- Keep photos in a private gallery. Share, save, edit or delete them.
- Edit light, contrast, warmth, color, crop and rotation. It does not change the face.

## Not tested

- We did not test the app on a real phone.
- The light and pose limits are first estimates.
- "Copy a photo" matches the size, height and turn of the face. It does not match the arms or the body.
- Moon mode takes one photo. It does not join many photos yet.

## Not in the app

- Video.
- An outfit check with the camera. The app gives outfit ideas only.
- Three ideas have no example picture: evening light, noon shade, lamp.

## Next

1. Test on your phone.
2. Correct the limits.
3. Add the "Captured Real" proof.
4. Add body pose.

## How it works

Camera frame → face and light data → one cue → voice → photo.

The rules are in `director/Director.kt`. Change the photos in `shoot/Shots.kt`.
