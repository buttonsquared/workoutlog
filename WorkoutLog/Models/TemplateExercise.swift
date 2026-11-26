import Foundation
import SwiftData

@Model
final class TemplateExercise {
    var id: UUID
    var sortOrder: Int
    var template: WorkoutTemplate?
    var exercise: Exercise?

    init(
        id: UUID = UUID(),
        sortOrder: Int,
        template: WorkoutTemplate? = nil,
        exercise: Exercise? = nil
    ) {
        self.id = id
        self.sortOrder = sortOrder
        self.template = template
        self.exercise = exercise
    }
}
