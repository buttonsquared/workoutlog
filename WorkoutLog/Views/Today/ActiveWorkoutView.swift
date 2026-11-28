import SwiftUI
import SwiftData

struct ActiveWorkoutView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    let program: WorkoutProgram
    let template: WorkoutTemplate
    let onComplete: () -> Void

    @State private var startedAt: Date = Date()
    @State private var drafts: [ActiveExerciseDraft] = []
    @State private var weightOverrideIndex: Int?
    @State private var editingExercise: Exercise?
    @State private var showDiscardAlert = false
    @State private var showIncompleteAlert = false
    @State private var runnerTarget: RunnerTarget?

    private struct RunnerTarget: Identifiable {
        let id = UUID()
        let index: Int
        let exerciseName: String
        let unit: WeightUnit
        let sets: [PlannedSet]
    }

    private var ratedCount: Int {
        drafts.filter { $0.outcome != nil }.count
    }

    private var allRated: Bool {
        !drafts.isEmpty && ratedCount == drafts.count
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    progressHeader

                    ForEach(drafts.indices, id: \.self) { index in
                        exerciseCard(for: index)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 16)
            }
            .background(Color(.systemGroupedBackground))
            .safeAreaInset(edge: .bottom) { finishFooter }
            .navigationTitle(template.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if ratedCount > 0 {
                            showDiscardAlert = true
                        } else {
                            dismiss()
                        }
                    }
                }
            }
            .onAppear {
                if drafts.isEmpty {
                    buildDrafts()
                }
            }
            .sheet(
                isPresented: Binding(
                    get: { weightOverrideIndex != nil },
                    set: { if !$0 { weightOverrideIndex = nil } }
                )
            ) {
                if let idx = weightOverrideIndex, drafts.indices.contains(idx) {
                    WeightOverrideSheet(
                        exerciseName: drafts[idx].exercise.name,
                        prescribedWeight: drafts[idx].prescribedWeight,
                        unit: drafts[idx].unit,
                        stepIncrement: drafts[idx].roundingIncrement,
                        actualWeight: $drafts[idx].actualWeight
                    )
                }
            }
            .fullScreenCover(item: $runnerTarget) { target in
                ExerciseRunnerView(
                    exerciseName: target.exerciseName,
                    unit: target.unit,
                    sets: target.sets
                ) {
                    if drafts.indices.contains(target.index) {
                        drafts[target.index].setsCompleted = true
                    }
                }
            }
            .sheet(item: $editingExercise) { exercise in
                ExerciseEditorSheet(program: program, template: template, exercise: exercise) {
                    refreshPrescription(for: exercise)
                }
            }
            .alert("Discard Workout?", isPresented: $showDiscardAlert) {
                Button("Discard", role: .destructive) {
                    dismiss()
                }
                Button("Keep Going", role: .cancel) {}
            } message: {
                Text("Your ratings for this session won't be saved and your rotation won't advance.")
            }
            .alert("Unrated Exercises", isPresented: $showIncompleteAlert) {
                Button("Finish & Log Rated (\(ratedCount))") {
                    finalizeWorkout()
                }
                Button("Go Back", role: .cancel) {}
            } message: {
                Text("\(drafts.count - ratedCount) exercise(s) don't have a rating yet. Unrated exercises will be skipped and keep their current weight.")
            }
        }
    }

    // MARK: - Header

    private var progressHeader: some View {
        VStack(spacing: 8) {
            HStack {
                Text("\(ratedCount) of \(drafts.count) rated")
                Spacer()
                TimelineView(.periodic(from: startedAt, by: 30)) { context in
                    let minutes = max(0, Int(context.date.timeIntervalSince(startedAt)) / 60)
                    Label("\(minutes) min", systemImage: "timer")
                        .monospacedDigit()
                }
            }
            .font(.footnote.weight(.medium))
            .foregroundStyle(.secondary)

            ProgressView(value: Double(ratedCount), total: Double(max(drafts.count, 1)))
                .tint(allRated ? .green : .accentColor)
        }
    }

    // MARK: - Exercise Card

    @ViewBuilder
    private func exerciseCard(for index: Int) -> some View {
        let draft = drafts[index]

        VStack(spacing: 16) {
            // Title row
            HStack(alignment: .top, spacing: 12) {
                statusIcon(for: draft)

                VStack(alignment: .leading, spacing: 3) {
                    Text(draft.exercise.name)
                        .font(.headline)
                    Text(subtitle(for: draft))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(draft.prescriptionReason.description(unit: draft.unit))
                        .font(.caption.weight(.medium))
                        .foregroundStyle(reasonColor(draft.prescriptionReason))
                }

                Spacer()

                Button {
                    editingExercise = draft.exercise
                } label: {
                    Image(systemName: "slider.horizontal.3")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(Color.accentColor)
                        .frame(width: 36, height: 36)
                        .background(Color(.tertiarySystemFill), in: Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Edit \(draft.exercise.name) settings")
            }

            // Weight with inline -/+ override
            HStack(spacing: 12) {
                stepButton(systemImage: "minus") {
                    drafts[index].actualWeight = max(0, drafts[index].actualWeight - draft.roundingIncrement)
                }

                Button {
                    weightOverrideIndex = index
                } label: {
                    VStack(spacing: 2) {
                        Text(WeightFormatter.format(draft.actualWeight, unit: draft.unit))
                            .font(.system(size: 38, weight: .bold, design: .rounded).monospacedDigit())
                            .foregroundStyle(.primary)
                        if draft.isOverridden {
                            Text("Target \(WeightFormatter.format(draft.prescribedWeight, unit: draft.unit))")
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(Color.accentColor)
                        } else {
                            Text("Tap to edit")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("weight-\(draft.exercise.name)")

                stepButton(systemImage: "plus") {
                    drafts[index].actualWeight += draft.roundingIncrement
                }
            }

            goButton(for: index)

            // Rating
            HStack(spacing: 8) {
                outcomeButton(index: index, outcome: .wentWell, title: "Went Well", icon: "checkmark.circle.fill", tint: .green)
                outcomeButton(index: index, outcome: .hold, title: "Hold", icon: "pause.circle.fill", tint: .orange)
                outcomeButton(index: index, outcome: .reduce, title: "Reduce", icon: "arrow.down.circle.fill", tint: .red)
            }

            if let outcome = draft.outcome {
                let preview = ProgressionEngine.previewNextSession(
                    from: draft.exercise.progressionState(program: program),
                    actualWeight: draft.actualWeight,
                    outcome: outcome,
                    sessionDate: Date()
                )
                HStack(spacing: 6) {
                    Image(systemName: "arrow.right.circle")
                    Text(nextSessionPreviewText(draft: draft, outcome: outcome, preview: preview))
                    Spacer(minLength: 0)
                }
                .font(.caption.weight(.medium))
                .foregroundStyle(outcomeTint(outcome))
            }
        }
        .padding(18)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .strokeBorder(draft.outcome.map { outcomeTint($0).opacity(0.5) } ?? .clear, lineWidth: 1.5)
        )
    }

    @ViewBuilder
    private func statusIcon(for draft: ActiveExerciseDraft) -> some View {
        if let outcome = draft.outcome {
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(outcomeTint(outcome))
                .font(.title3)
        } else if draft.setsCompleted {
            Image(systemName: "record.circle.fill")
                .foregroundStyle(Color.accentColor)
                .font(.title3)
        } else {
            Image(systemName: "circle")
                .foregroundStyle(Color(.tertiaryLabel))
                .font(.title3)
        }
    }

    private func subtitle(for draft: ActiveExerciseDraft) -> String {
        let warmups = draft.exercise.warmupSteps.count
        var parts: [String] = []
        if !draft.exercise.setsRepsLabel.isEmpty { parts.append(draft.exercise.setsRepsLabel) }
        parts.append(warmups == 0 ? "No warm-up" : "\(warmups) warm-up set\(warmups == 1 ? "" : "s")")
        parts.append("Rest \(SetPlanner.formatDuration(draft.exercise.restSeconds))")
        return parts.joined(separator: " · ")
    }

    private func stepButton(systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.headline)
                .foregroundStyle(Color.accentColor)
                .frame(width: 44, height: 44)
                .background(Color(.tertiarySystemFill), in: Circle())
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private func goButton(for index: Int) -> some View {
        let draft = drafts[index]
        let done = draft.setsCompleted

        Button {
            runnerTarget = RunnerTarget(
                index: index,
                exerciseName: draft.exercise.name,
                unit: draft.unit,
                sets: draft.exercise.setPlan(workingWeight: draft.actualWeight, program: program)
            )
        } label: {
            Label(done ? "Sets Done · Go Again" : "Go", systemImage: done ? "checkmark" : "play.fill")
                .font(.headline)
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .foregroundStyle(done ? Color.green : Color.white)
                .background(
                    done ? AnyShapeStyle(Color(.tertiarySystemFill)) : AnyShapeStyle(Color.accentColor),
                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("go-\(draft.exercise.name)")
    }

    @ViewBuilder
    private func outcomeButton(
        index: Int,
        outcome: ExerciseOutcome,
        title: String,
        icon: String,
        tint: Color
    ) -> some View {
        let isSelected = drafts[index].outcome == outcome

        Button {
            withAnimation(.easeInOut(duration: 0.15)) {
                drafts[index].outcome = isSelected ? nil : outcome
            }
        } label: {
            VStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.body)
                Text(title)
                    .font(.caption.weight(.semibold))
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 10)
            .foregroundStyle(isSelected ? tint : .secondary)
            .background(
                isSelected ? AnyShapeStyle(tint.opacity(0.15)) : AnyShapeStyle(Color(.tertiarySystemFill)),
                in: RoundedRectangle(cornerRadius: 12, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(isSelected ? tint : .clear, lineWidth: 1.5)
            )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("rate-\(outcome.rawValue)-\(drafts[index].exercise.name)")
    }

    // MARK: - Footer

    private var finishFooter: some View {
        Button {
            if ratedCount < drafts.count {
                showIncompleteAlert = true
            } else {
                finalizeWorkout()
            }
        } label: {
            Label(
                allRated ? "Finish Workout" : "Finish Workout (\(ratedCount)/\(drafts.count))",
                systemImage: allRated ? "flag.checkered" : "checkmark"
            )
            .font(.title3.weight(.semibold))
            .frame(maxWidth: .infinity)
            .frame(height: 58)
            .foregroundStyle(ratedCount == 0 ? Color(.tertiaryLabel) : .white)
            .background(
                ratedCount == 0 ? Color(.tertiarySystemFill) : (allRated ? Color.green : Color.accentColor),
                in: RoundedRectangle(cornerRadius: 16, style: .continuous)
            )
        }
        .buttonStyle(.plain)
        .disabled(ratedCount == 0)
        .accessibilityIdentifier("finish-workout")
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(Color(.systemGroupedBackground))
    }

    private func reasonColor(_ reason: PrescriptionReason) -> Color {
        switch reason {
        case .progressedEveryWorkout, .progressedAfterInterval:
            return .green
        case .heldFromLastSession:
            return .orange
        case .reducedByPercentage:
            return .red
        case .startingWeight, .waitingForInterval, .manualCarryOver:
            return .secondary
        }
    }

    private func buildDrafts() {
        let now = Date()
        drafts = template.orderedExercises.map { exercise in
            let prescription = exercise.prescription(on: now, program: program)
            return ActiveExerciseDraft(
                exercise: exercise,
                prescribedWeight: prescription.weight,
                prescriptionReason: prescription.reason,
                unit: exercise.effectiveUnit(program: program),
                roundingIncrement: exercise.effectiveRoundingIncrement(program: program),
                actualWeight: prescription.weight,
                outcome: nil
            )
        }
    }

    private func refreshPrescription(for exercise: Exercise) {
        guard let index = drafts.firstIndex(where: { $0.exercise.id == exercise.id }) else { return }
        let existing = drafts[index]
        let prescription = exercise.prescription(on: Date(), program: program)
        drafts[index] = ActiveExerciseDraft(
            exercise: exercise,
            prescribedWeight: prescription.weight,
            prescriptionReason: prescription.reason,
            unit: exercise.effectiveUnit(program: program),
            roundingIncrement: exercise.effectiveRoundingIncrement(program: program),
            actualWeight: existing.isOverridden ? existing.actualWeight : prescription.weight,
            outcome: existing.outcome,
            setsCompleted: existing.setsCompleted
        )
    }

    private func finalizeWorkout() {
        WorkoutSessionService.completeWorkout(
            program: program,
            template: template,
            drafts: drafts,
            startedAt: startedAt,
            completedAt: Date(),
            in: modelContext
        )
        onComplete()
        dismiss()
    }

    private func outcomeTint(_ outcome: ExerciseOutcome) -> Color {
        switch outcome {
        case .wentWell: return .green
        case .hold: return .orange
        case .reduce: return .red
        }
    }

    private func nextSessionPreviewText(
        draft: ActiveExerciseDraft,
        outcome: ExerciseOutcome,
        preview: WeightPrescription
    ) -> String {
        let formattedNext = WeightFormatter.format(preview.weight, unit: draft.unit)
        switch outcome {
        case .reduce:
            let pct = Int((program.deloadPercentage * 100).rounded())
            return "Next workout: \(formattedNext) (-\(pct)%, then climbs again)"
        case .hold:
            return "Next workout: Hold at \(formattedNext)"
        case .wentWell:
            switch draft.exercise.progressionMode {
            case .everyWorkout:
                return "Next workout: \(formattedNext)"
            case .everyNWeeks:
                let weeks = max(1, draft.exercise.intervalWeeks)
                let label = weeks == 1 ? "1 week" : "\(weeks) weeks"
                let bump = WeightFormatter.format(draft.actualWeight + draft.exercise.incrementAmount, unit: draft.unit)
                return "Next: \(formattedNext) (increases to \(bump) every \(label))"
            case .manual:
                return "Next workout: \(formattedNext) (manual carry-over)"
            }
        }
    }
}
