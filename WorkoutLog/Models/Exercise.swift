import Foundation
import SwiftData

@Model
final class Exercise {
    var id: UUID
    var name: String
    var sortOrder: Int
    var setsRepsLabel: String
    var startingWeight: Double
    var lastPerformedWeight: Double?
    var lastOutcomeRaw: String?
    var lastSessionDate: Date?
    var lastProgressionAnchorDate: Date?
    var progressionModeRaw: String
    var incrementAmount: Double
    var intervalWeeks: Int
    var weightUnitOverrideRaw: String?
    var roundingIncrementOverride: Double?
    /// JSON-encoded `[WarmupStep]`. `nil` or empty means no warm-up.
    var warmupStepsData: Data? = nil
    /// Rest between warm-up sets (and before the first working set).
    var warmupRestSeconds: Int = 180
    /// Rest between working sets.
    var restSeconds: Int = 180
    var program: WorkoutProgram?

    @Relationship(deleteRule: .cascade, inverse: \TemplateExercise.exercise)
    var templateEntries: [TemplateExercise]

    init(
        id: UUID = UUID(),
        name: String,
        sortOrder: Int,
        setsRepsLabel: String = "3×5",
        startingWeight: Double = 45,
        progressionMode: ProgressionMode = .everyWorkout,
        incrementAmount: Double = 5.0,
        intervalWeeks: Int = 1,
        weightUnitOverride: WeightUnit? = nil,
        roundingIncrementOverride: Double? = nil,
        program: WorkoutProgram? = nil,
        templateEntries: [TemplateExercise] = []
    ) {
        self.id = id
        self.name = name
        self.sortOrder = sortOrder
        self.setsRepsLabel = setsRepsLabel
        self.startingWeight = startingWeight
        self.progressionModeRaw = progressionMode.rawValue
        self.incrementAmount = incrementAmount
        self.intervalWeeks = intervalWeeks
        self.weightUnitOverrideRaw = weightUnitOverride?.rawValue
        self.roundingIncrementOverride = roundingIncrementOverride
        self.program = program
        self.templateEntries = templateEntries
    }

    var progressionMode: ProgressionMode {
        get { ProgressionMode(rawValue: progressionModeRaw) ?? .everyWorkout }
        set { progressionModeRaw = newValue.rawValue }
    }

    var lastOutcome: ExerciseOutcome? {
        get { lastOutcomeRaw.flatMap(ExerciseOutcome.init(rawValue:)) }
        set { lastOutcomeRaw = newValue?.rawValue }
    }

    var warmupSteps: [WarmupStep] {
        get {
            guard let warmupStepsData else { return [] }
            return (try? JSONDecoder().decode([WarmupStep].self, from: warmupStepsData)) ?? []
        }
        set {
            warmupStepsData = newValue.isEmpty ? nil : try? JSONEncoder().encode(newValue)
        }
    }

    /// Full ordered list of warm-up + working sets for a session at `workingWeight`.
    func setPlan(workingWeight: Double, program: WorkoutProgram? = nil) -> [PlannedSet] {
        let owner = program ?? self.program
        return SetPlanner.plan(
            warmups: warmupSteps,
            setsRepsLabel: setsRepsLabel,
            workingWeight: workingWeight,
            barWeight: owner?.barWeight ?? effectiveUnit(program: program).defaultBarWeight,
            roundingIncrement: effectiveRoundingIncrement(program: program),
            warmupRestSeconds: warmupRestSeconds,
            workingRestSeconds: restSeconds
        )
    }

    var weightUnitOverride: WeightUnit? {
        get { weightUnitOverrideRaw.flatMap(WeightUnit.init(rawValue:)) }
        set { weightUnitOverrideRaw = newValue?.rawValue }
    }

    func effectiveUnit(program: WorkoutProgram? = nil) -> WeightUnit {
        weightUnitOverride ?? program?.defaultWeightUnit ?? self.program?.defaultWeightUnit ?? .lbs
    }

    func effectiveRoundingIncrement(program: WorkoutProgram? = nil) -> Double {
        roundingIncrementOverride ?? program?.defaultRoundingIncrement ?? self.program?.defaultRoundingIncrement ?? 5.0
    }

    func effectiveDeloadPercentage(program: WorkoutProgram? = nil) -> Double {
        program?.deloadPercentage ?? self.program?.deloadPercentage ?? 0.10
    }

    var assignedTemplates: [WorkoutTemplate] {
        var seen: Set<UUID> = []
        return templateEntries
            .compactMap(\.template)
            .filter { seen.insert($0.id).inserted }
            .sorted { lhs, rhs in
                if lhs.sortOrder == rhs.sortOrder {
                    return lhs.name < rhs.name
                }
                return lhs.sortOrder < rhs.sortOrder
            }
    }

    var assignedTemplateIDs: Set<UUID> {
        Set(assignedTemplates.map(\.id))
    }

    func isAssignedToAllDays(in program: WorkoutProgram) -> Bool {
        let total = program.orderedTemplates.count
        return total >= 2 && assignedTemplateIDs.count == total
    }

    func progressionState(program: WorkoutProgram? = nil) -> ExerciseProgressionState {
        ExerciseProgressionState(
            startingWeight: startingWeight,
            lastPerformedWeight: lastPerformedWeight,
            lastOutcome: lastOutcome,
            lastSessionDate: lastSessionDate,
            lastProgressionAnchorDate: lastProgressionAnchorDate,
            progressionMode: progressionMode,
            incrementAmount: incrementAmount,
            intervalWeeks: intervalWeeks,
            roundingIncrement: effectiveRoundingIncrement(program: program),
            deloadPercentage: effectiveDeloadPercentage(program: program)
        )
    }

    func prescription(on date: Date = Date(), program: WorkoutProgram? = nil) -> WeightPrescription {
        ProgressionEngine.prescribe(for: progressionState(program: program), on: date)
    }

    func apply(progressionState: ExerciseProgressionState) {
        lastPerformedWeight = progressionState.lastPerformedWeight
        lastOutcome = progressionState.lastOutcome
        lastSessionDate = progressionState.lastSessionDate
        lastProgressionAnchorDate = progressionState.lastProgressionAnchorDate
    }

    func ruleSummary(program: WorkoutProgram? = nil) -> String {
        let unit = effectiveUnit(program: program)
        switch progressionMode {
        case .everyWorkout:
            return "+\(WeightFormatter.format(incrementAmount, unit: unit)) / workout"
        case .everyNWeeks:
            let period = intervalWeeks == 1 ? "wk" : "\(intervalWeeks) wks"
            return "+\(WeightFormatter.format(incrementAmount, unit: unit)) / \(period)"
        case .manual:
            return "Manual"
        }
    }
}
