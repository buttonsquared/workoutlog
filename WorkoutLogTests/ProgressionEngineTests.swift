import XCTest
#if canImport(WorkoutLogCore)
import WorkoutLogCore
#else
@testable import WorkoutLog
#endif

final class ProgressionEngineTests: XCTestCase {
    private var calendar: Calendar!

    override func setUp() {
        super.setUp()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        calendar = cal
    }

    private func makeDate(year: Int, month: Int, day: Int, hour: Int = 12) -> Date {
        let components = DateComponents(year: year, month: month, day: day, hour: hour)
        return calendar.date(from: components)!
    }

    func testStartingWeightBeforeFirstSession() {
        let state = ExerciseProgressionState(startingWeight: 135, progressionMode: .everyWorkout, incrementAmount: 5)
        let prescription = ProgressionEngine.prescribe(for: state, on: makeDate(year: 2026, month: 11, day: 1), calendar: calendar)

        XCTAssertEqual(prescription.weight, 135)
        XCTAssertEqual(prescription.reason, .startingWeight)
    }

    func testEveryWorkoutIncreasesAfterWentWell() {
        var state = ExerciseProgressionState(startingWeight: 200, progressionMode: .everyWorkout, incrementAmount: 5)
        let day1 = makeDate(year: 2026, month: 11, day: 1)
        let day2 = makeDate(year: 2026, month: 11, day: 3)

        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 200, outcome: .wentWell, sessionDate: day1)
        let next = ProgressionEngine.prescribe(for: state, on: day2, calendar: calendar)

        XCTAssertEqual(next.weight, 205)
        XCTAssertEqual(next.reason, .progressedEveryWorkout(increment: 5))
    }

    func testHoldKeepsWeightThenResumesClimbingAfterWentWell() {
        var state = ExerciseProgressionState(startingWeight: 200, progressionMode: .everyWorkout, incrementAmount: 5)
        let day1 = makeDate(year: 2026, month: 11, day: 1)
        let day2 = makeDate(year: 2026, month: 11, day: 3)
        let day3 = makeDate(year: 2026, month: 11, day: 5)

        // Session 1: 200 didn't go well -> Hold
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 200, outcome: .hold, sessionDate: day1)
        let afterHold = ProgressionEngine.prescribe(for: state, on: day2, calendar: calendar)
        XCTAssertEqual(afterHold.weight, 200)
        XCTAssertEqual(afterHold.reason, .heldFromLastSession)

        // Session 2: 200 went well -> Next climbs to 205
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 200, outcome: .wentWell, sessionDate: day2)
        let afterRecovery = ProgressionEngine.prescribe(for: state, on: day3, calendar: calendar)
        XCTAssertEqual(afterRecovery.weight, 205)
        XCTAssertEqual(afterRecovery.reason, .progressedEveryWorkout(increment: 5))
    }

    func testReduceDropsTenPercentRoundedToFiveAndClimbsAgain() {
        var state = ExerciseProgressionState(
            startingWeight: 135,
            progressionMode: .everyWorkout,
            incrementAmount: 5,
            roundingIncrement: 5,
            deloadPercentage: 0.10
        )
        let day1 = makeDate(year: 2026, month: 11, day: 1)
        let day2 = makeDate(year: 2026, month: 11, day: 3)
        let day3 = makeDate(year: 2026, month: 11, day: 5)

        // 135 * 0.9 = 121.5 -> nearest 5 is 120
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 135, outcome: .reduce, sessionDate: day1)
        let afterReduce = ProgressionEngine.prescribe(for: state, on: day2, calendar: calendar)
        XCTAssertEqual(afterReduce.weight, 120)
        XCTAssertEqual(afterReduce.reason, .reducedByPercentage(from: 135, percentage: 0.10))

        // Do 120 and rate went well -> climbs to 125
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 120, outcome: .wentWell, sessionDate: day2)
        let afterClimb = ProgressionEngine.prescribe(for: state, on: day3, calendar: calendar)
        XCTAssertEqual(afterClimb.weight, 125)
        XCTAssertEqual(afterClimb.reason, .progressedEveryWorkout(increment: 5))
    }

    func testReduceRoundingToTwoPointFive() {
        // 135 * 0.9 = 121.5 -> nearest 2.5 is 122.5
        let reduced = ProgressionEngine.reducedWeight(from: 135, deloadPercentage: 0.10, roundingIncrement: 2.5)
        XCTAssertEqual(reduced, 122.5)
    }

    func testReduceSmallWeightStillStepsDown() {
        // 10 * 0.9 = 9 -> nearest 5 would be 10, so engine steps down by 5 to 5
        let reduced = ProgressionEngine.reducedWeight(from: 10, deloadPercentage: 0.10, roundingIncrement: 5)
        XCTAssertEqual(reduced, 5)
    }

    func testEveryTwoWeeksProgressionAndEveningToMorningBoundary() {
        var state = ExerciseProgressionState(
            startingWeight: 185,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 2,
            roundingIncrement: 5
        )

        // Session 1: Nov 1 at 6 PM
        let nov1Evening = makeDate(year: 2026, month: 11, day: 1, hour: 18)
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 185, outcome: .wentWell, sessionDate: nov1Evening)

        // Session 2: Nov 8 (7 days elapsed -> hold at 185)
        let nov8 = makeDate(year: 2026, month: 11, day: 8, hour: 12)
        let presNov8 = ProgressionEngine.prescribe(for: state, on: nov8, calendar: calendar)
        XCTAssertEqual(presNov8.weight, 185)
        if case .waitingForInterval(let daysRemaining, _) = presNov8.reason {
            XCTAssertEqual(daysRemaining, 7)
        } else {
            XCTFail("Expected waitingForInterval, got \(presNov8.reason)")
        }

        // Complete Nov 8 at 185 Went Well -> anchor date must stay Nov 1
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 185, outcome: .wentWell, sessionDate: nov8)
        XCTAssertEqual(state.lastProgressionAnchorDate, nov1Evening)

        // Session 3: Nov 15 at 7 AM (14 calendar days after Nov 1 even though < 14*24h)
        let nov15Morning = makeDate(year: 2026, month: 11, day: 15, hour: 7)
        let presNov15 = ProgressionEngine.prescribe(for: state, on: nov15Morning, calendar: calendar)
        XCTAssertEqual(presNov15.weight, 190)
        XCTAssertEqual(presNov15.reason, .progressedAfterInterval(weeks: 2, increment: 5))

        // Complete Nov 15 at 190 Went Well -> anchor advances to Nov 15
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 190, outcome: .wentWell, sessionDate: nov15Morning)
        XCTAssertEqual(state.lastProgressionAnchorDate, nov15Morning)

        // Session 4: Nov 22 (7 days after Nov 15 -> stays 190)
        let nov22 = makeDate(year: 2026, month: 11, day: 22, hour: 12)
        let presNov22 = ProgressionEngine.prescribe(for: state, on: nov22, calendar: calendar)
        XCTAssertEqual(presNov22.weight, 190)
    }

    func testHoldResetsWeeklyClockAndBlocksIncreaseEvenAfterLongBreak() {
        var state = ExerciseProgressionState(
            startingWeight: 185,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 1,
            roundingIncrement: 5
        )
        let nov1 = makeDate(year: 2026, month: 11, day: 1)
        let nov5 = makeDate(year: 2026, month: 11, day: 5)
        let nov20 = makeDate(year: 2026, month: 11, day: 20)

        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 185, outcome: .wentWell, sessionDate: nov1)
        // Nov 5: Didn't go well -> resets anchor to Nov 5
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 185, outcome: .hold, sessionDate: nov5)
        XCTAssertEqual(state.lastProgressionAnchorDate, nov5)

        // Even 15 days later on Nov 20, last outcome was .hold so weight must still hold at 185
        let presNov20 = ProgressionEngine.prescribe(for: state, on: nov20, calendar: calendar)
        XCTAssertEqual(presNov20.weight, 185)
        XCTAssertEqual(presNov20.reason, .heldFromLastSession)
    }

    func testChangingProgressionRuleMidStreamUpdatesPrescriptionImmediately() {
        var state = ExerciseProgressionState(startingWeight: 225, progressionMode: .everyWorkout, incrementAmount: 5)
        let nov1 = makeDate(year: 2026, month: 11, day: 1)
        let nov4 = makeDate(year: 2026, month: 11, day: 4)

        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 225, outcome: .wentWell, sessionDate: nov1)
        XCTAssertEqual(ProgressionEngine.prescribe(for: state, on: nov4, calendar: calendar).weight, 230)

        // User decides every workout is too fast and switches to every 2 weeks
        state.progressionMode = .everyNWeeks
        state.intervalWeeks = 2
        XCTAssertEqual(ProgressionEngine.prescribe(for: state, on: nov4, calendar: calendar).weight, 225)
    }

    func testManualModeCarriesOverAndRespectsOverride() {
        var state = ExerciseProgressionState(startingWeight: 25, progressionMode: .manual, incrementAmount: 5)
        let nov1 = makeDate(year: 2026, month: 11, day: 1)
        let nov4 = makeDate(year: 2026, month: 11, day: 4)
        let nov8 = makeDate(year: 2026, month: 11, day: 8)

        // Session 1: User lifts 25, went well -> next carries over 25
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 25, outcome: .wentWell, sessionDate: nov1)
        let presNov4 = ProgressionEngine.prescribe(for: state, on: nov4, calendar: calendar)
        XCTAssertEqual(presNov4.weight, 25)
        XCTAssertEqual(presNov4.reason, .manualCarryOver)

        // Session 2: User overrides up to 30 lbs -> next carries over 30 lbs
        state = ProgressionEngine.applyCompletedLog(to: state, actualWeight: 30, outcome: .wentWell, sessionDate: nov4)
        let presNov8 = ProgressionEngine.prescribe(for: state, on: nov8, calendar: calendar)
        XCTAssertEqual(presNov8.weight, 30)
        XCTAssertEqual(presNov8.reason, .manualCarryOver)
    }
}
