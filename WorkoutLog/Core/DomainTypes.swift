import Foundation

public enum Weekday: Int, CaseIterable, Codable, Identifiable, Hashable, Sendable {
    case sunday = 1
    case monday = 2
    case tuesday = 3
    case wednesday = 4
    case thursday = 5
    case friday = 6
    case saturday = 7

    public var id: Int { rawValue }

    public var shortName: String {
        switch self {
        case .sunday: return "Sun"
        case .monday: return "Mon"
        case .tuesday: return "Tue"
        case .wednesday: return "Wed"
        case .thursday: return "Thu"
        case .friday: return "Fri"
        case .saturday: return "Sat"
        }
    }

    public var singleLetter: String {
        switch self {
        case .sunday: return "S"
        case .monday: return "M"
        case .tuesday: return "T"
        case .wednesday: return "W"
        case .thursday: return "T"
        case .friday: return "F"
        case .saturday: return "S"
        }
    }

    public var fullName: String {
        switch self {
        case .sunday: return "Sunday"
        case .monday: return "Monday"
        case .tuesday: return "Tuesday"
        case .wednesday: return "Wednesday"
        case .thursday: return "Thursday"
        case .friday: return "Friday"
        case .saturday: return "Saturday"
        }
    }

    public static func from(date: Date, calendar: Calendar = .current) -> Weekday {
        let value = calendar.component(.weekday, from: date)
        return Weekday(rawValue: value) ?? .sunday
    }
}

public enum WeightUnit: String, CaseIterable, Codable, Identifiable, Hashable, Sendable {
    case lbs
    case kg

    public var id: String { rawValue }

    public var displayName: String { rawValue }

    public var defaultIncrement: Double {
        switch self {
        case .lbs: return 5.0
        case .kg: return 2.5
        }
    }

    public var defaultBarWeight: Double {
        switch self {
        case .lbs: return 45
        case .kg: return 20
        }
    }
}

public enum ProgressionMode: String, CaseIterable, Codable, Identifiable, Hashable, Sendable {
    case everyWorkout
    case everyNWeeks
    case manual

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .everyWorkout: return "Every Workout"
        case .everyNWeeks: return "Every N Weeks"
        case .manual: return "Manual"
        }
    }
}

public enum ExerciseOutcome: String, CaseIterable, Codable, Identifiable, Hashable, Sendable {
    case wentWell
    case hold
    case reduce

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .wentWell: return "Went Well"
        case .hold: return "Didn't Go Well"
        case .reduce: return "Reduce"
        }
    }

    public var shortLabel: String {
        switch self {
        case .wentWell: return "Went Well"
        case .hold: return "Hold"
        case .reduce: return "Reduce -10%"
        }
    }
}
