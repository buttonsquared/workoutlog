import Foundation
import SwiftData

@Model
final class WorkoutTemplate {
    var id: UUID
    var name: String
    var sortOrder: Int
    var program: WorkoutProgram?

    @Relationship(deleteRule: .cascade, inverse: \TemplateExercise.template)
    var templateExercises: [TemplateExercise]

    init(
        id: UUID = UUID(),
        name: String,
        sortOrder: Int,
        program: WorkoutProgram? = nil,
        templateExercises: [TemplateExercise] = []
    ) {
        self.id = id
        self.name = name
        self.sortOrder = sortOrder
        self.program = program
        self.templateExercises = templateExercises
    }

    var orderedEntries: [TemplateExercise] {
        templateExercises.sorted { lhs, rhs in
            if lhs.sortOrder == rhs.sortOrder {
                return (lhs.exercise?.name ?? "") < (rhs.exercise?.name ?? "")
            }
            return lhs.sortOrder < rhs.sortOrder
        }
    }

    var orderedExercises: [Exercise] {
        orderedEntries.compactMap(\.exercise)
    }

    func contains(_ exercise: Exercise) -> Bool {
        templateExercises.contains { $0.exercise?.id == exercise.id }
    }

    func reindexExercises() {
        for (idx, entry) in orderedEntries.enumerated() {
            entry.sortOrder = idx
        }
    }

    var summary: TemplateSummary {
        TemplateSummary(id: id, name: name, sortOrder: sortOrder)
    }
}
