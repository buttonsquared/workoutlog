import Foundation
import SwiftData

@Model
final class WorkoutSession {
    var id: UUID
    var templateId: UUID?
    var templateName: String
    var completedAt: Date
    var durationSeconds: Int
    var notes: String

    @Relationship(deleteRule: .cascade, inverse: \ExerciseLogEntry.session)
    var entries: [ExerciseLogEntry]

    init(
        id: UUID = UUID(),
        templateId: UUID?,
        templateName: String,
        completedAt: Date = Date(),
        durationSeconds: Int = 0,
        notes: String = "",
        entries: [ExerciseLogEntry] = []
    ) {
        self.id = id
        self.templateId = templateId
        self.templateName = templateName
        self.completedAt = completedAt
        self.durationSeconds = durationSeconds
        self.notes = notes
        self.entries = entries
    }

    var orderedEntries: [ExerciseLogEntry] {
        entries.sorted { $0.sortOrder < $1.sortOrder }
    }
}
