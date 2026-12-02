import SwiftUI
import SwiftData

struct ProgramView: View {
    @Environment(\.modelContext) private var modelContext
    @Bindable var program: WorkoutProgram

    @State private var editMode: EditMode = .inactive
    @State private var showAddDaySheet = false
    @State private var newDayName = ""
    @State private var showAddExercise = false
    @State private var editingExercise: Exercise?

    private var isReordering: Bool {
        editMode == .active
    }

    private var scheduledDaysBinding: Binding<Set<Weekday>> {
        Binding(
            get: { program.scheduledWeekdays },
            set: { newValue in
                program.scheduledWeekdays = newValue
                try? modelContext.save()
            }
        )
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 12) {
                        WeekdayPickerView(selectedDays: scheduledDaysBinding)
                        Text(program.formattedScheduleSummary)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                } header: {
                    sectionHeader("Workout Days of Week")
                } footer: {
                    Text("If you miss a scheduled day, your rotation won't skip ahead — it carries over to the next workout day.")
                }

                Section {
                    let ordered = program.orderedTemplates
                    let nextIndex = ScheduleEngine.normalizedIndex(program.nextTemplateIndex, templateCount: ordered.count)

                    ForEach(Array(ordered.enumerated()), id: \.element.id) { index, template in
                        NavigationLink {
                            WorkoutTemplateEditorView(program: program, template: template)
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: index == nextIndex ? "record.circle.fill" : "circle")
                                    .font(.title3)
                                    .foregroundStyle(index == nextIndex ? Color.accentColor : Color(.tertiaryLabel))

                                VStack(alignment: .leading, spacing: 3) {
                                    HStack(spacing: 8) {
                                        Text(template.name)
                                            .font(.body.weight(.semibold))
                                        if index == nextIndex {
                                            Text("Next Up")
                                                .font(.caption2.weight(.bold))
                                                .foregroundStyle(Color.accentColor)
                                                .padding(.horizontal, 8)
                                                .padding(.vertical, 3)
                                                .background(Color.accentColor.opacity(0.14), in: Capsule())
                                        }
                                    }

                                    Text(exerciseSummary(for: template))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                                Spacer()
                            }
                            .padding(.vertical, 4)
                        }
                        .swipeActions(edge: .leading, allowsFullSwipe: true) {
                            if index != nextIndex {
                                Button("Set Next") {
                                    program.nextTemplateIndex = index
                                    try? modelContext.save()
                                }
                                .tint(.accentColor)
                            }
                        }
                    }
                    .onDelete(perform: deleteTemplates)
                    .onMove(perform: moveTemplates)

                    Button {
                        newDayName = nextDefaultDayName()
                        showAddDaySheet = true
                    } label: {
                        Label("Add Workout Day", systemImage: "plus.circle.fill")
                            .font(.body.weight(.semibold))
                    }
                } header: {
                    sectionHeader("Rotation Order")
                } footer: {
                    Text("Workouts alternate in this order. Tap a day to arrange its exercises, or swipe right to set it as Next Up.")
                }

                Section {
                    let orderedExercises = program.orderedExercises
                    if orderedExercises.isEmpty {
                        Text("No exercises yet. Add an exercise to configure its progression and assign it to workout days.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(orderedExercises) { exercise in
                            let prescription = exercise.prescription(on: Date(), program: program)
                            let unit = exercise.effectiveUnit(program: program)
                            let assigned = exercise.assignedTemplates

                            HStack(alignment: .center, spacing: 12) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(exercise.name)
                                        .font(.body.weight(.semibold))
                                        .foregroundStyle(.primary)

                                    Text(exerciseDetail(exercise))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)

                                    assignedDaysBadges(for: exercise, assigned: assigned)
                                }

                                Spacer()

                                VStack(alignment: .trailing, spacing: 2) {
                                    Text(WeightFormatter.format(prescription.weight, unit: unit))
                                        .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                                        .foregroundStyle(.primary)
                                    Text("Next target")
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }

                                if !isReordering {
                                    Image(systemName: "chevron.right")
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(Color(.tertiaryLabel))
                                }
                            }
                            .padding(.vertical, 4)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                guard !isReordering else { return }
                                editingExercise = exercise
                            }
                            .accessibilityElement(children: .combine)
                            .accessibilityIdentifier("exercise-row-\(exercise.name)")
                            .accessibilityAddTraits(.isButton)
                        }
                        .onDelete(perform: deleteExercises)
                        .onMove(perform: moveExercises)
                    }

                    Button {
                        showAddExercise = true
                    } label: {
                        Label("Add Exercise", systemImage: "plus.circle.fill")
                            .font(.body.weight(.semibold))
                    }
                } header: {
                    HStack {
                        sectionHeader("Exercises")
                        Spacer()
                        if program.orderedExercises.count > 1 || isReordering {
                            Button {
                                withAnimation {
                                    editMode = isReordering ? .inactive : .active
                                }
                            } label: {
                                Label(
                                    isReordering ? "Done" : "Reorder",
                                    systemImage: isReordering ? "checkmark" : "arrow.up.arrow.down"
                                )
                                .font(.caption.weight(.semibold))
                                .textCase(nil)
                            }
                        }
                    }
                } footer: {
                    Text("Set up each exercise and its weight progression here, then assign it to one or more workout days. Press and drag (or tap Reorder) to sort; tap any day above to set that day's specific exercise order.")
                }

                Section {
                    Picker("Default Unit", selection: Binding(
                        get: { program.defaultWeightUnit },
                        set: { newUnit in
                            program.defaultWeightUnit = newUnit
                            try? modelContext.save()
                        }
                    )) {
                        ForEach(WeightUnit.allCases) { unit in
                            Text(unit.displayName).tag(unit)
                        }
                    }

                    Picker("Default Rounding", selection: $program.defaultRoundingIncrement) {
                        Text("Nearest 5 \(program.defaultWeightUnit.displayName)").tag(5.0)
                        Text("Nearest 2.5 \(program.defaultWeightUnit.displayName)").tag(2.5)
                        Text("Nearest 1 \(program.defaultWeightUnit.displayName)").tag(1.0)
                    }
                    .onChange(of: program.defaultRoundingIncrement) { _, _ in
                        try? modelContext.save()
                    }

                    HStack {
                        Text("Bar Weight")
                        Spacer()
                        TextField("45", value: $program.barWeight, format: .number)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.trailing)
                            .frame(width: 70)
                            .onSubmit { try? modelContext.save() }
                        Text(program.defaultWeightUnit.displayName)
                            .foregroundStyle(.secondary)
                    }
                    .onChange(of: program.barWeight) { _, _ in
                        try? modelContext.save()
                    }

                    Picker("Reduce Deload", selection: $program.deloadPercentage) {
                        Text("5%").tag(0.05)
                        Text("10%").tag(0.10)
                        Text("15%").tag(0.15)
                        Text("20%").tag(0.20)
                    }
                    .onChange(of: program.deloadPercentage) { _, _ in
                        try? modelContext.save()
                    }
                } header: {
                    sectionHeader("Defaults")
                }

                Section {
                    if let supportURL = URL(string: "https://buttonsquared.github.io/workoutlog/support.html") {
                        Link(destination: supportURL) {
                            HStack {
                                Label("Support & FAQ", systemImage: "questionmark.circle")
                                Spacer()
                                Image(systemName: "arrow.up.right")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(Color(.tertiaryLabel))
                            }
                        }
                        .foregroundStyle(.primary)
                    }

                    if let privacyURL = URL(string: "https://buttonsquared.github.io/workoutlog/privacy.html") {
                        Link(destination: privacyURL) {
                            HStack {
                                Label("Privacy Policy", systemImage: "hand.raised")
                                Spacer()
                                Image(systemName: "arrow.up.right")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(Color(.tertiaryLabel))
                            }
                        }
                        .foregroundStyle(.primary)
                    }

                    HStack {
                        Text("Version")
                        Spacer()
                        Text(appVersionLabel)
                            .foregroundStyle(.secondary)
                    }
                } header: {
                    sectionHeader("About")
                }
            }
            .listStyle(.insetGrouped)
            .listSectionSpacing(20)
            .environment(\.editMode, $editMode)
            .navigationTitle("Program")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(isReordering ? "Done" : "Reorder") {
                        withAnimation {
                            editMode = isReordering ? .inactive : .active
                        }
                    }
                    .fontWeight(isReordering ? .semibold : .regular)
                }
            }
            .alert("New Workout Day", isPresented: $showAddDaySheet) {
                TextField("e.g., Day C or Pull Day", text: $newDayName)
                Button("Add") {
                    let trimmed = newDayName.trimmingCharacters(in: .whitespacesAndNewlines)
                    guard !trimmed.isEmpty else { return }
                    let nextOrder = (program.orderedTemplates.map(\.sortOrder).max() ?? -1) + 1
                    let template = WorkoutTemplate(name: trimmed, sortOrder: nextOrder, program: program)
                    program.templates.append(template)
                    try? modelContext.save()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Enter a name for the new workout day in your rotation.")
            }
            .sheet(isPresented: $showAddExercise) {
                ExerciseEditorSheet(program: program, template: nil, exercise: nil)
            }
            .sheet(item: $editingExercise) { exercise in
                ExerciseEditorSheet(program: program, template: nil, exercise: exercise)
            }
        }
    }

    @ViewBuilder
    private func assignedDaysBadges(for exercise: Exercise, assigned: [WorkoutTemplate]) -> some View {
        if assigned.isEmpty {
            Text("Not assigned to a day")
                .font(.caption2.weight(.semibold))
                .foregroundStyle(.orange)
                .padding(.horizontal, 7)
                .padding(.vertical, 2)
                .background(.orange.opacity(0.14), in: Capsule())
        } else if exercise.isAssignedToAllDays(in: program) {
            HStack(spacing: 5) {
                Text("Every Day")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(Color.accentColor)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 2)
                    .background(Color.accentColor.opacity(0.14), in: Capsule())
                Text(assigned.map(\.name).joined(separator: " · "))
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        } else {
            HStack(spacing: 5) {
                ForEach(assigned) { day in
                    Text(day.name)
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 2)
                        .background(Color(.tertiarySystemFill), in: Capsule())
                }
            }
        }
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title.uppercased())
            .font(.caption.weight(.bold))
            .tracking(1)
            .foregroundStyle(.secondary)
    }

    private var appVersionLabel: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "1.0"
        let build = info?["CFBundleVersion"] as? String ?? "1"
        return "\(version) (\(build))"
    }

    private func exerciseDetail(_ exercise: Exercise) -> String {
        var parts: [String] = []
        if !exercise.setsRepsLabel.isEmpty { parts.append(exercise.setsRepsLabel) }
        parts.append(exercise.ruleSummary(program: program))
        let warmups = exercise.warmupSteps.count
        if warmups > 0 { parts.append("\(warmups) warm-up\(warmups == 1 ? "" : "s")") }
        parts.append("Rest \(SetPlanner.formatDuration(exercise.restSeconds))")
        return parts.joined(separator: " · ")
    }

    private func exerciseSummary(for template: WorkoutTemplate) -> String {
        let exercises = template.orderedExercises
        guard !exercises.isEmpty else { return "No exercises yet" }
        return exercises.map(\.name).joined(separator: " · ")
    }

    private func nextDefaultDayName() -> String {
        let letters = ["A", "B", "C", "D", "E", "F"]
        let count = program.templates.count
        if count < letters.count {
            return "Day \(letters[count])"
        }
        return "Day \(count + 1)"
    }

    private func deleteTemplates(at offsets: IndexSet) {
        let ordered = program.orderedTemplates
        for index in offsets {
            let template = ordered[index]
            modelContext.delete(template)
        }
        normalizeTemplateOrder()
        try? modelContext.save()
    }

    private func moveTemplates(from source: IndexSet, to destination: Int) {
        var ordered = program.orderedTemplates
        let currentNextId = program.nextTemplate?.id
        ordered.move(fromOffsets: source, toOffset: destination)
        for (idx, template) in ordered.enumerated() {
            template.sortOrder = idx
        }
        if let currentNextId, let newIdx = ordered.firstIndex(where: { $0.id == currentNextId }) {
            program.nextTemplateIndex = newIdx
        }
        try? modelContext.save()
    }

    private func normalizeTemplateOrder() {
        let remaining = program.orderedTemplates
        for (idx, template) in remaining.enumerated() {
            template.sortOrder = idx
        }
        program.nextTemplateIndex = ScheduleEngine.normalizedIndex(
            program.nextTemplateIndex,
            templateCount: remaining.count
        )
    }

    private func deleteExercises(at offsets: IndexSet) {
        let ordered = program.orderedExercises
        for index in offsets {
            modelContext.delete(ordered[index])
        }
        reindexProgramExercises()
        try? modelContext.save()
    }

    private func moveExercises(from source: IndexSet, to destination: Int) {
        var ordered = program.orderedExercises
        ordered.move(fromOffsets: source, toOffset: destination)
        for (idx, exercise) in ordered.enumerated() {
            exercise.sortOrder = idx
        }
        try? modelContext.save()
    }

    private func reindexProgramExercises() {
        for (idx, exercise) in program.orderedExercises.enumerated() {
            exercise.sortOrder = idx
        }
    }
}
