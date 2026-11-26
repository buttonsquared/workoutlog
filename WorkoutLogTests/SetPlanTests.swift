import XCTest
#if canImport(WorkoutLogCore)
import WorkoutLogCore
#else
@testable import WorkoutLog
#endif

final class SetPlanTests: XCTestCase {
    func testParseSetsReps() {
        XCTAssertEqual(SetPlanner.parseSetsReps("3×5")?.sets, 3)
        XCTAssertEqual(SetPlanner.parseSetsReps("3×5")?.reps, 5)
        XCTAssertEqual(SetPlanner.parseSetsReps("5x3")?.sets, 5)
        XCTAssertEqual(SetPlanner.parseSetsReps(" 3 X 12 ")?.reps, 12)
        XCTAssertEqual(SetPlanner.parseSetsReps("4")?.sets, 4)
        XCTAssertNil(SetPlanner.parseSetsReps("4")?.reps)
        XCTAssertNil(SetPlanner.parseSetsReps("AMRAP"))
        XCTAssertNil(SetPlanner.parseSetsReps(""))
    }

    func testSquatWarmupExampleBuildsFullPlan() {
        let plan = SetPlanner.plan(
            warmups: [
                WarmupStep(load: .bar, reps: 10),
                WarmupStep(load: .percent(0.5), reps: 5),
                WarmupStep(load: .percent(0.75), reps: 3)
            ],
            setsRepsLabel: "3×5",
            workingWeight: 225,
            barWeight: 45,
            roundingIncrement: 5,
            warmupRestSeconds: 120,
            workingRestSeconds: 180
        )

        XCTAssertEqual(plan.count, 6)
        XCTAssertEqual(plan.map(\.weight), [45, 115, 170, 225, 225, 225]) // 112.5→115, 168.75→170
        XCTAssertEqual(plan.map(\.reps), [10, 5, 3, 5, 5, 5])
        XCTAssertEqual(plan.map(\.restAfterSeconds), [120, 120, 120, 180, 180, nil])
        XCTAssertEqual(plan[0].kind, .warmup(index: 1, of: 3))
        XCTAssertEqual(plan[3].kind, .working(index: 1, of: 3))
        XCTAssertTrue(plan[2].isWarmup)
        XCTAssertFalse(plan[3].isWarmup)
    }

    func testNoWarmupDefaultsToWorkingSetsOnly() {
        let plan = SetPlanner.plan(
            warmups: [],
            setsRepsLabel: "3×8",
            workingWeight: 95,
            barWeight: 45,
            roundingIncrement: 5,
            warmupRestSeconds: SetPlanner.defaultRestSeconds,
            workingRestSeconds: SetPlanner.defaultRestSeconds
        )
        XCTAssertEqual(plan.count, 3)
        XCTAssertEqual(plan.map(\.restAfterSeconds), [180, 180, nil])
    }

    func testPercentWarmupNeverBelowBar() {
        let weight = SetPlanner.warmupWeight(
            for: .percent(0.4),
            workingWeight: 75,
            barWeight: 45,
            roundingIncrement: 5
        )
        XCTAssertEqual(weight, 45)
    }

    func testUnparseableLabelGivesSingleSetWithText() {
        let plan = SetPlanner.plan(
            warmups: [],
            setsRepsLabel: "AMRAP",
            workingWeight: 100,
            barWeight: 45,
            roundingIncrement: 5,
            warmupRestSeconds: 60,
            workingRestSeconds: 60
        )
        XCTAssertEqual(plan.count, 1)
        XCTAssertEqual(plan[0].repsDisplay, "AMRAP")
        XCTAssertNil(plan[0].restAfterSeconds)
    }

    func testWarmupStepRoundTripsThroughJSON() throws {
        let steps = [WarmupStep(load: .bar, reps: 10), WarmupStep(load: .percent(0.5), reps: 5)]
        let data = try JSONEncoder().encode(steps)
        XCTAssertEqual(try JSONDecoder().decode([WarmupStep].self, from: data), steps)
    }

    func testFormatDuration() {
        XCTAssertEqual(SetPlanner.formatDuration(180), "3:00")
        XCTAssertEqual(SetPlanner.formatDuration(75), "1:15")
        XCTAssertEqual(SetPlanner.formatDuration(-5), "0:00")
    }
}
