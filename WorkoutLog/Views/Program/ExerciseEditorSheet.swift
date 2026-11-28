import SwiftUI
import SwiftData

struct ExerciseEditorSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    let program: WorkoutProgram
    var template: WorkoutTemplate? = nil
    let exercise: Exercise?
    var onSave: (() -> Void)? = nil

    @State private var name: String = ""
    @State private var setsRepsLabel: String = "3×5"
    @State private var weightText: String = "45"
    @State private var progressionMode: ProgressionMode = .everyWorkout
    @State private var incrementText: String = "5"
    @State private var intervalWeeks: Int = 1
    @State private var selectedTemplateIDs: Set<UUID> = []
    @State private var useCustomUnit: Bool = false
    @State private var customUnit: WeightUnit = .lbs
    @State private var useCustomRounding: Bool = false
    @State private var customRounding: Double = 5.0
    @State private var warmups: [WarmupStep] = []
    @State private var warmupRestSeconds: Int = SetPlanner.defaultRestSeconds
    @State private var restSeconds: Int = SetPlanner.defaultRestSeconds

    private var isEditing: Bool { exercise != nil }

    private var allTemplatesSelected: Bool {
        let allIDs = Set(program.orderedTemplates.map(\.id))
        return !allIDs.isEmpty && allIDs.isSubset(of: selectedTemplateIDs)
    }

    private var effectiveUnit: WeightUnit {
        useCustomUnit ? customUnit : program.defaultWeightUnit
    }

    private var canSave: Bool {
        !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Exercise Name (e.g., Squat)", text: $name)
                    TextField("Sets × Reps (e.g., 3×5)", text: $setsRepsLabel)

                    HStack {
                        Text(exercise?.lastPerformedWeight == nil ? "Starting Weight" : "Current Weight")
                        Spacer()
                        TextField("0", text: $weightText)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.trailing)
                            .frame(width: 90)
                        Text(effectiveUnit.displayName)
                            .foregroundStyle(.secondary)
                    }
                } header: {
                    sectionHeader("Exercise Details")
                }

                Section {
                    Picker("Progression", selection: $progressionMode) {
                        ForEach(ProgressionMode.allCases) { mode in
                            Text(mode.displayName).tag(mode)
                        }
                    }

                    if progressionMode != .manual {
                        HStack {
                            Text("Increase By")
                            Spacer()
                            TextField("5", text: $incrementText)
                                .keyboardType(.decimalPad)
                                .multilineTextAlignment(.trailing)
                                .frame(width: 80)
                            Text(effectiveUnit.displayName)
                                .foregroundStyle(.secondary)
                        }
                    }

                    if progressionMode == .everyNWeeks {
                        Stepper(
                            value: $intervalWeeks,
                            in: 1...12
                        ) {
                            HStack {
                                Text("Every")
                                Spacer()
                                Text(intervalWeeks == 1 ? "1 week" : "\(intervalWeeks) weeks")
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                } header: {
                    sectionHeader("Weight Progression Rule")
                } footer: {
                    Text(progressionFooterText)
                }

                warmupSection

                restSection

                Section {
                    let orderedTemplates = program.orderedTemplates
                    if orderedTemplates.isEmpty {
                        Text("Add workout days (e.g., Day A, Day B) in the Program tab to assign this exercise.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else {
                        if orderedTemplates.count >= 2 {
                            Toggle(
                                "Every Workout Day",
                                isOn: Binding(
                                    get: { allTemplatesSelected },
                                    set: { isOn in
                                        if isOn {
                                            selectedTemplateIDs = Set(orderedTemplates.map(\.id))
                                        } else {
                                            selectedTemplateIDs.removeAll()
                                        }
                                    }
                                )
                            )
                        }

                        ForEach(orderedTemplates) { day in
                            let isSelected = selectedTemplateIDs.contains(day.id)
                            Button {
                                if isSelected {
                                    selectedTemplateIDs.remove(day.id)
                                } else {
                                    selectedTemplateIDs.insert(day.id)
                                }
                            } label: {
                                HStack {
                                    Text(day.name)
                                        .foregroundStyle(.primary)
                                    Spacer()
                                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(isSelected ? Color.accentColor : Color.secondary)
                                        .font(.title3)
                                }
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                } header: {
                    sectionHeader("Workout Days")
                } footer: {
                    Text("Weight and progression are shared across every day you select. Completing this exercise on one day updates its weight for the next day you do it.")
                }

                Section {
                    Toggle("Custom Unit", isOn: $useCustomUnit)
                    if useCustomUnit {
                        Picker("Unit", selection: $customUnit) {
                            ForEach(WeightUnit.allCases) { unit in
                                Text(unit.displayName).tag(unit)
                            }
                        }
                    }

                    Toggle("Custom Rounding", isOn: $useCustomRounding)
                    if useCustomRounding {
                        Picker("Rounding", selection: $customRounding) {
                            Text("Nearest 5 \(effectiveUnit.displayName)").tag(5.0)
                            Text("Nearest 2.5 \(effectiveUnit.displayName)").tag(2.5)
                            Text("Nearest 1 \(effectiveUnit.displayName)").tag(1.0)
                        }
                    }
                } header: {
                    sectionHeader("Optional Overrides")
                }
            }
            .navigationTitle(isEditing ? "Edit Exercise" : "Add Exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        save()
                        onSave?()
                        dismiss()
                    }
                    .fontWeight(.semibold)
                    .disabled(!canSave)
                    .accessibilityIdentifier("editor-save")
                }
            }
            .onAppear(perform: loadInitialValues)
        }
    }

    // MARK: - Warm-up & Rest

    private var parsedWeight: Double {
        max(0, Double(weightText.replacingOccurrences(of: ",", with: ".")) ?? 0)
    }

    private var effectiveRounding: Double {
        useCustomRounding ? customRounding : program.defaultRoundingIncrement
    }

    private var warmupSection: some View {
        Section {
            if warmups.isEmpty {
                HStack(spacing: 12) {
                    Image(systemName: "circle.dashed")
                        .font(.title3)
                        .foregroundStyle(Color(.tertiaryLabel))
                    Text("No warm-up. You'll go straight to your working sets.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 4)

                Button {
                    warmups = [
                        WarmupStep(load: .bar, reps: 10),
                        WarmupStep(load: .percent(0.5), reps: 5),
                        WarmupStep(load: .percent(0.75), reps: 3)
                    ]
                } label: {
                    Label("Use Bar ×10, 50% ×5, 75% ×3", systemImage: "wand.and.stars")
                        .font(.body.weight(.semibold))
                }
                .accessibilityIdentifier("warmup-preset")
            }

            ForEach(Array(warmups.enumerated()), id: \.element.id) { idx, _ in
                warmupRow(index: idx)
            }
            .onDelete { warmups.remove(atOffsets: $0) }
            .onMove { warmups.move(fromOffsets: $0, toOffset: $1) }

            Button {
                let lastPercent: Double
                if case .percent(let p) = warmups.last?.load { lastPercent = p } else { lastPercent = 0.25 }
                let next = warmups.isEmpty ? WarmupStep(load: .bar, reps: 10)
                    : WarmupStep(load: .percent(min(0.95, lastPercent + 0.25)), reps: 3)
                warmups.append(next)
            } label: {
                Label("Add Warm-up Set", systemImage: "plus.circle.fill")
                    .font(.body.weight(.semibold))
            }

            if !warmups.isEmpty {
                planPreview
            }
        } header: {
            sectionHeader("Warm-up")
        } footer: {
            if !warmups.isEmpty {
                Text("Swipe left on a set to delete it. Bar weight is \(WeightFormatter.format(program.barWeight, unit: program.defaultWeightUnit)) (change in Program › Defaults).")
            }
        }
    }

    @ViewBuilder
    private func warmupRow(index: Int) -> some View {
        if warmups.indices.contains(index) {
            let step = $warmups[index]
            let isBar = step.wrappedValue.load == .bar
            let percentBinding = Binding<Int>(
                get: {
                    if case .percent(let p) = step.wrappedValue.load { return Int((p * 100).rounded()) }
                    return 50
                },
                set: { step.wrappedValue.load = .percent(Double($0) / 100) }
            )
            let weight = SetPlanner.warmupWeight(
                for: step.wrappedValue.load,
                workingWeight: parsedWeight,
                barWeight: program.barWeight,
                roundingIncrement: effectiveRounding
            )

            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 12) {
                    Text("\(index + 1)")
                        .font(.subheadline.weight(.bold).monospacedDigit())
                        .foregroundStyle(.orange)
                        .frame(width: 28, height: 28)
                        .background(Color.orange.opacity(0.14), in: Circle())

                    VStack(alignment: .leading, spacing: 1) {
                        Text("WARM-UP \(index + 1)")
                            .font(.caption.weight(.bold))
                            .tracking(1)
                            .foregroundStyle(.orange)
                        Text(isBar ? "Empty bar" : "\(percentBinding.wrappedValue)% of working")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }

                    Spacer()

                    Text("\(WeightFormatter.format(weight)) × \(step.wrappedValue.reps)")
                        .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                }

                Picker("Load", selection: Binding<Bool>(
                    get: { isBar },
                    set: { step.wrappedValue.load = $0 ? .bar : .percent(0.5) }
                )) {
                    Text("Empty Bar").tag(true)
                    Text("% of Working").tag(false)
                }
                .pickerStyle(.segmented)

                if !isBar {
                    Stepper(value: percentBinding, in: 5...100, step: 5) {
                        Text("\(percentBinding.wrappedValue)% of working weight")
                            .font(.subheadline)
                    }
                }

                Stepper(value: step.reps, in: 1...30) {
                    Text("\(step.wrappedValue.reps) reps")
                        .font(.subheadline)
                }
            }
            .padding(.vertical, 6)
        }
    }

    /// Mirrors the Go screen's set checklist so you can see exactly what you'll do.
    private var planPreview: some View {
        let plan = SetPlanner.plan(
            warmups: warmups,
            setsRepsLabel: setsRepsLabel,
            workingWeight: parsedWeight,
            barWeight: program.barWeight,
            roundingIncrement: effectiveRounding,
            warmupRestSeconds: warmupRestSeconds,
            workingRestSeconds: restSeconds
        )

        return VStack(alignment: .leading, spacing: 0) {
            Text("AT \(WeightFormatter.format(parsedWeight, unit: effectiveUnit).uppercased())")
                .font(.caption.weight(.bold))
                .tracking(1)
                .foregroundStyle(Color.accentColor)
                .padding(.bottom, 6)

            ForEach(Array(plan.enumerated()), id: \.offset) { idx, set in
                HStack(spacing: 12) {
                    Image(systemName: "circle")
                        .font(.subheadline)
                        .foregroundStyle(set.isWarmup ? Color.orange : Color.accentColor)
                    Text(set.isWarmup ? "Warm-up · \(set.loadLabel)" : "Working set")
                        .font(.subheadline)
                    Spacer()
                    Text("\(WeightFormatter.format(set.weight)) × \(set.reps.map(String.init) ?? set.repsText ?? "")")
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 7)

                if idx < plan.count - 1 {
                    Divider().padding(.leading, 30)
                }
            }
        }
        .padding(.vertical, 6)
    }

    private var restSection: some View {
        Section {
            if !warmups.isEmpty {
                restRow(title: "Between Warm-up Sets", tint: .orange, seconds: $warmupRestSeconds)
            }
            restRow(title: "Between Working Sets", tint: .accentColor, seconds: $restSeconds)
        } header: {
            sectionHeader("Rest Timer")
        } footer: {
            Text("After you tap Done on a set, a timer starts and an alarm sounds when it's done, even if you're in another app. Default is 3:00.")
        }
    }

    private func restRow(title: String, tint: Color, seconds: Binding<Int>) -> some View {
        Stepper(value: seconds, in: 0...900, step: 15) {
            HStack(spacing: 12) {
                Image(systemName: "timer")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(tint)
                    .frame(width: 28, height: 28)
                    .background(tint.opacity(0.14), in: Circle())
                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(.subheadline)
                    Text(SetPlanner.formatDuration(seconds.wrappedValue))
                        .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                }
            }
        }
        .padding(.vertical, 2)
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title.uppercased())
            .font(.caption.weight(.bold))
            .tracking(1)
            .foregroundStyle(.secondary)
    }

    private var progressionFooterText: String {
        switch progressionMode {
        case .everyWorkout:
            return "Weight increases automatically after each workout rated 'Went Well'. Rating 'Hold' keeps the weight; 'Reduce' drops 10% and climbs again."
        case .everyNWeeks:
            let label = intervalWeeks == 1 ? "1 week" : "\(intervalWeeks) weeks"
            return "Weight increases once at least \(label) have passed since the last weight change and the latest session went well. 'Hold' or 'Reduce' resets the timer."
        case .manual:
            return "Weight carries over from your previous session. Override it in the gym whenever you're ready to move up."
        }
    }

    private func loadInitialValues() {
        if let exercise {
            name = exercise.name
            setsRepsLabel = exercise.setsRepsLabel
            let displayWeight = exercise.lastPerformedWeight ?? exercise.startingWeight
            weightText = WeightFormatter.format(displayWeight)
            progressionMode = exercise.progressionMode
            incrementText = WeightFormatter.format(exercise.incrementAmount)
            intervalWeeks = max(1, exercise.intervalWeeks)
            selectedTemplateIDs = exercise.assignedTemplateIDs
            warmups = exercise.warmupSteps
            warmupRestSeconds = exercise.warmupRestSeconds
            restSeconds = exercise.restSeconds
            if let unitOverride = exercise.weightUnitOverride {
                useCustomUnit = true
                customUnit = unitOverride
            }
            if let roundingOverride = exercise.roundingIncrementOverride {
                useCustomRounding = true
                customRounding = roundingOverride
            }
        } else {
            incrementText = WeightFormatter.format(program.defaultWeightUnit.defaultIncrement)
            customUnit = program.defaultWeightUnit
            customRounding = program.defaultRoundingIncrement
            if let template {
                selectedTemplateIDs = [template.id]
            } else {
                selectedTemplateIDs = []
            }
        }
    }

    private func save() {
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedSets = setsRepsLabel.trimmingCharacters(in: .whitespacesAndNewlines)
        let parsedWeight = max(0, Double(weightText.replacingOccurrences(of: ",", with: ".")) ?? 0)
        let parsedIncrement = max(0, Double(incrementText.replacingOccurrences(of: ",", with: ".")) ?? 5)

        let targetExercise: Exercise
        if let exercise {
            exercise.name = trimmedName
            exercise.setsRepsLabel = trimmedSets
            if exercise.lastPerformedWeight == nil {
                exercise.startingWeight = parsedWeight
            } else if abs((exercise.lastPerformedWeight ?? 0) - parsedWeight) > 0.001 {
                // User explicitly adjusted the working weight baseline from the editor.
                exercise.lastPerformedWeight = parsedWeight
                exercise.lastOutcome = .hold
                exercise.lastProgressionAnchorDate = Date()
            }
            exercise.progressionMode = progressionMode
            exercise.incrementAmount = parsedIncrement
            exercise.intervalWeeks = max(1, intervalWeeks)
            exercise.weightUnitOverride = useCustomUnit ? customUnit : nil
            exercise.roundingIncrementOverride = useCustomRounding ? customRounding : nil
            exercise.warmupSteps = warmups
            exercise.warmupRestSeconds = warmupRestSeconds
            exercise.restSeconds = restSeconds
            targetExercise = exercise
        } else {
            let nextOrder = (program.orderedExercises.map(\.sortOrder).max() ?? -1) + 1
            let created = Exercise(
                name: trimmedName,
                sortOrder: nextOrder,
                setsRepsLabel: trimmedSets,
                startingWeight: parsedWeight,
                progressionMode: progressionMode,
                incrementAmount: parsedIncrement,
                intervalWeeks: max(1, intervalWeeks),
                weightUnitOverride: useCustomUnit ? customUnit : nil,
                roundingIncrementOverride: useCustomRounding ? customRounding : nil,
                program: program
            )
            created.warmupSteps = warmups
            created.warmupRestSeconds = warmupRestSeconds
            created.restSeconds = restSeconds
            modelContext.insert(created)
            program.exercises.append(created)
            targetExercise = created
        }

        program.syncAssignments(for: targetExercise, templateIDs: selectedTemplateIDs, in: modelContext)
        try? modelContext.save()
    }
}
