import SwiftUI
import UIKit

/// Walks through an exercise one set at a time (warm-ups, then working sets),
/// starting a rest timer after each set.
struct ExerciseRunnerView: View {
    @Environment(\.dismiss) private var dismiss

    let exerciseName: String
    let unit: WeightUnit
    let sets: [PlannedSet]
    let onFinish: () -> Void

    @State private var currentIndex = 0
    @State private var restEndsAt: Date?
    @State private var restTotalSeconds = 0
    @State private var restFinishedAlerted = false
    @State private var showCancelConfirm = false

    private let ticker = Timer.publish(every: 0.5, on: .main, in: .common).autoconnect()

    private var currentSet: PlannedSet? {
        sets.indices.contains(currentIndex) ? sets[currentIndex] : nil
    }

    private var isLastSet: Bool {
        currentIndex >= sets.count - 1
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    progressHeader

                    if let restEndsAt {
                        restTimerCard(endsAt: restEndsAt)
                            .transition(.opacity.combined(with: .scale(scale: 0.97)))
                    }

                    if let currentSet {
                        currentSetCard(currentSet)
                    }

                    setChecklist
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 16)
                .animation(.easeInOut(duration: 0.2), value: restEndsAt)
            }
            .background(Color(.systemGroupedBackground))
            .safeAreaInset(edge: .bottom) { primaryButton }
            .navigationTitle(exerciseName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if currentIndex > 0 {
                            showCancelConfirm = true
                        } else {
                            cancel()
                        }
                    }
                }
            }
            .confirmationDialog(
                "Stop \(exerciseName)?",
                isPresented: $showCancelConfirm,
                titleVisibility: .visible
            ) {
                Button("Stop & Go Back", role: .destructive) { cancel() }
                Button("Keep Going", role: .cancel) {}
            } message: {
                Text("You'll return to the workout list. You can still rate this exercise there.")
            }
            .onReceive(ticker) { now in
                checkRestFinished(now: now)
            }
            .onAppear {
                UIApplication.shared.isIdleTimerDisabled = true
                RestAlarm.shared.requestAuthorizationIfNeeded()
            }
            .onDisappear {
                UIApplication.shared.isIdleTimerDisabled = false
                RestAlarm.shared.cancel()
            }
        }
    }

    // MARK: - Sections

    private var progressHeader: some View {
        VStack(spacing: 8) {
            HStack {
                Text("Set \(min(currentIndex + 1, sets.count)) of \(sets.count)")
                Spacer()
                Text(currentSet?.isWarmup == true ? "Warm-up" : "Working")
            }
            .font(.footnote.weight(.medium))
            .foregroundStyle(.secondary)

            ProgressView(value: Double(currentIndex), total: Double(max(sets.count, 1)))
                .tint(.accentColor)
        }
    }

    private func restTimerCard(endsAt: Date) -> some View {
        TimelineView(.periodic(from: .now, by: 0.25)) { context in
            let remaining = max(0, Int(endsAt.timeIntervalSince(context.date).rounded(.up)))
            let done = remaining == 0

            VStack(spacing: 6) {
                Text(done ? "REST OVER — GO!" : "RESTING")
                    .font(.caption.weight(.bold))
                    .tracking(1)
                    .foregroundStyle(done ? .green : .secondary)

                Text(SetPlanner.formatDuration(remaining))
                    .accessibilityIdentifier("rest-timer")
                    .font(.system(size: 72, weight: .bold, design: .rounded).monospacedDigit())
                    .foregroundStyle(done ? .green : .primary)
                    .contentTransition(.numericText(countsDown: true))

                ProgressView(
                    value: Double(restTotalSeconds - remaining),
                    total: Double(max(restTotalSeconds, 1))
                )
                .tint(done ? .green : .orange)
                .padding(.horizontal, 20)

                HStack(spacing: 10) {
                    secondaryPill("+30s") { addRest(30) }
                        .accessibilityIdentifier("rest-add30")
                    secondaryPill(done ? "Dismiss" : "Skip Rest") { stopRest() }
                        .accessibilityIdentifier("rest-skip")
                }
                .padding(.top, 8)
            }
            .frame(maxWidth: .infinity)
            .padding(18)
            .background(
                LinearGradient(
                    colors: [Color(.secondarySystemGroupedBackground), Color.orange.opacity(done ? 0 : 0.06)],
                    startPoint: .top,
                    endPoint: .bottom
                ),
                in: RoundedRectangle(cornerRadius: 22, style: .continuous)
            )
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        }
    }

    private func secondaryPill(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .padding(.horizontal, 18)
                .padding(.vertical, 9)
                .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(.plain)
        .foregroundStyle(Color.accentColor)
    }

    private func currentSetCard(_ set: PlannedSet) -> some View {
        VStack(spacing: 4) {
            Text(kindLabel(set.kind))
                .font(.caption.weight(.bold))
                .tracking(1)
                .foregroundStyle(set.isWarmup ? Color.orange : Color.accentColor)
                .accessibilityIdentifier("current-set-kind")

            Text(WeightFormatter.format(set.weight, unit: unit))
                .font(.system(size: 46, weight: .bold, design: .rounded).monospacedDigit())
                .accessibilityIdentifier("current-set-weight")

            HStack(spacing: 8) {
                Text(set.repsDisplay)
                    .font(.title3.weight(.semibold))
                if set.isWarmup {
                    Text(set.loadLabel)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 3)
                        .background(Color(.tertiarySystemFill), in: Capsule())
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 20)
        .padding(.horizontal, 18)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private var setChecklist: some View {
        VStack(spacing: 0) {
            ForEach(Array(sets.enumerated()), id: \.offset) { idx, set in
                let isDone = idx < currentIndex
                let isCurrent = idx == currentIndex

                HStack(spacing: 12) {
                    statusIcon(isDone: isDone, isCurrent: isCurrent)

                    Text(set.isWarmup ? "Warm-up · \(set.loadLabel)" : "Working set")
                        .font(.subheadline.weight(isCurrent ? .semibold : .regular))
                        .foregroundStyle(isDone ? .secondary : .primary)

                    Spacer()

                    Text("\(WeightFormatter.format(set.weight)) × \(set.reps.map(String.init) ?? set.repsText ?? "")")
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 10)

                if idx < sets.count - 1 {
                    Divider().padding(.leading, 34)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 4)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    @ViewBuilder
    private func statusIcon(isDone: Bool, isCurrent: Bool) -> some View {
        if isDone {
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(.green)
                .font(.title3)
        } else if isCurrent {
            Image(systemName: "record.circle.fill")
                .foregroundStyle(Color.accentColor)
                .font(.title3)
        } else {
            Image(systemName: "circle")
                .foregroundStyle(Color(.tertiaryLabel))
                .font(.title3)
        }
    }

    private var primaryButton: some View {
        Button {
            advance()
        } label: {
            Label(
                isLastSet ? "Finish \(exerciseName)" : "Done — Next Set",
                systemImage: isLastSet ? "flag.checkered" : "checkmark"
            )
            .font(.title3.weight(.semibold))
            .frame(maxWidth: .infinity)
            .frame(height: 58)
            .foregroundStyle(.white)
            .background(
                isLastSet ? Color.green : Color.accentColor,
                in: RoundedRectangle(cornerRadius: 16, style: .continuous)
            )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("runner-next")
        .padding(.horizontal, 16)
        .padding(.top, 8)
        .padding(.bottom, 8)
        .background(Color(.systemGroupedBackground))
    }

    // MARK: - Actions

    private func advance() {
        guard let set = currentSet else { return }

        if isLastSet {
            stopRest()
            onFinish()
            dismiss()
            return
        }

        currentIndex += 1
        if let rest = set.restAfterSeconds, rest > 0 {
            startRest(seconds: rest)
        } else {
            stopRest()
        }
    }

    private func startRest(seconds: Int) {
        restTotalSeconds = seconds
        restEndsAt = Date().addingTimeInterval(TimeInterval(seconds))
        restFinishedAlerted = false
        scheduleAlarm(in: seconds)
    }

    private func addRest(_ seconds: Int) {
        let now = Date()
        let base = max(restEndsAt ?? now, now)
        let newEnd = base.addingTimeInterval(TimeInterval(seconds))
        restTotalSeconds += seconds
        restEndsAt = newEnd
        restFinishedAlerted = false
        scheduleAlarm(in: Int(newEnd.timeIntervalSince(now).rounded()))
    }

    private func stopRest() {
        restEndsAt = nil
        RestAlarm.shared.cancel()
    }

    private func cancel() {
        stopRest()
        dismiss()
    }

    private func scheduleAlarm(in seconds: Int) {
        let next = currentSet.map { "\(kindLabel($0.kind).capitalized): \(WeightFormatter.format($0.weight, unit: unit)) × \($0.reps.map(String.init) ?? $0.repsText ?? "")" } ?? ""
        RestAlarm.shared.schedule(in: seconds, title: "Rest over — \(exerciseName)", body: next)
    }

    private func checkRestFinished(now: Date) {
        guard let restEndsAt, !restFinishedAlerted, now >= restEndsAt else { return }
        restFinishedAlerted = true
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    private func kindLabel(_ kind: PlannedSet.Kind) -> String {
        switch kind {
        case .warmup(let index, let total):
            return "WARM-UP \(index) OF \(total)"
        case .working(let index, let total):
            return "WORKING SET \(index) OF \(total)"
        }
    }
}
