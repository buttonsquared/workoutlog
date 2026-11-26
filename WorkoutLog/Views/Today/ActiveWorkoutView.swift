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
            VStack(spacing: 0) {
                progressHeader

                ScrollView {
                    LazyVStack(spacing: 14) {
                        ForEach(drafts.indices, id: \.self) { index in
                            exerciseCard(for: index)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 14)
                }
                .background(Color(.systemGroupedBackground))

                finishFooter
            }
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

    private var progressHeader: some View {
        VStack(spacing: 8) {
            HStack {
                Text("\(ratedCount) of \(drafts.count) exercises rated")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.secondary)
                Spacer()
                TimelineView(.periodic(from: startedAt, by: 30)) { context in
                    let minutes = max(0, Int(context.date.timeIntervalSince(startedAt)) / 60)
                    Label("\(minutes)m", systemImage: "timer")
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }

            ProgressView(value: Double(ratedCount), total: Double(max(drafts.count, 1)))
                .tint(allRated ? .green : .accentColor)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(Color(.secondarySystemGroupedBackground))
    }

    @ViewBuilder
    private func exerciseCard(for index: Int) -> some View {
        let draft = drafts[index]

        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 8) {
                        Text(draft.exercise.name)
                            .font(.headline)
                        if !draft.exercise.setsRepsLabel.isEmpty {
                            Text(draft.exercise.setsRepsLabel)
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.secondary)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2)
                                .background(Color(.tertiarySystemFill), in: Capsule())
                        }
                    }

                    Text(draft.prescriptionReason.description(unit: draft.unit))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                Spacer()

                Button {
                    editingExercise = draft.exercise
                } label: {
                    Image(systemName: "slider.horizontal.3")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .padding(8)
                        .background(Color(.tertiarySystemFill), in: Circle())
                }
                .accessibilityLabel("Edit \(draft.exercise.name) progression rule")
            }

            // Weight target & fast inline override bar
            HStack(spacing: 12) {
                Button {
                    drafts[index].actualWeight = max(0, drafts[index].actualWeight - draft.roundingIncrement)
                } label: {
                    Image(systemName: "minus")
                        .font(.headline)
                        .frame(width: 40, height: 40)
                }
                .buttonStyle(.bordered)
                .clipShape(Circle())

                Button {
                    weightOverrideIndex = index
                } label: {
                    VStack(spacing: 2) {
                        Text(WeightFormatter.format(draft.actualWeight, unit: draft.unit))
                            .font(.title2.bold().monospacedDigit())
                            .foregroundStyle(.primary)

                        if draft.isOverridden {
                            Text("Overridden · target \(WeightFormatter.format(draft.prescribedWeight, unit: draft.unit))")
                                .font(.caption2.weight(.medium))
                                .foregroundStyle(.blue)
                        } else {
                            Text("Tap to edit weight")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
                    .background(Color(.tertiarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)

                Button {
                    drafts[index].actualWeight += draft.roundingIncrement
                } label: {
                    Image(systemName: "plus")
                        .font(.headline)
                        .frame(width: 40, height: 40)
                }
                .buttonStyle(.bordered)
                .clipShape(Circle())
            }

            goButton(for: index)

            // 3-Way Rating Buttons
            HStack(spacing: 8) {
                outcomeButton(
                    index: index,
                    outcome: .wentWell,
                    title: "Went Well",
                    icon: "checkmark.circle.fill",
                    tint: .green
                )
                outcomeButton(
                    index: index,
                    outcome: .hold,
                    title: "Hold",
                    icon: "pause.circle.fill",
                    tint: .orange
                )
                outcomeButton(
                    index: index,
                    outcome: .reduce,
                    title: "Reduce",
                    icon: "arrow.down.circle.fill",
                    tint: .red
                )
            }

            // Live preview of what next workout's weight will be
            if let outcome = draft.outcome {
                let preview = ProgressionEngine.previewNextSession(
                    from: draft.exercise.progressionState(program: program),
                    actualWeight: draft.actualWeight,
                    outcome: outcome,
                    sessionDate: Date()
                )
                HStack(spacing: 6) {
                    Image(systemName: "arrow.right.circle")
                        .font(.caption)
                    Text(nextSessionPreviewText(draft: draft, outcome: outcome, preview: preview))
                        .font(.caption.weight(.medium))
                }
                .foregroundStyle(outcomeTint(outcome))
                .padding(.top, 2)
            }
        }
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(
                    draft.outcome != nil ? outcomeTint(draft.outcome!).opacity(0.45) : Color.clear,
                    lineWidth: 1.5
                )
        )
    }

    @ViewBuilder
    private func goButton(for index: Int) -> some View {
        let draft = drafts[index]
        let warmupCount = draft.exercise.warmupSteps.count

        Button {
            runnerTarget = RunnerTarget(
                index: index,
                exerciseName: draft.exercise.name,
                unit: draft.unit,
                sets: draft.exercise.setPlan(workingWeight: draft.actualWeight, program: program)
            )
        } label: {
            HStack {
                Image(systemName: draft.setsCompleted ? "checkmark.circle.fill" : "play.fill")
                Text(draft.setsCompleted ? "Sets Done · Go Again" : "Go")
                    .fontWeight(.semibold)
                Spacer()
                Text(warmupCount == 0 ? "No warm-up" : "\(warmupCount) warm-up set\(warmupCount == 1 ? "" : "s")")
                    .font(.caption)
                    .opacity(0.8)
            }
            .padding(.vertical, 4)
        }
        .buttonStyle(.bordered)
        .tint(draft.setsCompleted ? .green : .accentColor)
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
                if isSelected {
                    drafts[index].outcome = nil
                } else {
                    drafts[index].outcome = outcome
                }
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
            .background(
                isSelected ? tint.opacity(0.18) : Color(.tertiarySystemGroupedBackground),
                in: RoundedRectangle(cornerRadius: 12, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(isSelected ? tint : Color.clear, lineWidth: 1.5)
            )
            .foregroundStyle(isSelected ? tint : .primary)
        }
        .buttonStyle(.plain)
    }

    private var finishFooter: some View {
        VStack(spacing: 0) {
            Divider()
            Button {
                if ratedCount < drafts.count {
                    showIncompleteAlert = true
                } else {
                    finalizeWorkout()
                }
            } label: {
                Text(allRated ? "Finish Workout" : "Finish Workout (\(ratedCount)/\(drafts.count))")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
            }
            .buttonStyle(.borderedProminent)
            .disabled(ratedCount == 0)
            .padding(16)
            .background(Color(.secondarySystemGroupedBackground))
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
