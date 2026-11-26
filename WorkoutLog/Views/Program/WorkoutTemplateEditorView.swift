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
            Section("Workout Day Name") {
                TextField("Workout Name", text: $template.name)
                    .onChange(of: template.name) { _, _ in
                        try? modelContext.save()
                    }
            }

            Section {
                let entries = template.orderedEntries
                if entries.isEmpty {
                    Text("No exercises on \(template.name) yet. Add an existing exercise or create a new one below.")
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(entries) { entry in
                        if let exercise = entry.exercise {
                            let prescription = exercise.prescription(on: Date(), program: program)
                            let unit = exercise.effectiveUnit(program: program)
                            let assignedCount = exercise.assignedTemplates.count

                            HStack(alignment: .center) {
                                VStack(alignment: .leading, spacing: 4) {
                                    HStack(spacing: 6) {
                                        Text(exercise.name)
                                            .font(.headline)
                                            .foregroundStyle(.primary)
                                        if !exercise.setsRepsLabel.isEmpty {
                                            Text(exercise.setsRepsLabel)
                                                .font(.caption.weight(.semibold))
                                                .foregroundStyle(.secondary)
                                                .padding(.horizontal, 6)
                                                .padding(.vertical, 2)
                                                .background(Color(.tertiarySystemFill), in: Capsule())
                                        }
                                    }

                                    HStack(spacing: 6) {
                                        Text(exercise.ruleSummary(program: program))
                                            .font(.caption)
                                            .foregroundStyle(.secondary)

                                        if assignedCount > 1 {
                                            Text(exercise.isAssignedToAllDays(in: program) ? "Every Day" : "Shared · \(assignedCount) days")
                                                .font(.caption2.weight(.semibold))
                                                .foregroundStyle(Color.accentColor)
                                                .padding(.horizontal, 6)
                                                .padding(.vertical, 1)
                                                .background(Color.accentColor.opacity(0.14), in: Capsule())
                                        }
                                    }
                                }

                                Spacer()

                                VStack(alignment: .trailing, spacing: 2) {
                                    Text(WeightFormatter.format(prescription.weight, unit: unit))
                                        .font(.headline.monospacedDigit())
                                        .foregroundStyle(.primary)
                                    Text("Next target")
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            .padding(.vertical, 2)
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
                    }

                    Button {
                        showCreateExercise = true
                    } label: {
                        Label("Create New Exercise", systemImage: "square.and.pencil")
                    }
                } else {
                    Button {
                        showCreateExercise = true
                    } label: {
                        Label("Add Exercise", systemImage: "plus.circle.fill")
                    }
                }
            } header: {
                HStack {
                    Text("Exercises")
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
                    Text("Every exercise in your program is already on \(template.name).")
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(availableExercises) { exercise in
                        let prescription = exercise.prescription(on: Date(), program: program)
                        let unit = exercise.effectiveUnit(program: program)

                        Button {
                            program.assign(exercise, to: template, in: modelContext)
                            try? modelContext.save()
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    HStack(spacing: 6) {
                                        Text(exercise.name)
                                            .font(.headline)
                                            .foregroundStyle(.primary)
                                        if !exercise.setsRepsLabel.isEmpty {
                                            Text(exercise.setsRepsLabel)
                                                .font(.caption.weight(.semibold))
                                                .foregroundStyle(.secondary)
                                                .padding(.horizontal, 6)
                                                .padding(.vertical, 2)
                                                .background(Color(.tertiarySystemFill), in: Capsule())
                                        }
                                    }
                                    Text(exercise.ruleSummary(program: program))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }

                                Spacer()

                                Text(WeightFormatter.format(prescription.weight, unit: unit))
                                    .font(.subheadline.weight(.semibold).monospacedDigit())
                                    .foregroundStyle(.secondary)

                                Image(systemName: "plus.circle.fill")
                                    .foregroundStyle(Color.accentColor)
                                    .font(.title3)
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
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
