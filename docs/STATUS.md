# Status

Date: 2026-12-22

## The app can

- Show ideas that work at this hour. It has 19 ideas: poses, outfits, light, places, expression.
- Guide 5 shoots: matrimony, LinkedIn, dating, everyday, passport.
- Speak in English or Hindi. It takes the photo when all is correct.
- Copy the pose of a photo that you select.
- Take usual photos: flash, timer, grid, zoom, tap to focus, brightness, 4:3 or tall 9:16.
- Record video. Pause it. Change the camera while it records. Turn the light or the microphone off.
- Record when you hold the button in Photo mode. Take a photo with a volume button.
- Read QR codes and UPI codes. It shows the receiver before you open them.
- Turn suggestions off, in the camera or in Settings.
- Start as the camera of the phone, if you select it.
- Change ISO, shutter, focus and color in Pro mode. Each control explains itself.
- Take the moon with a short exposure.
- Send a photo or video directly to Instagram, WhatsApp, Facebook, Snapchat, Telegram or X.
- Copy each new photo and video to the phone gallery. You can turn this off.
- Add looks, text, stickers and drawings. Edit light, contrast, warmth, color, crop and rotation. It does not change the face.

## Not tested

- We did not test the app on a real phone.
- The laptop tests draw the video screens. They do not record a video. Test the camera change first.
- The light and pose limits are first estimates.
- "Copy a photo" matches the size, height and turn of the face. It does not match the arms or the body.
- Moon mode takes one photo. It does not join many photos yet.

## Not in the app

- Direct Instagram and Facebook **Stories**. They need a Facebook App ID. The share buttons open the usual screen of each app.
- Face filters (AR lenses), video edit and night mode.
- Friends, chat and a feed. They need a server.
- Start from the lock screen.
- An outfit check with the camera. The app gives outfit ideas only.
- Three ideas have no example picture: evening light, noon shade, lamp.

## Next

1. Test on your phone.
2. Correct the limits.
3. Add direct Stories.
4. Add live filters and video edit.
5. Add the "Captured Real" proof and body pose.

## How it works

Camera frame → face and light data → one cue → voice → photo.

The rules are in `director/Director.kt`. Change the photos in `shoot/Shots.kt`.
