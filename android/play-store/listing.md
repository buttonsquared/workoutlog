# Google Play Console Submission Guide — Rock Hard!

Account: `buttonsquared@gmail.com` (Personal account, Account ID: `5338861570521834296`)  
Package ID: `com.buttonsquared.workoutlog`  
Release Bundle: `android/app/build/outputs/bundle/release/app-release.aab`

---

## 1. Create App
- **App name** *(10 / 30 chars)*: `Rock Hard!`
- **Default language**: `English (United States)`
- **App or game**: `App`
- **Free or paid**: `Free`

---

## 2. Main Store Listing
- **App name** *(10 / 30 chars)*:
  `Rock Hard!`
- **Short description** *(79 / 80 chars)*:
  ```
  Carry-over strength rotation, auto weight progression, warm-ups, and rest alarm
  ```
- **Full description** *(1,468 / 4,000 chars)*:
  ```
  Rock Hard! is a clean, focused strength-training tracker built for lifters who want automatic weight progression without clutter, accounts, or subscriptions.

  CARRY-OVER ROTATION SCHEDULE
  Set up your workout rotation (such as Day A / Day B, Push / Pull / Legs, or any custom split) and pick your weekly training days. Sessions alternate in order and only advance when completed — miss Tuesday's Day A, and it automatically waits for you on Thursday instead of skipping ahead.

  FLEXIBLE WEIGHT PROGRESSION
  Configure each exercise to progress the way you actually train:
  • Every Workout — bump weight automatically after every session rated Went Well
  • Every N Weeks — increase weight on a multi-week schedule; Hold or Reduce resets the timer
  • Manual — carry over your last weight and adjust whenever you're ready
  • Automatic Plate Rounding — defaults to lbs rounded to the nearest 5 lbs, customizable globally or per exercise (5, 2.5, or 1 in lbs or kg)

  CUSTOM WARM-UPS & GUIDED REST TIMER
  Build warm-up ramps per exercise using Empty Bar or % of working weight (with a one-tap Bar ×10, 50% ×5, 75% ×3 preset) and preview every exact weight before you lift. Tap Go during your workout to step through warm-ups and working sets one at a time, with separate warm-up and working rest timers, +30s extension, and a Clock-style background alarm when rest is over.

  FAST IN-GYM LOGGING
  Adjust weights inline with -/+ buttons or the keypad, tap Went Well, Hold, or Reduce (-10% deload), and immediately see your prescribed weight for next session. Review every completed session in a clean monthly history view.

  100% PRIVATE & ON-DEVICE
  No sign-up, no cloud tracking, no ads, and no analytics. Your training program and workout history stay on your phone.
  ```
- **App icon (512×512 PNG)**: `android/play-store/app-icon-512x512.png`
- **Feature graphic (1024×500 PNG)**: `android/play-store/feature-graphic-1024x500.png`
- **Phone screenshots**: Upload 2–6 Android screenshots (Today, Active Workout, Rest Timer, Program, Warm-up Editor, History).
- **App category**: `Health & Fitness`
- **Contact details**:
  - Email: `buttonsquared@gmail.com`
  - Website: `https://buttonsquared.github.io/workoutlog/`

---

## 3. App Content Declarations
- **Privacy Policy URL**: `https://buttonsquared.github.io/workoutlog/privacy.html`
- **App access**: **All functionality is available without special access** (no login required).
- **Ads**: **No, my app does not contain ads**.
- **Content rating (IARC)**: Answer "No" to all sensitive content categories → **Everyone / PEGI 3**.
- **Target audience**: `18 and over` (or `13–15, 16–17, 18 and over` — avoids Families policy requirements).
- **News / COVID-19 / Financial / Government apps**: **No**.
- **Health apps**: Select **Activity and fitness** (general fitness / workout logging; not medical).
- **Data safety**:
  - Does your app collect or share any of the required user data types? → **No**
  - All workout data is stored strictly locally on-device in Room/SQLite.

---

## 4. Permission Declarations (Prompted on Upload)
- **Foreground service (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)**:
  - Use case: Plays the looping rest-timer alarm sound on the Alarm audio stream when a between-set rest countdown completes while the user is in another app or the phone is locked, with an immediate "Stop Alarm" button in the notification.
- **Exact alarm (`SCHEDULE_EXACT_ALARM`)**:
  - Use case: Schedules the user-initiated between-set workout rest timer so the alarm rings at the exact second the rest period finishes, even in Doze mode.

---

## 5. Upload & Release (Personal Account)
1. Go to **Testing › Closed testing** → Create/manage a track (e.g. *Closed testing - Alpha*).
2. Click **Create new release** → accept **Google Play App Signing** → upload `android/app/build/outputs/bundle/release/app-release.aab`.
3. Release name: `1.0 (1)` — Release notes: `Initial Android release of Rock Hard! workout tracker.`
4. Add your tester list (at least **12 testers opted in for 14 consecutive days** for a personal account).
5. Submit for review, and once the 14-day closed test completes, click **Apply for production**.
