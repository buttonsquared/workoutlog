import SwiftUI

struct SessionDetailView: View {
    let session: WorkoutSession

    private var entries: [ExerciseLogEntry] { session.orderedEntries }

    var body: some View {
        List {
            Section {
                summaryCard
                    .listRowInsets(EdgeInsets(top: 18, leading: 18, bottom: 18, trailing: 18))
            }

            Section {
                ForEach(entries) { entry in
                    entryRow(entry)
                }
            } header: {
                sectionHeader("Exercises")
            }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(20)
        .navigationTitle(session.templateName)
        .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: - Summary

    private var summaryCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 4) {
                Text("COMPLETED")
                    .font(.caption.weight(.bold))
                    .tracking(1)
                    .foregroundStyle(Color.accentColor)
                Text(session.templateName)
                    .font(.title.bold())
                Text(session.completedAt.formatted(.dateTime.weekday(.wide).month(.abbreviated).day().hour().minute()))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            HStack(spacing: 10) {
                stat(value: session.durationSeconds > 0 ? formattedDuration(session.durationSeconds) : "—", label: "Duration")
                stat(value: "\(entries.count)", label: "Exercises")
                stat(value: "\(entries.filter { $0.outcome == .wentWell }.count)", label: "Went Well", tint: .green)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func stat(value: String, label: String, tint: Color = .primary) -> some View {
        VStack(spacing: 2) {
            Text(value)
                .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                .foregroundStyle(tint)
            Text(label)
                .font(.caption2.weight(.medium))
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    // MARK: - Rows

    private func entryRow(_ entry: ExerciseLogEntry) -> some View {
        let tint = outcomeColor(entry.outcome)

        return HStack(spacing: 12) {
            Image(systemName: outcomeIcon(entry.outcome))
                .font(.title3)
                .foregroundStyle(tint)

            VStack(alignment: .leading, spacing: 3) {
                Text(entry.exerciseName)
                    .font(.body.weight(.semibold))
                if !entry.setsRepsLabel.isEmpty {
                    Text(entry.setsRepsLabel)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if entry.wasOverridden {
                    Text("Target was \(WeightFormatter.format(entry.prescribedWeight, unit: entry.weightUnit))")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(Color.accentColor)
                }
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 4) {
                Text(WeightFormatter.format(entry.actualWeight, unit: entry.weightUnit))
                    .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                Text(entry.outcome.shortLabel)
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(tint)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(tint.opacity(0.14), in: Capsule())
            }
        }
        .padding(.vertical, 4)
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title.uppercased())
            .font(.caption.weight(.bold))
            .tracking(1)
            .foregroundStyle(.secondary)
    }

    private func outcomeColor(_ outcome: ExerciseOutcome) -> Color {
        switch outcome {
        case .wentWell: return .green
        case .hold: return .orange
        case .reduce: return .red
        }
    }

    private func outcomeIcon(_ outcome: ExerciseOutcome) -> String {
        switch outcome {
        case .wentWell: return "checkmark.circle.fill"
        case .hold: return "pause.circle.fill"
        case .reduce: return "arrow.down.circle.fill"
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
