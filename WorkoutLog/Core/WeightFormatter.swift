import Foundation

public enum WeightFormatter {
    public static func format(_ weight: Double, unit: WeightUnit? = nil) -> String {
        let formatted: String
        if abs(weight.rounded() - weight) < 0.001 {
            formatted = String(format: "%.0f", weight.rounded())
        } else if abs((weight * 10).rounded() - (weight * 10)) < 0.001 {
            formatted = String(format: "%.1f", weight)
        } else {
            formatted = String(format: "%.2f", weight)
        }

        if let unit {
            return "\(formatted) \(unit.displayName)"
        }
        return formatted
    }
}
