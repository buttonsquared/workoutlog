import SwiftUI

struct SessionDetailView: View {
    let session: WorkoutSession

    var body: some View {
        List {
            Section("Session Summary") {
                LabeledContent("Workout", value: session.templateName)
                LabeledContent(
                    "Completed",
                    value: session.completedAt.formatted(.dateTime.weekday(.wide).month(.abbreviated).day().hour().minute())
                )
                if session.durationSeconds > 0 {
                    LabeledContent("Duration", value: formattedDuration(session.durationSeconds))
                }
            }

            Section("Exercises") {
                ForEach(session.orderedEntries) { entry in
                    HStack(alignment: .center) {
                        VStack(alignment: .leading, spacing: 4) {
                            HStack(spacing: 6) {
                                Text(entry.exerciseName)
                                    .font(.headline)
                                if !entry.setsRepsLabel.isEmpty {
                                    Text(entry.setsRepsLabel)
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(.secondary)
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 2)
                                        .background(Color(.tertiarySystemFill), in: Capsule())
                                }
                            }

                            if entry.wasOverridden {
                                Text("Target was \(WeightFormatter.format(entry.prescribedWeight, unit: entry.weightUnit))")
                                    .font(.caption)
                                    .foregroundStyle(.blue)
                            }
                        }

                        Spacer()

                        VStack(alignment: .trailing, spacing: 4) {
                            Text(WeightFormatter.format(entry.actualWeight, unit: entry.weightUnit))
                                .font(.headline.monospacedDigit())
                            Text(entry.outcome.shortLabel)
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(outcomeColor(entry.outcome))
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2)
                                .background(outcomeColor(entry.outcome).opacity(0.14), in: Capsule())
                        }
                    }
                    .padding(.vertical, 2)
                }
            }
        }
        .navigationTitle(session.templateName)
        .navigationBarTitleDisplayMode(.inline)
    }

    private func outcomeColor(_ outcome: ExerciseOutcome) -> Color {
        switch outcome {
        case .wentWell: return .green
        case .hold: return .orange
        case .reduce: return .red
        }
    }

    private func formattedDuration(_ seconds: Int) -> String {
        let minutes = seconds / 60
        if minutes < 1 {
            return "< 1 min"
        }
        let hours = minutes / 60
        let remainingMinutes = minutes % 60
        if hours > 0 {
            return "\(hours)h \(remainingMinutes)m"
        }
        return "\(minutes) min"
    }
}
