import Foundation
import SwiftData

@Model
final class WorkoutProgram {
    var id: UUID
    var name: String
    var createdAt: Date
    var scheduledWeekdayRawValues: [Int]
    var nextTemplateIndex: Int
    var defaultWeightUnitRaw: String
    var defaultRoundingIncrement: Double
    var deloadPercentage: Double
    /// Empty barbell weight used for "Bar" warm-up sets.
    var barWeight: Double = 45

    @Relationship(deleteRule: .cascade, inverse: \WorkoutTemplate.program)
    var templates: [WorkoutTemplate]

    @Relationship(deleteRule: .cascade, inverse: \Exercise.program)
    var exercises: [Exercise]

    init(
        id: UUID = UUID(),
        name: String = "My Workout Program",
        createdAt: Date = Date(),
        scheduledWeekdays: Set<Weekday> = [.sunday, .tuesday, .thursday],
        nextTemplateIndex: Int = 0,
        defaultWeightUnit: WeightUnit = .lbs,
        defaultRoundingIncrement: Double = 5.0,
        deloadPercentage: Double = 0.10,
        templates: [WorkoutTemplate] = [],
        exercises: [Exercise] = []
    ) {
        self.id = id
        self.name = name
        self.createdAt = createdAt
        self.scheduledWeekdayRawValues = scheduledWeekdays.map(\.rawValue).sorted()
        self.nextTemplateIndex = nextTemplateIndex
        self.defaultWeightUnitRaw = defaultWeightUnit.rawValue
        self.defaultRoundingIncrement = defaultRoundingIncrement
        self.deloadPercentage = deloadPercentage
        self.templates = templates
        self.exercises = exercises
    }

    var scheduledWeekdays: Set<Weekday> {
        get {
            Set(scheduledWeekdayRawValues.compactMap(Weekday.init(rawValue:)))
        }
        set {
            scheduledWeekdayRawValues = newValue.map(\.rawValue).sorted()
        }
    }

    var defaultWeightUnit: WeightUnit {
        get { WeightUnit(rawValue: defaultWeightUnitRaw) ?? .lbs }
        set { defaultWeightUnitRaw = newValue.rawValue }
    }

    var orderedTemplates: [WorkoutTemplate] {
        templates.sorted { lhs, rhs in
            if lhs.sortOrder == rhs.sortOrder {
                return lhs.name < rhs.name
            }
            return lhs.sortOrder < rhs.sortOrder
        }
    }

    var orderedExercises: [Exercise] {
        exercises.sorted { lhs, rhs in
            if lhs.sortOrder == rhs.sortOrder {
                return lhs.name < rhs.name
            }
            return lhs.sortOrder < rhs.sortOrder
        }
    }

    @MainActor
    func assign(_ exercise: Exercise, to template: WorkoutTemplate, in context: ModelContext) {
        guard !template.contains(exercise) else { return }
        let nextOrder = (template.orderedEntries.map(\.sortOrder).max() ?? -1) + 1
        let link = TemplateExercise(sortOrder: nextOrder, template: template, exercise: exercise)
        context.insert(link)
        template.templateExercises.append(link)
        exercise.templateEntries.append(link)
    }

    @MainActor
    func syncAssignments(for exercise: Exercise, templateIDs: Set<UUID>, in context: ModelContext) {
        for template in orderedTemplates {
            let existing = template.templateExercises.filter { $0.exercise?.id == exercise.id }
            let shouldInclude = templateIDs.contains(template.id)

            if shouldInclude && existing.isEmpty {
                assign(exercise, to: template, in: context)
            } else if !shouldInclude && !existing.isEmpty {
                for link in existing {
                    template.templateExercises.removeAll { $0.id == link.id }
                    exercise.templateEntries.removeAll { $0.id == link.id }
                    context.delete(link)
                }
                template.reindexExercises()
            }
        }
    }

    var nextTemplate: WorkoutTemplate? {
        let ordered = orderedTemplates
        guard !ordered.isEmpty else { return nil }
        let idx = ScheduleEngine.normalizedIndex(nextTemplateIndex, templateCount: ordered.count)
        return ordered[idx]
    }

    var formattedScheduleSummary: String {
        let sorted = Weekday.allCases.filter { scheduledWeekdays.contains($0) }
        guard !sorted.isEmpty else { return "No days scheduled" }
        let names = sorted.map(\.shortName).joined(separator: ", ")
        let countLabel = sorted.count == 1 ? "1 day/week" : "\(sorted.count) days/week"
        return "\(countLabel) · \(names)"
    }
}
