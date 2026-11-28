import SwiftUI
import SwiftData

struct WorkoutTemplateEditorView: View {
    @Environment(\.modelContext) private var modelContext
    let program: WorkoutProgram
    @Bindable var template: WorkoutTemplate

    @State private var editMode: EditMode = .inactive
    @State private var showAddExistingSheet = false
    @State private var showCreateExercise = false
    @State private var editingExercise: Exercise?

    private var availableExercises: [Exercise] {
        program.orderedExercises.filter { !template.contains($0) }
    }

    private var isReordering: Bool {
        editMode == .active
    }

    var body: some View {
        List {
            Section {
                TextField("Workout Name", text: $template.name)
                    .font(.title3.weight(.semibold))
                    .padding(.vertical, 4)
                    .onChange(of: template.name) { _, _ in
                        try? modelContext.save()
                    }
            } header: {
                sectionHeader("Workout Day Name")
            }

            Section {
                let entries = template.orderedEntries
                if entries.isEmpty {
                    HStack(spacing: 12) {
                        Image(systemName: "circle.dashed")
                            .font(.title3)
                            .foregroundStyle(Color(.tertiaryLabel))
                        Text("No exercises on \(template.name) yet. Add an existing exercise or create a new one below.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                } else {
                    ForEach(Array(entries.enumerated()), id: \.element.id) { idx, entry in
                        if let exercise = entry.exercise {
                            exerciseRow(exercise, number: idx + 1, showChevron: !isReordering)
                                .contentShape(Rectangle())
                                .onTapGesture {
                                    guard !isReordering else { return }
                                    editingExercise = exercise
                                }
                                .accessibilityAddTraits(.isButton)
                        }
                    }
                    .onDelete(perform: removeEntries)
                    .onMove(perform: moveEntries)
                }

                if !availableExercises.isEmpty {
                    Button {
                        showAddExistingSheet = true
                    } label: {
                        Label("Add Existing Exercise", systemImage: "plus.circle.fill")
                            .font(.body.weight(.semibold))
                    }

                    Button {
                        showCreateExercise = true
                    } label: {
                        Label("Create New Exercise", systemImage: "square.and.pencil")
                            .font(.body.weight(.semibold))
                    }
                } else {
                    Button {
                        showCreateExercise = true
                    } label: {
                        Label("Add Exercise", systemImage: "plus.circle.fill")
                            .font(.body.weight(.semibold))
                    }
                }
            } header: {
                HStack {
                    sectionHeader("Exercises")
                    Spacer()
                    if template.orderedEntries.count > 1 || isReordering {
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
                Text("Press and drag an exercise (or tap Reorder) to change the order for \(template.name). Removing an exercise here only takes it off \(template.name) — it stays in your program and on any other days.")
            }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(20)
        .environment(\.editMode, $editMode)
        .navigationTitle(template.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if template.orderedEntries.count > 1 || isReordering {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(isReordering ? "Done" : "Reorder") {
                        withAnimation {
                            editMode = isReordering ? .inactive : .active
                        }
                    }
                    .fontWeight(isReordering ? .semibold : .regular)
                }
            }
        }
        .sheet(isPresented: $showAddExistingSheet) {
            AddExistingExerciseSheet(program: program, template: template)
        }
        .sheet(isPresented: $showCreateExercise) {
            ExerciseEditorSheet(program: program, template: template, exercise: nil)
        }
        .sheet(item: $editingExercise) { exercise in
            ExerciseEditorSheet(program: program, template: template, exercise: exercise)
        }
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title.uppercased())
            .font(.caption.weight(.bold))
            .tracking(1)
            .foregroundStyle(.secondary)
    }

    private func exerciseRow(_ exercise: Exercise, number: Int, showChevron: Bool) -> some View {
        let prescription = exercise.prescription(on: Date(), program: program)
        let unit = exercise.effectiveUnit(program: program)
        let assignedCount = exercise.assignedTemplates.count

        return HStack(spacing: 12) {
            Text("\(number)")
                .font(.subheadline.weight(.bold).monospacedDigit())
                .foregroundStyle(Color.accentColor)
                .frame(width: 28, height: 28)
                .background(Color.accentColor.opacity(0.14), in: Circle())

            VStack(alignment: .leading, spacing: 4) {
                Text(exercise.name)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(.primary)
                Text(exerciseDetail(exercise))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if assignedCount > 1 {
                    Text(exercise.isAssignedToAllDays(in: program) ? "Every Day" : "Shared · \(assignedCount) days")
                        .font(.caption2.weight(.bold))
                        .foregroundStyle(Color.accentColor)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Color.accentColor.opacity(0.14), in: Capsule())
                }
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

            if showChevron {
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Color(.tertiaryLabel))
            }
        }
        .padding(.vertical, 4)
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

    private func removeEntries(at offsets: IndexSet) {
        let entries = template.orderedEntries
        for index in offsets {
            let entry = entries[index]
            template.templateExercises.removeAll { $0.id == entry.id }
            entry.exercise?.templateEntries.removeAll { $0.id == entry.id }
            modelContext.delete(entry)
        }
        template.reindexExercises()
        try? modelContext.save()
    }

    private func moveEntries(from source: IndexSet, to destination: Int) {
        var entries = template.orderedEntries
        entries.move(fromOffsets: source, toOffset: destination)
        for (idx, entry) in entries.enumerated() {
            entry.sortOrder = idx
        }
        try? modelContext.save()
    }
}

private struct AddExistingExerciseSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    let program: WorkoutProgram
    let template: WorkoutTemplate

    private var availableExercises: [Exercise] {
        program.orderedExercises.filter { !template.contains($0) }
    }

    var body: some View {
        NavigationStack {
            List {
                if availableExercises.isEmpty {
                    HStack(spacing: 12) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.title3)
                            .foregroundStyle(.green)
                        Text("Every exercise in your program is already on \(template.name).")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                } else {
                    ForEach(availableExercises) { exercise in
                        let prescription = exercise.prescription(on: Date(), program: program)
                        let unit = exercise.effectiveUnit(program: program)

                        Button {
                            program.assign(exercise, to: template, in: modelContext)
                            try? modelContext.save()
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "plus.circle.fill")
                                    .foregroundStyle(Color.accentColor)
                                    .font(.title2)

                                VStack(alignment: .leading, spacing: 3) {
                                    Text(exercise.name)
                                        .font(.body.weight(.semibold))
                                        .foregroundStyle(.primary)
                                    Text([exercise.setsRepsLabel, exercise.ruleSummary(program: program)]
                                        .filter { !$0.isEmpty }
                                        .joined(separator: " · "))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }

                                Spacer()

                                Text(WeightFormatter.format(prescription.weight, unit: unit))
                                    .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                            }
                            .padding(.vertical, 4)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("Add to \(template.name)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                        .fontWeight(.semibold)
                }
            }
        }
    }
}
