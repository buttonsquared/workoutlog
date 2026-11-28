# Workout Log (iOS)

Native iOS workout tracker built with **SwiftUI** and **SwiftData**.

## Features

- **Carry-Over Rotation Schedule**: Define your workout days (e.g., Day A, Day B, or more) and weekly training days (e.g., Tue, Thu, Sun). Sessions alternate in order and only advance when completed — if you miss Tuesday's Day A, Thursday automatically becomes Day A and Sunday becomes Day B.
- **Per-Exercise Weight Progression Rules**:
  - **Every Workout**: Increase weight (e.g., +5 lbs) after every session rated *Went Well*.
  - **Every N Weeks**: Increase after at least N calendar weeks have elapsed since the last weight change and the latest session went well; *Hold* or *Reduce* resets the timer.
  - **Manual**: Carries over the previous session's weight and remembers any manual overrides.
- **Fast In-Gym Logging**: Shows each exercise's sets/reps and prescribed weight, supports inline weight overrides (`-`/`+` or numeric keypad), and 1-tap rating (**Went Well**, **Hold**, **Reduce -10%**) with a live preview of next session's weight.
- **Custom Warm-ups**: Per exercise, add any number of warm-up sets as *Empty Bar × reps* or *% of working weight × reps* (e.g., Bar ×10, 50% ×5, 75% ×3), or use the one-tap preset. Each warm-up shows its actual weight as you edit, and a preview lists every set you'll do. Percent sets round to the exercise's increment and never go below the bar weight (set in Program › Defaults, default 45 lbs).
- **Guided Sets with Rest Timer**: Tap **Go** on an exercise during a workout to step through warm-ups, then working sets, one at a time. Tapping **Done — Next Set** starts a rest countdown with **+30s** and **Skip Rest**. Warm-up and working sets have separate rest times per exercise, and both default to 3:00. The screen stays awake while you're on it. **Cancel** returns to the workout, and **Finish** takes you back to rate the exercise.
- **Rest Alarm**: When a rest ends, a notification with sound fires even if the app is in the background or the phone is locked. Allow notifications on first use. It uses the standard notification sound, so it is silent when the phone's ring/silent switch is off (you still get the banner and a vibration).
- **History**: Finished workouts are grouped by month, with a color-coded result for each. Tap one to see its duration, exercise count, and each exercise's weight and rating.
- **Automatic Rounding & Units**: Defaults to `lbs` rounded to the nearest `5 lbs`, configurable globally or per exercise (`2.5 lbs`, `1 lb`, or `kg`).

## Design

Every screen uses one native iOS style: grouped gray backgrounds, rounded white cards, small bold caps section labels, status icons (green check / blue dot / empty circle), large rounded numbers for weights and timers, and a full-width blue primary button at the bottom. It follows the system colors, so dark mode works automatically.

## Getting Started

1. Open `WorkoutLog.xcodeproj` in Xcode.
2. Select an iPhone Simulator (or your device) and press **Run (⌘R)**.
3. On first launch, tap **Start with Sample A/B Program** to explore immediately, or build your own program from scratch.
4. To add a warm-up, go to **Program**, tap an exercise, and use the **Warm-up** and **Rest Timer** sections.

Running on a physical iPhone requires a signing team (Signing & Capabilities in Xcode). With a free Apple ID team, the installed app expires after 7 days and needs to be reinstalled.

## Running Unit Tests

- In Xcode: press **⌘U** to run `WorkoutLogTests` (logic) and `WorkoutLogUITests` (screens). The UI tests launch the app with `-uiTesting`, which uses a throwaway in-memory store and skips the notification prompt, so they never touch real data. They take about 2 minutes.
- From the command line (pure Swift core engine, including the warm-up and set-plan logic in `WorkoutLog/Core/SetPlan.swift`): `swift test`
