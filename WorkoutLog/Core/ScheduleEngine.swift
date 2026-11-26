import Foundation

public struct TemplateSummary: Equatable, Identifiable, Sendable {
    public let id: UUID
    public let name: String
    public let sortOrder: Int

    public init(id: UUID, name: String, sortOrder: Int) {
        self.id = id
        self.name = name
        self.sortOrder = sortOrder
    }
}

public struct ScheduledWorkoutSlot: Equatable, Identifiable, Sendable {
    public var id: String { "\(Int(date.timeIntervalSince1970))-\(template.id.uuidString)" }
    public let date: Date
    public let weekday: Weekday
    public let template: TemplateSummary
    public let isToday: Bool
    public let isCarriedOver: Bool

    public init(
        date: Date,
        weekday: Weekday,
        template: TemplateSummary,
        isToday: Bool,
        isCarriedOver: Bool
    ) {
        self.date = date
        self.weekday = weekday
        self.template = template
        self.isToday = isToday
        self.isCarriedOver = isCarriedOver
    }
}

public enum ScheduleEngine {
    public static func normalizedIndex(_ index: Int, templateCount: Int) -> Int {
        guard templateCount > 0 else { return 0 }
        let mod = index % templateCount
        return mod >= 0 ? mod : mod + templateCount
    }

    public static func nextIndexAfterCompleting(
        completedTemplateIndex: Int,
        templateCount: Int
    ) -> Int {
        guard templateCount > 0 else { return 0 }
        return normalizedIndex(completedTemplateIndex + 1, templateCount: templateCount)
    }

    /// Returns the most recent scheduled weekday strictly before `referenceDate` that was missed
    /// (i.e., occurred after the last completed session, or on/after program start if no sessions yet).
    public static func mostRecentMissedScheduledDate(
        scheduledWeekdays: Set<Weekday>,
        lastCompletedSessionDate: Date?,
        programStartDate: Date,
        asOf referenceDate: Date,
        calendar: Calendar = .current
    ) -> Date? {
        guard !scheduledWeekdays.isEmpty else { return nil }

        let todayStart = calendar.startOfDay(for: referenceDate)
        let programStart = calendar.startOfDay(for: programStartDate)
        let lowerBoundDay: Date
        let lowerBoundExclusive: Bool

        if let lastCompletedSessionDate {
            lowerBoundDay = calendar.startOfDay(for: lastCompletedSessionDate)
            lowerBoundExclusive = true
        } else {
            lowerBoundDay = programStart
            lowerBoundExclusive = false
        }

        // Look back up to 14 days for the most recent missed scheduled workout day.
        for offset in 1...14 {
            guard let candidate = calendar.date(byAdding: .day, value: -offset, to: todayStart) else {
                break
            }

            if lowerBoundExclusive {
                if candidate <= lowerBoundDay {
                    break
                }
            } else {
                if candidate < lowerBoundDay {
                    break
                }
            }

            let weekday = Weekday.from(date: candidate, calendar: calendar)
            if scheduledWeekdays.contains(weekday) {
                return candidate
            }
        }

        return nil
    }

    /// Projects the upcoming scheduled workout slots starting from `referenceDate`,
    /// carrying over `nextTemplateIndex` whenever previous scheduled days were missed.
    public static func upcomingWorkouts(
        templates: [TemplateSummary],
        scheduledWeekdays: Set<Weekday>,
        nextTemplateIndex: Int,
        lastCompletedSessionDate: Date?,
        programStartDate: Date,
        from referenceDate: Date,
        count: Int = 5,
        calendar: Calendar = .current
    ) -> [ScheduledWorkoutSlot] {
        guard !templates.isEmpty, !scheduledWeekdays.isEmpty, count > 0 else {
            return []
        }

        let ordered = templates.sorted { $0.sortOrder < $1.sortOrder }
        let startIndex = normalizedIndex(nextTemplateIndex, templateCount: ordered.count)
        let todayStart = calendar.startOfDay(for: referenceDate)

        let completedToday: Bool
        if let lastCompletedSessionDate {
            completedToday = calendar.isDate(lastCompletedSessionDate, inSameDayAs: referenceDate)
        } else {
            completedToday = false
        }

        let missedDate = completedToday
            ? nil
            : mostRecentMissedScheduledDate(
                scheduledWeekdays: scheduledWeekdays,
                lastCompletedSessionDate: lastCompletedSessionDate,
                programStartDate: programStartDate,
                asOf: referenceDate,
                calendar: calendar
            )

        var slots: [ScheduledWorkoutSlot] = []
        var dayOffset = completedToday ? 1 : 0
        let maxSearchDays = max(60, count * 14)

        while slots.count < count && dayOffset <= maxSearchDays {
            guard let candidate = calendar.date(byAdding: .day, value: dayOffset, to: todayStart) else {
                break
            }
            let weekday = Weekday.from(date: candidate, calendar: calendar)
            if scheduledWeekdays.contains(weekday) {
                let templateIndex = normalizedIndex(startIndex + slots.count, templateCount: ordered.count)
                let isFirst = slots.isEmpty
                slots.append(
                    ScheduledWorkoutSlot(
                        date: candidate,
                        weekday: weekday,
                        template: ordered[templateIndex],
                        isToday: dayOffset == 0,
                        isCarriedOver: isFirst && missedDate != nil
                    )
                )
            }
            dayOffset += 1
        }

        return slots
    }
}
