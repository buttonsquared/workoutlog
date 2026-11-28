import XCTest

/// End-to-end screen tests. Each test launches the app with `-uiTesting`, which uses an
/// in-memory store (fresh welcome screen every time) and skips the notification prompt.
final class WorkoutLogUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = ["-uiTesting"]
        app.launch()
    }

    // MARK: - Helpers

    private func element(_ id: String) -> XCUIElement {
        app.descendants(matching: .any)[id].firstMatch
    }

    private func text(_ label: String) -> XCUIElement {
        app.staticTexts[label].firstMatch
    }

    private func waitFor(_ element: XCUIElement, timeout: TimeInterval = 5, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(element.waitForExistence(timeout: timeout), "Missing: \(element)", file: file, line: line)
    }

    /// Finds any element whose label contains `fragment`, scrolling down to reveal lazy list rows.
    @discardableResult
    private func assertVisible(containing fragment: String, scrolls: Int = 4, file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        let match = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS %@", fragment))
            .firstMatch
        var attempts = 0
        while !match.exists && attempts < scrolls {
            app.swipeUp()
            attempts += 1
        }
        XCTAssertTrue(match.exists, "Nothing on screen contains \"\(fragment)\"\n\(app.debugDescription)", file: file, line: line)
        return match
    }

    private func startSampleProgram() {
        let start = app.buttons["Start with Sample A/B Program"]
        waitFor(start)
        start.tap()
        waitFor(element("start-workout"))
    }

    private func openTab(_ name: String) {
        app.tabBars.buttons[name].firstMatch.tap()
    }

    /// Program › Squat › apply the Bar ×10, 50% ×5, 75% ×3 preset › Save.
    private func addSquatWarmupPreset() {
        openTab("Program")
        let row = element("exercise-row-Squat")
        waitFor(row)
        row.tap()

        let preset = element("warmup-preset")
        for _ in 0..<5 where !preset.isHittable {
            app.swipeUp()
        }
        waitFor(preset)
        preset.tap()

        element("editor-save").tap()
        openTab("Today")
    }

    // MARK: - Welcome

    func testWelcomeScreenShowsFeaturesAndBothStartOptions() {
        waitFor(text("WELCOME"))
        XCTAssertTrue(text("Workout Log").exists)
        XCTAssertTrue(text("Carry-Over Rotation").exists)
        XCTAssertTrue(text("Warm-ups & Rest Timer").exists)
        XCTAssertTrue(text("Flexible Progression").exists)
        XCTAssertTrue(text("Fast In-Gym Rating").exists)
        XCTAssertTrue(app.buttons["Start with Sample A/B Program"].exists)
        XCTAssertTrue(app.buttons["Build Custom Program from Scratch"].exists)
    }

    // MARK: - Today

    func testTodayShowsNextWorkoutExercisesAndSchedule() {
        startSampleProgram()

        XCTAssertTrue(text("Day A").exists)
        XCTAssertTrue(text("Squat").exists)
        XCTAssertTrue(text("Bench Press").exists)
        XCTAssertTrue(text("135 lbs").exists, "Squat starting weight")
        XCTAssertTrue(text("Upcoming Schedule").exists)
        XCTAssertTrue(element("start-workout").isHittable)
    }

    // MARK: - Program

    func testProgramShowsRotationAndExerciseSummaries() {
        startSampleProgram()
        openTab("Program")

        waitFor(text("ROTATION ORDER"))
        XCTAssertTrue(text("Next Up").exists)
        XCTAssertTrue(text("EXERCISES").exists)
        let squatRow = element("exercise-row-Squat")
        waitFor(squatRow)
        XCTAssertTrue(squatRow.label.contains("Rest 3:00"), "Row label was: \(squatRow.label)")
    }

    // MARK: - Workout-day editor

    func testWorkoutDayEditorListsNumberedExercises() {
        startSampleProgram()
        openTab("Program")

        let dayA = app.buttons.containing(NSPredicate(format: "label CONTAINS 'Day A'")).firstMatch
        waitFor(dayA)
        dayA.tap()

        waitFor(text("WORKOUT DAY NAME"))
        assertVisible(containing: "Squat")
        assertVisible(containing: "Every Day") // Squat is on both Day A and Day B
    }

    // MARK: - Warm-up editor

    func testWarmupPresetShowsComputedWeights() {
        startSampleProgram()
        openTab("Program")
        element("exercise-row-Squat").tap()

        let preset = element("warmup-preset")
        for _ in 0..<5 where !preset.isHittable {
            app.swipeUp()
        }
        preset.tap()

        // 135 working weight, rounded to 5: Bar 45, 50% → 70, 75% → 100
        waitFor(text("WARM-UP 1"))
        assertVisible(containing: "45 × 10")
        assertVisible(containing: "70 × 5")
        assertVisible(containing: "100 × 3")

        element("editor-save").tap()
        let squatRow = element("exercise-row-Squat")
        waitFor(squatRow)
        XCTAssertTrue(squatRow.label.contains("3 warm-ups"), "Row label was: \(squatRow.label)")
    }

    // MARK: - Weight override sheet

    func testWeightOverrideSheetAdjustsAndResets() {
        startSampleProgram()
        element("start-workout").tap()

        let weight = element("weight-Squat")
        waitFor(weight)
        weight.tap()

        waitFor(text("ADJUST WEIGHT"))
        XCTAssertTrue(text("On target").exists)

        element("quick-5").tap()
        waitFor(text("Target 135 lbs"))
        XCTAssertEqual(element("override-weight-field").value as? String, "140")

        app.buttons["Reset"].tap()
        waitFor(text("On target"))

        element("quick-10").tap()
        element("override-done").tap()

        // Back on the workout card: new weight plus the original target.
        let card = element("weight-Squat")
        waitFor(card)
        XCTAssertTrue(card.label.contains("145 lbs"), "Card was \(card.label)")
        XCTAssertTrue(card.label.contains("Target 135 lbs"), "Card was \(card.label)")
    }

    // MARK: - Go screen (set runner + rest timer)

    func testGoScreenStepsThroughWarmupsAndWorkingSets() {
        startSampleProgram()
        addSquatWarmupPreset()
        element("start-workout").tap()

        let go = element("go-Squat")
        waitFor(go)
        go.tap()

        let kind = element("current-set-kind")
        let weight = element("current-set-weight")
        let next = element("runner-next")

        waitFor(kind)
        XCTAssertEqual(kind.label, "WARM-UP 1 OF 3")
        XCTAssertEqual(weight.label, "45 lbs")
        XCTAssertFalse(element("rest-timer").exists, "No rest before the first set")

        // After a set, the rest timer starts at the warm-up rest (default 3:00).
        next.tap()
        waitFor(element("rest-timer"))
        XCTAssertTrue(text("RESTING").exists)
        XCTAssertEqual(kind.label, "WARM-UP 2 OF 3")
        XCTAssertEqual(weight.label, "70 lbs")

        // +30s extends the countdown past 3:00.
        element("rest-add30").tap()
        let timerLabel = element("rest-timer").label
        XCTAssertTrue(timerLabel.hasPrefix("3:"), "Timer was \(timerLabel)")

        element("rest-skip").tap()
        XCTAssertTrue(element("rest-timer").waitForNonExistence(timeout: 3))

        next.tap() // → warm-up 3
        XCTAssertEqual(weight.label, "100 lbs")
        next.tap() // → working 1
        XCTAssertEqual(kind.label, "WORKING SET 1 OF 3")
        XCTAssertEqual(weight.label, "135 lbs")
        next.tap() // → working 2
        next.tap() // → working 3 (last)
        XCTAssertEqual(kind.label, "WORKING SET 3 OF 3")
        XCTAssertTrue(next.label.contains("Finish Squat"), "Button was \(next.label)")

        next.tap()
        waitFor(go)
        XCTAssertTrue(go.label.contains("Sets Done"), "Go button was \(go.label)")
    }

    func testGoScreenCancelAsksBeforeLeaving() {
        startSampleProgram()
        element("start-workout").tap()
        element("go-Squat").tap()

        let next = element("runner-next")
        waitFor(next)
        next.tap()

        app.navigationBars["Squat"].buttons["Cancel"].tap()
        let stop = app.buttons["Stop & Go Back"]
        waitFor(stop)
        stop.tap()

        waitFor(element("go-Squat"))
        XCTAssertFalse(element("go-Squat").label.contains("Sets Done"))
    }

    // MARK: - Active workout → History

    func testFinishingWorkoutLogsItInHistory() {
        startSampleProgram()
        element("start-workout").tap()

        let finish = element("finish-workout")
        waitFor(finish)
        XCTAssertFalse(finish.isEnabled, "Finish is disabled until something is rated")

        element("rate-wentWell-Squat").tap()
        XCTAssertTrue(finish.isEnabled)
        finish.tap()

        let logRated = app.buttons["Finish & Log Rated (1)"]
        waitFor(logRated)
        logRated.tap()

        openTab("History")
        let row = app.buttons.containing(NSPredicate(format: "label CONTAINS 'Day A'")).firstMatch
        waitFor(row)
        XCTAssertTrue(row.label.contains("1 exercise"), "Row was \(row.label)")
        row.tap()

        waitFor(text("COMPLETED"))
        XCTAssertTrue(text("Squat").exists)
        XCTAssertTrue(text("Went Well").exists)
    }
}
