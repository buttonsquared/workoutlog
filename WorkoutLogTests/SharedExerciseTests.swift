#if !canImport(WorkoutLogCore)
import XCTest
import SwiftData
@testable import WorkoutLog

@MainActor
final class SharedExerciseTests: XCTestCase {
    private var container: ModelContainer!
    private var context: ModelContext!

    override func setUp() async throws {
        let schema = Schema([
            WorkoutProgram.self,
            WorkoutTemplate.self,
            Exercise.self,
            TemplateExercise.self,
            WorkoutSession.self,
            ExerciseLogEntry.self
        ])
        let config = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        container = try ModelContainer(for: schema, configurations: [config])
        context = ModelContext(container)
    }

    func testSharedExerciseProgressesAcrossDayAAndDayB() {
        let program = ProgramSeeder.createSampleABProgram(in: context)
        let orderedTemplates = program.orderedTemplates
        XCTAssertEqual(orderedTemplates.count, 2)

        let dayA = orderedTemplates[0]
        let dayB = orderedTemplates[1]

        // Squat should be the same Exercise instance on both Day A and Day B
        guard let squatA = dayA.orderedExercises.first(where: { $0.name == "Squat" }),
              let squatB = dayB.orderedExercises.first(where: { $0.name == "Squat" }) else {
            return XCTFail("Expected Squat on both Day A and Day B")
        }
        XCTAssertEqual(squatA.id, squatB.id)
        XCTAssertTrue(squatA.isAssignedToAllDays(in: program))

        let day1 = Date(timeIntervalSince1970: 1_795_000_000)
        let day2 = day1.addingTimeInterval(2 * 86_400)
        let day3 = day1.addingTimeInterval(4 * 86_400)

        // Initially 135 lbs on both Day A and Day B
        XCTAssertEqual(squatA.prescription(on: day1, program: program).weight, 135)
        XCTAssertEqual(squatB.prescription(on: day1, program: program).weight, 135)

        // Complete Day A with Squat 135 -> Went Well
        let draftA = ActiveExerciseDraft(
            exercise: squatA,
            prescribedWeight: 135,
            prescriptionReason: .startingWeight,
            unit: .lbs,
            roundingIncrement: 5,
            actualWeight: 135,
            outcome: .wentWell
        )
        WorkoutSessionService.completeWorkout(
            program: program,
            template: dayA,
            drafts: [draftA],
            startedAt: day1,
            completedAt: day1,
            in: context
        )

        // Day B should now prescribe 140 lbs for Squat
        XCTAssertEqual(program.nextTemplate?.id, dayB.id)
        XCTAssertEqual(squatB.prescription(on: day2, program: program).weight, 140)

        // Complete Day B with Squat 140 -> Went Well
        let draftB = ActiveExerciseDraft(
            exercise: squatB,
            prescribedWeight: 140,
            prescriptionReason: .progressedEveryWorkout(increment: 5),
            unit: .lbs,
            roundingIncrement: 5,
            actualWeight: 140,
            outcome: .wentWell
        )
        WorkoutSessionService.completeWorkout(
            program: program,
            template: dayB,
            drafts: [draftB],
            startedAt: day2,
            completedAt: day2,
            in: context
        )

        // Next Day A should now prescribe 145 lbs for Squat
        XCTAssertEqual(program.nextTemplate?.id, dayA.id)
        XCTAssertEqual(squatA.prescription(on: day3, program: program).weight, 145)
    }

    func testSyncAssignmentsAddsAndRemovesWithoutDeletingExercise() {
        let program = ProgramSeeder.createBlankProgram(in: context)
        let dayA = program.orderedTemplates[0]
        let dayB = program.orderedTemplates[1]

        let squat = Exercise(
            name: "Squat",
            sortOrder: 0,
            setsRepsLabel: "3×5",
            startingWeight: 135,
            progressionMode: .everyWorkout,
            incrementAmount: 5,
            program: program
        )
        context.insert(squat)
        program.exercises.append(squat)

        // Assign to both days
        program.syncAssignments(for: squat, templateIDs: [dayA.id, dayB.id], in: context)
        XCTAssertTrue(dayA.contains(squat))
        XCTAssertTrue(dayB.contains(squat))
        XCTAssertEqual(squat.assignedTemplates.count, 2)

        // Remove from Day B only
        program.syncAssignments(for: squat, templateIDs: [dayA.id], in: context)
        XCTAssertTrue(dayA.contains(squat))
        XCTAssertFalse(dayB.contains(squat))
        XCTAssertEqual(program.exercises.count, 1)
    }

    func testReorderingExercisesWithinADayPersistsIndependentOrder() {
        let program = ProgramSeeder.createBlankProgram(in: context)
        let dayA = program.orderedTemplates[0]
        let dayB = program.orderedTemplates[1]

        let squat = Exercise(name: "Squat", sortOrder: 0, program: program)
        let bench = Exercise(name: "Bench Press", sortOrder: 1, program: program)
        let row = Exercise(name: "Barbell Row", sortOrder: 2, program: program)
        let deadlift = Exercise(name: "Deadlift", sortOrder: 3, program: program)
        for ex in [squat, bench, row, deadlift] {
            context.insert(ex)
            program.exercises.append(ex)
        }

        // Day A: Squat, Bench, Row
        // Day B: Squat, Bench, Row, Deadlift (Deadlift accidentally added at the end)
        for ex in [squat, bench, row] {
            program.assign(ex, to: dayA, in: context)
        }
        for ex in [squat, bench, row, deadlift] {
            program.assign(ex, to: dayB, in: context)
        }

        XCTAssertEqual(dayB.orderedExercises.map(\.name), ["Squat", "Bench Press", "Barbell Row", "Deadlift"])

        // Move Deadlift from index 3 to index 1 (right under Squat) on Day B
        var entries = dayB.orderedEntries
        entries.move(fromOffsets: IndexSet(integer: 3), toOffset: 1)
        for (idx, entry) in entries.enumerated() {
            entry.sortOrder = idx
        }

        XCTAssertEqual(dayB.orderedExercises.map(\.name), ["Squat", "Deadlift", "Bench Press", "Barbell Row"])
        // Day A order remains unaffected
        XCTAssertEqual(dayA.orderedExercises.map(\.name), ["Squat", "Bench Press", "Barbell Row"])
    }
}
#endif
