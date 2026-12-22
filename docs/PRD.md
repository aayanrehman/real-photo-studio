# AI Photographer App — Product Document

Oct 31, 2026 · @Rehan

## Vision & positioning

**Real Photo Studio:** an AI-directed photoshoot on your phone that produces genuine, verified-real profile photos for the moments that matter, starting with Indian matrimony profiles.

**Why this positioning.** Market research in November 2026 changed the plan:

- Camera coaching is becoming a free phone feature: Pixel 10 ships [Camera Coach](https://bgr.com/1945387/pixel-10-camera-coach-google-photos-ai-editing), and Apple is adding a [Siri camera mode in iOS 27](https://www.mobileworldlive.com/?p=502714)
- Pose-only apps struggle: [Superpose](https://www.artiverse.ca/superpose-turns-ai-into-a-personal-photo-posing-coach/) raised $2.2M yet had about 22,000 downloads
- People pay for outcomes with stakes: [AI dating-photo and headshot apps](https://app.acquire.com/startup/ji8h5gcd85-profitable-ai-photo-saas-portfolio-1-56m-ttm-revenue-350k-sde-88-gross-margin) earn about $1.56M a year, but they sell fake, AI-generated photos

**The gap.** Nobody sells guided, *real* photos with proof that they are real. Matrimony platforms lean heavily on the primary profile photo, and [fake profiles](https://newsable.asianetnews.com/india/married-woman-slams-bharatmatrimony-after-her-photo-features-in-fake-elite-profile-internet-reacts-watch-shk-smkgkz) are a known problem.

| Area | Examples | What they lack |
| --- | --- | --- |
| Built-in phone coaches | Pixel Camera Coach, iOS 27 Siri mode | Generic tips; no profile outcome, no proof of authenticity |
| AI dating and headshot generators | Many small apps | Fake photos that families and platforms distrust |
| Pose apps | [Posei](https://apps.apple.com/app/id6763751241), [PoseMe](https://apps.apple.com/us/app/id6747888457), Superpose | Pose only; mostly iPhone; no camera control |
| Moon and night apps | [MoonCatcher](https://apps.apple.com/gr/app/mooncatcher/id948090890?l=el), NightCap | Single-purpose |

**Our position.** Real camera + AI director + "Captured Real" verification, in Hindi and regional languages. Android-first for India, then iOS for global dating and headshots.

## Target users & monetization

People need profile photos at specific moments, so the main product is a one-time profile pack; a yearly plan serves repeat users, and the camera tools stay free to bring people in.

**Segments, in launch order**

1. Indian singles and their families building profiles on Shaadi.com, BharatMatrimony and regional matrimony sites
2. Dating-app users who want real, attractive photos (global, iOS)
3. Job seekers needing LinkedIn and résumé headshots
4. Anyone needing passport, visa or ID photos

**Pricing**

| Product | Price | What you get |
| --- | --- | --- |
| Free | ₹0 | Moon mode, pro camera settings, basic pose tips: the viral hook |
| Profile pack | ₹399–₹499 one-time (about $29 on global iOS) | One guided 15-minute shoot, 4–5 verified-real photos: traditional, formal, casual, full-length |
| Pro yearly | ₹999/year | Unlimited refresh shoots, new styles, copy this photo, all packs |
| Platform partnership | Negotiated (later) | Matrimony and dating platforms pay to show or verify the Captured Real badge |

**Revenue scenarios** (estimates; Google Play keeps 15%)

| Scenario | Downloads a year | Who pays | Average spend | Gross | After Google's 15% |
| --- | --- | --- | --- | --- | --- |
| Modest, India only | 5 lakh | 2% (10,000 people) | ₹450 | about ₹45 lakh | about ₹38 lakh |
| Good, India + global iOS | 30 lakh | 4% (1.2 lakh people) | ₹900 | about ₹10.8 crore | about ₹9.2 crore |

**Benchmarks.** Meitu, the closest large company, has [19.83M paying subscribers](https://macaubusiness.com/paying-subscribers-hit-a-record-high-of-19-83-million/) at a [6.5% subscription rate](https://gna.org.gh/2026/08/meitu-2026-interim-results-ai-applications-for-productivity-continue-to-break-new-ground-as-net-profit-grows-39-5-yoy/); Spotify, the largest consumer subscription, has [306M](https://newindustryfocus.com/articles/spotify-adds-six-million-subscribers-as-q3-revenue-rises-16). A billion paying users is not a realistic target; tens of thousands to a few lakh paying users is a strong business. India earns about [$0.03 per download](https://techcrunch.com/2026/04/22/indias-app-market-is-booming-but-global-platforms-are-capturing-most-of-the-gains/), so the iOS version matters for revenue.

## Feature set

The guided profile shoot is the paid product; everything else either feeds it or brings people in.

**Paid core: the guided profile shoot**

- Location finder: picks the best spot at home by light and background
- Outfit coach: checks clothes on camera ("wear the plain blue shirt, not the checked one")
- Voice director in Hindi and regional languages: pose, expression, chin, hands
- Auto-capture when pose and light are right, plus best-shot pick
- Profile pack output: traditional, formal, casual, full-length
- Copy this photo: match a reference photo's pose, framing and light

**Captured Real verification (unique)**

- Every photo signed at capture with the open C2PA content-credentials standard
- Anyone can check that the photo came from a camera and was not AI-generated or face-swapped
- Only honest edits allowed (brightness, crop); heavy edits remove the badge
- Shareable verification link to add to a matrimony or dating profile

**Free growth tools**

- Moon mode and sky pack, made for viral reels
- Pro camera settings with explain mode
- Solo mode and friend director for everyday photos
- Full moon and golden hour alerts

**Later**

- Dating, LinkedIn and passport/visa packs
- Occasion packs (Diwali, weddings), seller mode, group mode
- Verification API for partner platforms

## MVP scope

Version 1 proves one thing: people will pay ₹399 for a guided, verified-real matrimony photo pack.

| Feature | v1 | Later |
| --- | --- | --- |
| Guided matrimony shoot: location, outfit, pose, auto-capture | Yes | Dating, LinkedIn, passport packs |
| Captured Real signing + verification link | Yes | Partner verification API |
| Copy this photo | Yes (Pro) |  |
| Voice director | English + Hindi | Other regional languages |
| Manual camera control + auto scene settings | Yes |  |
| Moon mode (free) | Yes | Stars, fireworks |
| Solo mode, friend director |  | v1.1 |
| Profile pack + yearly plan (Google Play Billing) | Yes |  |
| iPhone version |  | Around month 6, for global dating and headshots |

**Launch goal:** 300 paid profile packs within 90 days of release.

## Tech stack & architecture

A native Kotlin app, so the camera gets full Camera2 control; everything real-time runs on the phone for zero per-frame cost.

*Diagram: Real-time work stays on the phone; the cloud serves only Pro (app architecture · on-device and cloud)*

+ Phone sensors · Camera2 preview frames · Gyro + accelerometer
+ On-device AI · ML Kit scene labels · MediaPipe pose · OpenCV moon disc
+ Decision engine · Scene presets · Pose match score · Placement + hold tips
+ Camera control · ISO, shutter, focus, WB · Zoom, burst, stacking
+ User guidance · Hindi + English voice · Overlays, auto-capture
+ Cloud (Pro only) · Firebase Functions · Vision AI: copy this photo · Play Billing
+ Phone sensors → On-device AI
+ On-device AI → Decision engine
+ Decision engine → Camera control
+ Decision engine → User guidance
+ Cloud (Pro only) → Decision engine

Only copy-this-photo and billing touch the network; scene, pose and moon detection run on the phone at preview speed.

| Layer | Choice | Why |
| --- | --- | --- |
| Language + UI | Kotlin, Jetpack Compose | Android's standard; Claude Code writes it well |
| Camera | Camera2 API (CameraX for simple preview) | Full manual ISO, shutter, focus, RAW |
| On-device AI | ML Kit, MediaPipe Pose, OpenCV | Free, fast, works offline |
| Verification | Open-source C2PA SDK (c2pa-rs) + a simple verify page | Signs photos at capture; anyone can check them |
| Voice | Android TextToSpeech | Built-in Hindi and English voices |
| Backend | Firebase Auth, Analytics, Crashlytics, Cloud Functions | Free tier; keeps API keys off the phone |
| Payments | Google Play Billing Library | One-time packs and yearly plan |
| Dev setup | Windows + Android Studio + Claude Code + Git | Matches your laptop; no Mac needed |

## Moon mode & auto-settings logic

Each scene maps to a starting preset, then the app fine-tunes from the live histogram. Values below are starting points to tune on real devices.

| Scene | ISO | Shutter | Focus | Other |
| --- | --- | --- | --- | --- |
| Full moon | 50–100 (sensor minimum) | 1/250–1/500 s | Locked at infinity | Spot metering on the disc, max optical zoom, burst of 20–30 frames |
| Indoor portrait | 200–800 | 1/60–1/125 s | Face tracking | Warm WB, suggest moving toward window light |
| Outdoor day | 50–100 | Auto, ≥ 1/250 s | Face or centre | Watch highlights; HDR bracket if sky clips |
| Low light, handheld | Up to 3200 | ≥ 1/30 s | Continuous | Multi-frame noise reduction |
| Night sky (tripod) | 800–1600 | 4–15 s | Infinity | Only when the gyro says the phone is still |

**Moon mode flow**

1. Detect a bright round disc on a dark background (OpenCV circle detection on the preview).
2. Switch to the telephoto lens if present; zoom until the moon fills about a third of the frame.
3. Apply the preset, then lower exposure until the brightest pixels stop clipping.
4. Wait for the gyroscope to show the phone is steady, or prompt "rest the phone on a surface".
5. Shoot a burst, align the frames, keep the sharpest 30–50%, stack and sharpen.

**Device check:** at first launch, read the Camera2 hardware level. Phones that report LEGACY or LIMITED get guided mode instead of full manual control.

## Build plan with Claude Code

About 15 weeks part-time: one validation week, then phases that each end with something testable on your phone.

1. **Validate (week 0):** direct 10 people's matrimony photo shoots over a video call, then ask if they'd pay ₹399. Build only if 3 or more say yes.
2. **Setup (week 1):** Android Studio, Git and Claude Code on Windows; repo, `CLAUDE.md`, empty Kotlin + Jetpack Compose app.
3. **Camera core (weeks 2–4):** Camera2 preview, manual ISO/shutter/focus/WB/zoom, JPEG and RAW capture, device capability check.
4. **Scene engine + moon mode (weeks 5–7):** ML Kit labels + histogram presets; moon disc detection, exposure lock, burst + stacking.
5. **Guided profile shoot (weeks 8–10):** location finder, outfit coach, MediaPipe pose matching, Hindi + English voice, auto-capture, pack output.
6. **Captured Real (week 11):** C2PA signing at capture, verification link page.
7. **Copy this photo + billing (weeks 12–13):** cloud vision call via Firebase Cloud Functions, one-time pack and yearly plan, paywall.
8. **Beta and launch (week 14):** 20+ testers on varied phones, crash reporting, store listing, release.

**Working with Claude Code**

- Give it one phase at a time with clear acceptance criteria
- Ask it to write unit tests for the settings logic and stacking math
- Commit after every working step so you can roll back
- Test every build on a real phone; the emulator can't simulate camera hardware well

## Budget

The MVP costs about ₹2,200 one-time plus about ₹1,800 a month during development, assuming you already own a Windows laptop and an Android phone.

| Item | Cost | Type | Notes |
| --- | --- | --- | --- |
| Claude Pro (includes Claude Code) | $20 (\~₹1,800) | Monthly | Upgrade to Max 5x ($100) only if you keep hitting limits ([pricing](https://chudi.dev/blog/claude-pro-vs-max)) |
| Google Play developer account | $25 (\~₹2,200) | One-time |  |
| Android Studio, ML Kit, MediaPipe, OpenCV | ₹0 | — | Free, on-device |
| Firebase (auth, analytics, crash reports) | ₹0 | Monthly | Free tier; Cloud Functions need the pay-as-you-go plan, which keeps a free quota |
| Cloud vision AI for copy-this-photo | Per use | Monthly | Pro-only, so paying users cover it; measure real cost in beta |
| Apple developer account | $99/year | Deferred | Only when building the iPhone version |

**Cost controls**

- Keep all real-time work on-device: zero per-frame cost
- Rate-limit cloud features per user per day
- Use friends' phones for device testing instead of buying test phones

USD to INR at about ₹88; prices from the linked source as of late 2026.

## Maintenance & Android updates

Android ships one major version a year; the app absorbs it through its design plus a 1–2 week update cycle each year.

**Built to absorb changes**

- Jetpack libraries first (CameraX, Compose, ML Kit), which Google keeps compatible across versions
- Raw Camera2 used only for manual controls, behind our own camera interface, so a breaking change touches one file
- Check device capabilities (manual ISO, RAW, telephoto), never Android version numbers; this also handles Samsung, Xiaomi and Vivo differences
- Support roughly the last 6–7 Android versions, where Camera2 is mature

**Yearly routine**

1. When the new Android beta arrives, run the app on the beta emulator.
2. Read Google's behaviour-changes page; have Claude Code make the fixes.
3. Raise the target version before Google Play's yearly deadline.

Libraries are updated every 1–2 months in small steps, with Renovate or Dependabot opening the updates automatically.

**Catching problems in the field**

- Firebase Crashlytics groups crashes by Android version and phone model
- Staged rollouts: 10% of users first, then everyone
- Firebase Test Lab runs the app on many real devices within a free daily quota

## Go-to-market

Mostly free, content-led marketing: the product creates shareable before-and-after results, and money goes only to channels proven to bring paying users.

**Phase 1: before launch (validation weeks)**

- Turn the 10 validation shoots (with permission) into "studio photo vs. home shoot" Instagram Reels and YouTube Shorts
- One-page waitlist site so people can sign up to get the app first
- WhatsApp channel with weekly matrimony photo tips in Hindi

**Phase 2: launch (first 3 months)**

| Channel | What we do | Cost |
| --- | --- | --- |
| Short videos | 3–4 a week in Hindi and English: matrimony glow-ups, biodata photo mistakes, moon shots on full-moon nights | ₹0 |
| Micro-influencers | Wedding, fashion and grooming creators with 10k–100k followers | Free packs or ₹2,000–₹5,000 per video |
| Referral program | "Gift a friend a free shoot, get one free" | A free pack per referral |
| Built-in badge | Every verification link shows "Captured Real with \[App name\]" | ₹0 |
| Marriage bureaus and matchmakers | Local bureaus, community groups and matchmakers recommend the app | ₹100 commission per sale |
| Play Store search | App name and listing use "matrimony photo", "biodata photo", "shaadi photo", with a Hindi listing | ₹0 |

**Phase 3: paid ads, only after proof**

Once the share of downloads that pay is known, test Instagram and Google ads at about ₹500 a day. Keep a channel only if a paying customer costs under about ₹150, so a ₹399 pack still leaves profit.

**Timing.** Indian wedding season (roughly November to February) is when matrimony activity peaks. Use the current season for validation and audience building, and launch before the next one starts.

**Budget:** ₹0–₹20,000 for the first 3 months, mostly micro-influencers.

## Risks & next steps

The biggest risk is that people won't pay for photos; validate with real people before building.

| Risk | Mitigation |
| --- | --- |
| Google and Apple ship free camera coaching | Don't sell coaching; sell the profile outcome + verification, in a matrimony niche they won't build |
| People won't pay for photos | 10-person manual validation before any code |
| Platforms don't recognise the badge yet | Own verification page first; approach a matrimony platform after 1,000 users |
| Limited manual control on budget phones | Capability check at launch; guided mode fallback |
| Privacy of personal photos | Processing on the phone; uploads only for opt-in copy this photo |

**Next steps**

- [ ] Run the 10-person manual validation shoot
- [ ] Draft the matrimony pack: shot list, outfit and pose guides
- [ ] Install Android Studio and Claude Code; start camera core
- [ ] Shortlist 2 regional matrimony platforms to approach after launch
