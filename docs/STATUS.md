# Status

Date: 2026-12-22

## The app can

**Guide**
- **Scan this place**: turn once in a circle. The app maps the light, the background, the colors and the things. Then it gives a plan for that place: light, background, clothes, pose. It shows you where to turn.
- Say what is wrong here, not general words: "Bright light behind you, on the left. Turn it off". A ring shows that light.
- Give a different solution when the first one does not help.
- Take the photo automatically, or only when you press the button. The "Auto" switch is next to the button.
- Guide 5 shoots: matrimony (5 photos), LinkedIn, dating, everyday, passport.
- Check light, position, head, shoulders, hands and feet. Check clothes and background for formal photos.
- Take 3 photos and choose the best. You can choose a different one.
- Speak in English or Hindi. Speak to you, or to a friend who holds the phone.
- Copy a photo: face, arms, distance and side of the light.
- Show 19 ideas: poses, outfits, light, places, expression.

**Suggestions: you decide**
- **Off**: a usual camera.
- **Ask me**: the app gives a tip and the reason. You tap "Use" or "Not now".
- **Auto**: the app changes the camera. One tap undoes it.
- Tips: light behind you, strong sun, mess behind you, brightness, flash, zoom, tall shape, Pro settings. After three times "no", a tip stops.
- The light rule does not use the brightness of the skin.

**Camera**
- Night mode: it turns on alone in a dark place. It joins 6 photos. One tap turns it off.
- Photo: flash, timer, grid, zoom, focus, brightness, 4:3 or 9:16, QR and UPI codes.
- Video: pause, light, microphone, and a camera change while it records.
- Pro: ISO, shutter, focus, color, RAW, and settings for the place.
- Moon: find the moon, set zoom and light, take 20 photos, join the sharpest 8.

**Captured Real**
- Sign each photo with a key in the phone (C2PA standard).
- Light, color and crop changes keep the badge. Stickers, text and strong looks remove it.
- [Check page](https://aayanrehman.github.io/real-photo-studio/verify/): anyone can check a photo. The photo stays on the device.

**More**
- Edit: looks, text, stickers, drawing, light, color, crop. It does not change the face.
- Share directly to Instagram, WhatsApp, Facebook, Snapchat, Telegram or X.
- Alerts for the full moon and for golden light on weekends.
- Keep a crash report on the phone. Only you can send it.

## Not tested

- **We did not test the app on a real phone.** Tests on the laptop check the rules and draw the screens. They do not run the camera, the scan, night mode, the signature on the phone, RAW, the moon photos, or payments.
- The limits for light, pose, clothes and place are estimates. No person measured them with real photos.
- The clothes check sees patterns and color. It does not know if a shirt is formal.

## Limits

- The app knows about 25 types of things, such as a shelf, laundry, plants or stairs. It can miss one. It does not know a window: it sees strong light, and the hour tells if it is a window or a lamp.
- Night mode needs a phone that you hold still for some seconds.

- The signature proves that a photo did not change. It does not prove who made it. For that, we need a certificate from a trusted company, and a server.
- Chat apps remove the signature from usual photos. Use "Send as a file".
- Payments are ready in the code, but off. Nothing is locked. They start when the products exist in Google Play.

## Not in the app

- Direct Instagram and Facebook **Stories**. They need a Facebook App ID.
- Face filters (AR lenses), and video edit.
- Friends, chat and a feed. They need a server.
- More languages, and packs for festivals.
- Three ideas have no example picture: evening light, noon shade, lamp.

## Next

1. Test on your phone.
2. Take about 200 photos of 10 to 20 people with different skin tones. Then correct the limits.
3. Choose the name.

## How it works

Camera frame → face, body, light, background and things → one cue → voice → photo → signature.

The rules are in `director/Director.kt`. The words for each situation are in `director/Around.kt`. The plan is in `director/RoomScan.kt`. The tips are in `ui/Tips.kt`. Change the photos in `shoot/Shots.kt`.
