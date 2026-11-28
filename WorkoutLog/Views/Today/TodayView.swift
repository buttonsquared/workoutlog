import SwiftUI
import SwiftData

struct TodayView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \WorkoutSession.completedAt, order: .reverse) private var sessions: [WorkoutSession]

    let program: WorkoutProgram
    let openProgramTab: () -> Void

    @State private var activeTemplate: WorkoutTemplate?
    @State private var referenceDate: Date = Date()

    private var lastCompletedDate: Date? {
        sessions.first?.completedAt
    }

    private var completedToday: Bool {
        guard let lastCompletedDate else { return false }
        return Calendar.current.isDateInToday(lastCompletedDate)
    }

    private var missedDate: Date? {
        guard !completedToday else { return nil }
        return ScheduleEngine.mostRecentMissedScheduledDate(
            scheduledWeekdays: program.scheduledWeekdays,
            lastCompletedSessionDate: lastCompletedDate,
            programStartDate: program.createdAt,
            asOf: referenceDate
        )
    }

    private var upcomingSlots: [ScheduledWorkoutSlot] {
        ScheduleEngine.upcomingWorkouts(
            templates: program.orderedTemplates.map(\.summary),
            scheduledWeekdays: program.scheduledWeekdays,
            nextTemplateIndex: program.nextTemplateIndex,
            lastCompletedSessionDate: lastCompletedDate,
            programStartDate: program.createdAt,
            from: referenceDate,
            count: 5
        )
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    if let nextTemplate = program.nextTemplate {
                        nextWorkoutCard(template: nextTemplate)
                    } else {
                        emptyTemplatesCard
                    }

                    upcomingScheduleCard

                    if let recent = sessions.first {
                        lastWorkoutCard(session: recent)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(Color(.systemGroupedBackground))
            .navigationTitle("Workout Log")
            .onAppear {
                referenceDate = Date()
            }
            .fullScreenCover(item: $activeTemplate) { template in
                ActiveWorkoutView(program: program, template: template) {
                    referenceDate = Date()
                }
            }
        }
    }

    @ViewBuilder
    private func nextWorkoutCard(template: WorkoutTemplate) -> some View {
        let nextSlot = upcomingSlots.first
        let exercises = template.orderedExercises

        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 8) {
                        Text(completedToday ? "UP NEXT" : "NEXT WORKOUT")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(Color.accentColor)
                            .tracking(1)

                    }

                    Text(template.name)
                        .font(.title.bold())

                    if let missedDate {
                        Label(
                            "Carried over from \(missedDate.formatted(.dateTime.weekday(.abbreviated)))",
                            systemImage: "arrow.uturn.forward.circle.fill"
                        )
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.orange)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 4)
                        .background(.orange.opacity(0.14), in: Capsule())
                    }

                    if completedToday {
                        Label("Workout logged today", systemImage: "checkmark.circle.fill")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.green)
                    } else if let nextSlot {
                        Text(slotDateLabel(nextSlot))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else if program.scheduledWeekdays.isEmpty {
                        Text("No weekly schedule set")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }

                Spacer()

                if program.orderedTemplates.count > 1 {
                    Menu {
                        ForEach(Array(program.orderedTemplates.enumerated()), id: \.element.id) { index, candidate in
                            Button {
                                program.nextTemplateIndex = index
                                try? modelContext.save()
                            } label: {
                                if candidate.id == template.id {
                                    Label(candidate.name, systemImage: "checkmark")
                                } else {
                                    Text("Switch to \(candidate.name)")
                                }
                            }
                        }
                    } label: {
                        Label("Switch", systemImage: "arrow.left.arrow.right")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color(.tertiarySystemFill), in: Capsule())
                    }
                }
            }

            if exercises.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text("No exercises in \(template.name) yet.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                    Button("Add Exercises in Program") {
                        openProgramTab()
                    }
                    .font(.subheadline.weight(.semibold))
                }
                .padding(.vertical, 8)
            } else {
                Divider()

                VStack(spacing: 0) {
                    ForEach(Array(exercises.enumerated()), id: \.element.id) { idx, exercise in
                        let prescription = exercise.prescription(on: referenceDate, program: program)
                        let unit = exercise.effectiveUnit(program: program)
                        let warmups = exercise.warmupSteps.count

                        HStack(alignment: .center, spacing: 12) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(exercise.name)
                                    .font(.body.weight(.semibold))
                                Text([exercise.setsRepsLabel, warmups == 0 ? nil : "\(warmups) warm-up\(warmups == 1 ? "" : "s")"]
                                    .compactMap { $0 }
                                    .filter { !$0.isEmpty }
                                    .joined(separator: " · "))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                Text(prescription.reason.description(unit: unit))
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(reasonColor(prescription.reason))
                            }

                            Spacer()

                            Text(WeightFormatter.format(prescription.weight, unit: unit))
                                .font(.system(.title3, design: .rounded).weight(.bold).monospacedDigit())
                        }
                        .padding(.vertical, 10)

                        if idx < exercises.count - 1 {
                            Divider()
                        }
                    }
                }

                Button {
                    activeTemplate = template
                } label: {
                    Label("Start \(template.name)", systemImage: "play.fill")
                        .font(.title3.weight(.semibold))
                        .frame(maxWidth: .infinity)
                        .frame(height: 58)
                        .foregroundStyle(.white)
                        .background(Color.accentColor, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("start-workout")
                .padding(.top, 4)
            }
        }
        .padding(18)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private var emptyTemplatesCard: some View {
        VStack(spacing: 12) {
            Image(systemName: "list.bullet.clipboard")
                .font(.largeTitle)
                .foregroundStyle(.secondary)
            Text("No Workout Days Yet")
                .font(.headline)
            Text("Create Day A and Day B in the Program tab to start tracking your rotation.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Button("Set Up Program") {
                openProgramTab()
            }
            .buttonStyle(.borderedProminent)
        }
        .frame(maxWidth: .infinity)
        .padding(24)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private var upcomingScheduleCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Upcoming Schedule")
                    .font(.headline)
                Spacer()
                Text(program.formattedScheduleSummary)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            if upcomingSlots.isEmpty {
                Text("Pick your workout days (e.g., Tue, Thu, Sun) in the Program tab to see your rotation schedule.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(upcomingSlots.enumerated()), id: \.element.id) { idx, slot in
                        HStack(spacing: 12) {
                            Image(systemName: slot.isToday ? "record.circle.fill" : "circle")
                                .font(.title3)
                                .foregroundStyle(slot.isToday ? Color.accentColor : Color(.tertiaryLabel))

                            VStack(alignment: .leading, spacing: 2) {
                                Text(slot.isToday ? "Today" : slot.date.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day()))
                                    .font(.subheadline.weight(slot.isToday ? .semibold : .regular))
                                if slot.isCarriedOver {
                                    Text("Carried over")
                                        .font(.caption2.weight(.semibold))
                                        .foregroundStyle(.orange)
                                }
                            }

                            Spacer()

                            Text(slot.template.name)
                                .font(.subheadline.weight(.semibold))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 4)
                                .background(
                                    slot.isToday ? Color.accentColor.opacity(0.14) : Color(.tertiarySystemFill),
                                    in: Capsule()
                                )
                                .foregroundStyle(slot.isToday ? Color.accentColor : Color.primary)
                        }
                        .padding(.vertical, 9)

                        if idx < upcomingSlots.count - 1 {
                            Divider().padding(.leading, 34)
                        }
                    }
                }
            }
        }
        .padding(18)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private func lastWorkoutCard(session: WorkoutSession) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Last Completed")
                .font(.caption.weight(.bold))
                .foregroundStyle(.secondary)
                .tracking(0.8)

            HStack(spacing: 12) {
                Image(systemName: "checkmark.circle.fill")
                    .font(.title3)
                    .foregroundStyle(.green)
                VStack(alignment: .leading, spacing: 2) {
                    Text(session.templateName)
                        .font(.headline)
                    Text(session.completedAt.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day().hour().minute()))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Text("\(session.entries.count) exercises")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private func slotDateLabel(_ slot: ScheduledWorkoutSlot) -> String {
        if slot.isToday {
            return "Scheduled for Today (\(slot.weekday.fullName))"
        }
        return "Next scheduled: \(slot.date.formatted(.dateTime.weekday(.wide).month(.abbreviated).day()))"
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
}
