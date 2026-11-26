import Foundation
import SwiftData

@Model
final class ExerciseLogEntry {
    var id: UUID
    var exerciseId: UUID?
    var exerciseName: String
    var setsRepsLabel: String
    var sortOrder: Int
    var prescribedWeight: Double
    var actualWeight: Double
    var weightUnitRaw: String
    var outcomeRaw: String
    var session: WorkoutSession?

    init(
        id: UUID = UUID(),
        exerciseId: UUID?,
        exerciseName: String,
        setsRepsLabel: String,
        sortOrder: Int,
        prescribedWeight: Double,
        actualWeight: Double,
        weightUnit: WeightUnit,
        outcome: ExerciseOutcome,
        session: WorkoutSession? = nil
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.exerciseName = exerciseName
        self.setsRepsLabel = setsRepsLabel
        self.sortOrder = sortOrder
        self.prescribedWeight = prescribedWeight
        self.actualWeight = actualWeight
        self.weightUnitRaw = weightUnit.rawValue
        self.outcomeRaw = outcome.rawValue
        self.session = session
    }

    var weightUnit: WeightUnit {
        get { WeightUnit(rawValue: weightUnitRaw) ?? .lbs }
        set { weightUnitRaw = newValue.rawValue }
    }

    var outcome: ExerciseOutcome {
        get { ExerciseOutcome(rawValue: outcomeRaw) ?? .wentWell }
        set { outcomeRaw = newValue.rawValue }
    }

    var wasOverridden: Bool {
        abs(actualWeight - prescribedWeight) > 0.001
    }
}
