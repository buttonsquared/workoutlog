import Foundation
import SwiftData

struct ActiveExerciseDraft: Identifiable {
    let exercise: Exercise
    let prescribedWeight: Double
    let prescriptionReason: PrescriptionReason
    let unit: WeightUnit
    let roundingIncrement: Double
    var actualWeight: Double
    var outcome: ExerciseOutcome?
    var setsCompleted: Bool = false

    var id: UUID { exercise.id }

    var isOverridden: Bool {
        abs(actualWeight - prescribedWeight) > 0.001
    }
}

enum WorkoutSessionService {
    @MainActor
    @discardableResult
    static func completeWorkout(
        program: WorkoutProgram,
        template: WorkoutTemplate,
        drafts: [ActiveExerciseDraft],
        startedAt: Date,
        completedAt: Date = Date(),
        notes: String = "",
        in context: ModelContext
    ) -> WorkoutSession {
        let duration = max(0, Int(completedAt.timeIntervalSince(startedAt)))
        let session = WorkoutSession(
            templateId: template.id,
            templateName: template.name,
            completedAt: completedAt,
            durationSeconds: duration,
            notes: notes
        )

        var logEntries: [ExerciseLogEntry] = []
        for (index, draft) in drafts.enumerated() {
            guard let outcome = draft.outcome else { continue }

            let entry = ExerciseLogEntry(
                exerciseId: draft.exercise.id,
                exerciseName: draft.exercise.name,
                setsRepsLabel: draft.exercise.setsRepsLabel,
                sortOrder: index,
                prescribedWeight: draft.prescribedWeight,
                actualWeight: draft.actualWeight,
                weightUnit: draft.unit,
                outcome: outcome,
                session: session
            )
            logEntries.append(entry)

            let currentState = draft.exercise.progressionState(program: program)
            let updatedState = ProgressionEngine.applyCompletedLog(
                to: currentState,
                actualWeight: draft.actualWeight,
                outcome: outcome,
                sessionDate: completedAt
            )
            draft.exercise.apply(progressionState: updatedState)
        }

        session.entries = logEntries
        context.insert(session)

        // Advance rotation strictly upon completing a workout so missed days carry over automatically.
        let ordered = program.orderedTemplates
        if let completedIndex = ordered.firstIndex(where: { $0.id == template.id }) {
            program.nextTemplateIndex = ScheduleEngine.nextIndexAfterCompleting(
                completedTemplateIndex: completedIndex,
                templateCount: ordered.count
            )
        } else if !ordered.isEmpty {
            program.nextTemplateIndex = ScheduleEngine.nextIndexAfterCompleting(
                completedTemplateIndex: program.nextTemplateIndex,
                templateCount: ordered.count
            )
        }

        try? context.save()
        return session
    }
}
