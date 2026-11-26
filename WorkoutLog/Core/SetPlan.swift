import Foundation

/// One warm-up set configured on an exercise, e.g. "Bar × 10" or "50% × 5".
public struct WarmupStep: Codable, Equatable, Hashable, Identifiable, Sendable {
    public enum Load: Codable, Equatable, Hashable, Sendable {
        /// Just the empty bar (program bar weight).
        case bar
        /// A fraction of the working weight (0.5 = 50%).
        case percent(Double)
    }

    public var id: UUID
    public var load: Load
    public var reps: Int

    public init(id: UUID = UUID(), load: Load, reps: Int) {
        self.id = id
        self.load = load
        self.reps = reps
    }

    public var label: String {
        switch load {
        case .bar:
            return "Bar × \(reps)"
        case .percent(let fraction):
            return "\(Int((fraction * 100).rounded()))% × \(reps)"
        }
    }
}

/// A single set the lifter performs, warm-up or working.
public struct PlannedSet: Equatable, Sendable {
    public enum Kind: Equatable, Sendable {
        case warmup(index: Int, of: Int)
        case working(index: Int, of: Int)
    }

    public var kind: Kind
    public var weight: Double
    public var reps: Int?
    /// Free-form reps text when the sets×reps label couldn't be parsed (e.g. "AMRAP").
    public var repsText: String?
    /// Short description such as "Bar", "50%" or "Working".
    public var loadLabel: String
    /// Seconds to rest *after* this set. `nil` on the final set.
    public var restAfterSeconds: Int?

    public var isWarmup: Bool {
        if case .warmup = kind { return true }
        return false
    }

    public var repsDisplay: String {
        if let reps { return "\(reps) reps" }
        return repsText ?? ""
    }
}

public enum SetPlanner {
    public static let defaultRestSeconds = 180

    /// Parses labels such as "3×5", "3x5", "3 X 5" or "5" into (sets, reps).
    public static func parseSetsReps(_ label: String) -> (sets: Int, reps: Int?)? {
        let cleaned = label.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleaned.isEmpty else { return nil }
        let separators = CharacterSet(charactersIn: "×xX*")
        let parts = cleaned
            .components(separatedBy: separators)
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }

        if parts.count == 2, let sets = Int(parts[0]), sets > 0 {
            return (sets, Int(parts[1]))
        }
        if parts.count == 1, let sets = Int(parts[0]), sets > 0 {
            return (sets, nil)
        }
        return nil
    }

    public static func warmupWeight(
        for load: WarmupStep.Load,
        workingWeight: Double,
        barWeight: Double,
        roundingIncrement: Double
    ) -> Double {
        switch load {
        case .bar:
            return barWeight
        case .percent(let fraction):
            let raw = workingWeight * fraction
            let rounded = roundingIncrement > 0
                ? (raw / roundingIncrement).rounded() * roundingIncrement
                : raw
            // Never prescribe less than the empty bar.
            return max(barWeight, rounded)
        }
    }

    public static func plan(
        warmups: [WarmupStep],
        setsRepsLabel: String,
        workingWeight: Double,
        barWeight: Double,
        roundingIncrement: Double,
        warmupRestSeconds: Int,
        workingRestSeconds: Int
    ) -> [PlannedSet] {
        var result: [PlannedSet] = []

        for (idx, step) in warmups.enumerated() {
            let loadLabel: String
            switch step.load {
            case .bar: loadLabel = "Bar"
            case .percent(let fraction): loadLabel = "\(Int((fraction * 100).rounded()))%"
            }
            result.append(
                PlannedSet(
                    kind: .warmup(index: idx + 1, of: warmups.count),
                    weight: warmupWeight(
                        for: step.load,
                        workingWeight: workingWeight,
                        barWeight: barWeight,
                        roundingIncrement: roundingIncrement
                    ),
                    reps: step.reps,
                    repsText: nil,
                    loadLabel: loadLabel,
                    restAfterSeconds: max(0, warmupRestSeconds)
                )
            )
        }

        let parsed = parseSetsReps(setsRepsLabel)
        let setCount = parsed?.sets ?? 1
        for idx in 0..<setCount {
            result.append(
                PlannedSet(
                    kind: .working(index: idx + 1, of: setCount),
                    weight: workingWeight,
                    reps: parsed?.reps,
                    repsText: parsed == nil ? setsRepsLabel : nil,
                    loadLabel: "Working",
                    restAfterSeconds: max(0, workingRestSeconds)
                )
            )
        }

        if !result.isEmpty {
            result[result.count - 1].restAfterSeconds = nil
        }
        return result
    }

    public static func formatDuration(_ seconds: Int) -> String {
        let clamped = max(0, seconds)
        return String(format: "%d:%02d", clamped / 60, clamped % 60)
    }
}
