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
            VStack(spacing: 20) {
                progressHeader

                if let restEndsAt {
                    restTimerCard(endsAt: restEndsAt)
                }

                if let currentSet {
                    currentSetCard(currentSet)
                }

                setList

                Spacer(minLength: 0)

                Button {
                    advance()
                } label: {
                    Label(
                        isLastSet ? "Finish \(exerciseName)" : "Done — Next Set",
                        systemImage: isLastSet ? "flag.checkered" : "checkmark"
                    )
                    .font(.title3.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 16)
                }
                .buttonStyle(.borderedProminent)
                .tint(isLastSet ? .green : .accentColor)
            }
            .padding(16)
            .background(Color(.systemGroupedBackground))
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
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.secondary)
                Spacer()
            }
            ProgressView(value: Double(currentIndex), total: Double(max(sets.count, 1)))
        }
    }

    private func restTimerCard(endsAt: Date) -> some View {
        TimelineView(.periodic(from: .now, by: 0.25)) { context in
            let remaining = max(0, Int(endsAt.timeIntervalSince(context.date).rounded(.up)))
            let done = remaining == 0

            VStack(spacing: 10) {
                Text(done ? "REST OVER — GO!" : "RESTING")
                    .font(.caption.weight(.bold))
                    .tracking(0.8)
                    .foregroundStyle(done ? .green : .secondary)

                Text(SetPlanner.formatDuration(remaining))
                    .font(.system(size: 64, weight: .bold, design: .rounded).monospacedDigit())
                    .foregroundStyle(done ? .green : .primary)

                ProgressView(
                    value: Double(restTotalSeconds - remaining),
                    total: Double(max(restTotalSeconds, 1))
                )
                .tint(done ? .green : .orange)

                HStack(spacing: 12) {
                    Button("+30s") { addRest(30) }
                        .buttonStyle(.bordered)
                    Button(done ? "Dismiss" : "Skip Rest") { stopRest() }
                        .buttonStyle(.bordered)
                }
                .font(.subheadline.weight(.semibold))
            }
            .frame(maxWidth: .infinity)
            .padding(18)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
    }

    private func currentSetCard(_ set: PlannedSet) -> some View {
        VStack(spacing: 8) {
            Text(kindLabel(set.kind))
                .font(.caption.weight(.bold))
                .tracking(0.8)
                .foregroundStyle(set.isWarmup ? .orange : .accentColor)

            Text(WeightFormatter.format(set.weight, unit: unit))
                .font(.system(size: 44, weight: .bold, design: .rounded).monospacedDigit())

            HStack(spacing: 8) {
                Text(set.repsDisplay)
                    .font(.title3.weight(.semibold))
                if set.isWarmup {
                    Text(set.loadLabel)
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Color(.tertiarySystemFill), in: Capsule())
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(20)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private var setList: some View {
        ScrollView {
            VStack(spacing: 6) {
                ForEach(Array(sets.enumerated()), id: \.offset) { idx, set in
                    HStack {
                        Image(systemName: idx < currentIndex ? "checkmark.circle.fill" : (idx == currentIndex ? "circle.inset.filled" : "circle"))
                            .foregroundStyle(idx < currentIndex ? .green : (idx == currentIndex ? Color.accentColor : .secondary))
                        Text(set.isWarmup ? "Warm-up · \(set.loadLabel)" : "Working set")
                            .font(.subheadline)
                        Spacer()
                        Text("\(WeightFormatter.format(set.weight, unit: unit)) × \(set.reps.map(String.init) ?? set.repsText ?? "")")
                            .font(.subheadline.monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                    .opacity(idx < currentIndex ? 0.55 : 1)
                }
            }
            .padding(14)
        }
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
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
