# Workout Log (iOS)

Native iOS workout tracker built with **SwiftUI** and **SwiftData**.

## Features

- **Carry-Over Rotation Schedule**: Define your workout days (e.g., Day A, Day B, or more) and weekly training days (e.g., Tue, Thu, Sun). Sessions alternate in order and only advance when completed — if you miss Tuesday's Day A, Thursday automatically becomes Day A and Sunday becomes Day B.
- **Per-Exercise Weight Progression Rules**:
  - **Every Workout**: Increase weight (e.g., +5 lbs) after every session rated *Went Well*.
  - **Every N Weeks**: Increase after at least N calendar weeks have elapsed since the last weight change and the latest session went well; *Hold* or *Reduce* resets the timer.
  - **Manual**: Carries over the previous session's weight and remembers any manual overrides.
- **Fast In-Gym Logging**: Shows each exercise's sets/reps and prescribed weight, supports inline weight overrides (`-`/`+` or numeric keypad), and 1-tap rating (**Went Well**, **Hold**, **Reduce -10%**) with a live preview of next session's weight.
- **Custom Warm-ups**: Per exercise, add any number of warm-up sets as *Empty Bar × reps* or *% of working weight × reps* (e.g., Bar ×10, 50% ×5, 75% ×3). Percent sets round to the exercise's increment and never go below the bar weight (set in Program › Defaults).
- **Guided Sets with Rest Timer**: Tap **Go** on an exercise during a workout to step through warm-ups then working sets. Tapping *Done — Next Set* starts a rest timer (separate times for warm-up and working sets, default 3:00) with an alarm notification that fires even when you're in another app. Cancel any time to return to the workout and rate it.
- **Automatic Rounding & Units**: Defaults to `lbs` rounded to the nearest `5 lbs`, configurable globally or per exercise (`2.5 lbs`, `1 lb`, or `kg`).

## Getting Started

1. Open `WorkoutLog.xcodeproj` in Xcode.
2. Select an iPhone Simulator (or your device) and press **Run (⌘R)**.
3. On first launch, tap **Start with Sample A/B Program** to explore immediately, or build your own program from scratch.

## Running Unit Tests

- In Xcode: press **⌘U** to run `WorkoutLogTests`.
- From the command line (pure Swift core engine): `swift test`
