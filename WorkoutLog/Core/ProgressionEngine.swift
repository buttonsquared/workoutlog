import Foundation

public struct ExerciseProgressionState: Equatable, Sendable {
    public var startingWeight: Double
    public var lastPerformedWeight: Double?
    public var lastOutcome: ExerciseOutcome?
    public var lastSessionDate: Date?
    public var lastProgressionAnchorDate: Date?
    public var progressionMode: ProgressionMode
    public var incrementAmount: Double
    public var intervalWeeks: Int
    public var roundingIncrement: Double
    public var deloadPercentage: Double

    public init(
        startingWeight: Double,
        lastPerformedWeight: Double? = nil,
        lastOutcome: ExerciseOutcome? = nil,
        lastSessionDate: Date? = nil,
        lastProgressionAnchorDate: Date? = nil,
        progressionMode: ProgressionMode = .everyWorkout,
        incrementAmount: Double = 5.0,
        intervalWeeks: Int = 1,
        roundingIncrement: Double = 5.0,
        deloadPercentage: Double = 0.10
    ) {
        self.startingWeight = startingWeight
        self.lastPerformedWeight = lastPerformedWeight
        self.lastOutcome = lastOutcome
        self.lastSessionDate = lastSessionDate
        self.lastProgressionAnchorDate = lastProgressionAnchorDate
        self.progressionMode = progressionMode
        self.incrementAmount = incrementAmount
        self.intervalWeeks = intervalWeeks
        self.roundingIncrement = roundingIncrement
        self.deloadPercentage = deloadPercentage
    }
}

public enum PrescriptionReason: Equatable, Sendable {
    case startingWeight
    case progressedEveryWorkout(increment: Double)
    case progressedAfterInterval(weeks: Int, increment: Double)
    case waitingForInterval(daysRemaining: Int, nextIncreaseDate: Date)
    case heldFromLastSession
    case reducedByPercentage(from: Double, percentage: Double)
    case manualCarryOver

    public func description(unit: WeightUnit) -> String {
        switch self {
        case .startingWeight:
            return "Starting weight"
        case .progressedEveryWorkout(let increment):
            return "+\(WeightFormatter.format(increment, unit: unit)) from last workout"
        case .progressedAfterInterval(let weeks, let increment):
            let period = weeks == 1 ? "1-week" : "\(weeks)-week"
            return "+\(WeightFormatter.format(increment, unit: unit)) (\(period) progression)"
        case .waitingForInterval(let daysRemaining, _):
            let unitLabel = daysRemaining == 1 ? "day" : "days"
            return "Holding — next increase in \(daysRemaining) \(unitLabel)"
        case .heldFromLastSession:
            return "Held from last session"
        case .reducedByPercentage(let from, let percentage):
            let pct = Int((percentage * 100).rounded())
            return "Reduced \(pct)% from \(WeightFormatter.format(from, unit: unit))"
        case .manualCarryOver:
            return "Carried over from last session"
        }
    }
}

public struct WeightPrescription: Equatable, Sendable {
    public var weight: Double
    public var reason: PrescriptionReason

    public init(weight: Double, reason: PrescriptionReason) {
        self.weight = weight
        self.reason = reason
    }
}

public enum ProgressionEngine {
    public static func roundWeight(_ value: Double, toNearest increment: Double) -> Double {
        let clamped = max(0, value)
        guard increment > 0 else { return clamped }
        return (clamped / increment).rounded() * increment
    }

    public static func reducedWeight(
        from weight: Double,
        deloadPercentage: Double = 0.10,
        roundingIncrement: Double = 5.0
    ) -> Double {
        guard weight > 0 else { return 0 }
        let clampedPct = min(max(deloadPercentage, 0), 0.9)
        let raw = weight * (1.0 - clampedPct)
        var rounded = roundWeight(raw, toNearest: roundingIncrement)

        // Ensure a positive deload percentage actually steps down when rounding would otherwise snap back to the original weight.
        if clampedPct > 0 && rounded >= weight {
            let step = roundingIncrement > 0 ? roundingIncrement : 1.0
            rounded = max(0, weight - step)
        }
        return max(0, rounded)
    }

    public static func prescribe(
        for state: ExerciseProgressionState,
        on date: Date,
        calendar: Calendar = .current
    ) -> WeightPrescription {
        guard let lastWeight = state.lastPerformedWeight else {
            return WeightPrescription(
                weight: max(0, state.startingWeight),
                reason: .startingWeight
            )
        }

        switch state.lastOutcome {
        case .reduce:
            let nextWeight = reducedWeight(
                from: lastWeight,
                deloadPercentage: state.deloadPercentage,
                roundingIncrement: state.roundingIncrement
            )
            return WeightPrescription(
                weight: nextWeight,
                reason: .reducedByPercentage(from: lastWeight, percentage: state.deloadPercentage)
            )

        case .hold:
            return WeightPrescription(
                weight: max(0, lastWeight),
                reason: .heldFromLastSession
            )

        case .wentWell, .none:
            switch state.progressionMode {
            case .manual:
                return WeightPrescription(
                    weight: max(0, lastWeight),
                    reason: .manualCarryOver
                )

            case .everyWorkout:
                let increment = max(0, state.incrementAmount)
                return WeightPrescription(
                    weight: max(0, lastWeight + increment),
                    reason: .progressedEveryWorkout(increment: increment)
                )

            case .everyNWeeks:
                let weeks = max(1, state.intervalWeeks)
                let requiredDays = weeks * 7
                let anchor = state.lastProgressionAnchorDate ?? state.lastSessionDate ?? date
                let anchorStart = calendar.startOfDay(for: anchor)
                let currentStart = calendar.startOfDay(for: date)
                let elapsedDays = calendar.dateComponents([.day], from: anchorStart, to: currentStart).day ?? 0

                if elapsedDays >= requiredDays {
                    let increment = max(0, state.incrementAmount)
                    return WeightPrescription(
                        weight: max(0, lastWeight + increment),
                        reason: .progressedAfterInterval(weeks: weeks, increment: increment)
                    )
                } else {
                    let remaining = max(1, requiredDays - elapsedDays)
                    let nextDate = calendar.date(byAdding: .day, value: requiredDays, to: anchorStart) ?? date
                    return WeightPrescription(
                        weight: max(0, lastWeight),
                        reason: .waitingForInterval(daysRemaining: remaining, nextIncreaseDate: nextDate)
                    )
                }
            }
        }
    }

    public static func applyCompletedLog(
        to state: ExerciseProgressionState,
        actualWeight: Double,
        outcome: ExerciseOutcome,
        sessionDate: Date
    ) -> ExerciseProgressionState {
        var updated = state
        let previousWeight = state.lastPerformedWeight
        let sanitizedWeight = max(0, actualWeight)

        updated.lastPerformedWeight = sanitizedWeight
        updated.lastOutcome = outcome
        updated.lastSessionDate = sessionDate

        let weightChanged: Bool
        if let previousWeight {
            weightChanged = abs(sanitizedWeight - previousWeight) > 0.0001
        } else {
            weightChanged = true
        }

        if state.lastProgressionAnchorDate == nil
            || outcome == .hold
            || outcome == .reduce
            || weightChanged
        {
            updated.lastProgressionAnchorDate = sessionDate
        }

        return updated
    }

    /// Computes what the next session's weight will be if the user finishes today's exercise with `actualWeight` and `outcome`.
    public static func previewNextSession(
        from state: ExerciseProgressionState,
        actualWeight: Double,
        outcome: ExerciseOutcome,
        sessionDate: Date,
        nextSessionDate: Date? = nil,
        calendar: Calendar = .current
    ) -> WeightPrescription {
        let updated = applyCompletedLog(
            to: state,
            actualWeight: actualWeight,
            outcome: outcome,
            sessionDate: sessionDate
        )
        let targetDate = nextSessionDate ?? calendar.date(byAdding: .day, value: 2, to: sessionDate) ?? sessionDate
        return prescribe(for: updated, on: targetDate, calendar: calendar)
    }
}
