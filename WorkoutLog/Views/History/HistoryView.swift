import SwiftUI
import SwiftData

struct HistoryView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \WorkoutSession.completedAt, order: .reverse) private var sessions: [WorkoutSession]

    var body: some View {
        NavigationStack {
            Group {
                if sessions.isEmpty {
                    ContentUnavailableView(
                        "No Workouts Logged Yet",
                        systemImage: "clock.arrow.circlepath",
                        description: Text("Complete your first session from the Today tab to see your workout history here.")
                    )
                } else {
                    List {
                        ForEach(monthGroups, id: \.title) { group in
                            Section {
                                ForEach(group.sessions) { session in
                                    NavigationLink {
                                        SessionDetailView(session: session)
                                    } label: {
                                        sessionRow(session)
                                    }
                                }
                                .onDelete { offsets in
                                    deleteSessions(offsets.map { group.sessions[$0] })
                                }
                            } header: {
                                Text(group.title.uppercased())
                                    .font(.caption.weight(.bold))
                                    .tracking(1)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .listSectionSpacing(20)
                }
            }
            .navigationTitle("History")
        }
    }

    private func sessionRow(_ session: WorkoutSession) -> some View {
        let entries = session.orderedEntries
        let wentWellCount = entries.filter { $0.outcome == .wentWell }.count
        let holdCount = entries.filter { $0.outcome == .hold }.count
        let reduceCount = entries.filter { $0.outcome == .reduce }.count

        let statusColor: Color = reduceCount > 0 ? .red : (holdCount > 0 ? .orange : .green)
        var detail = "\(entries.count) exercise\(entries.count == 1 ? "" : "s")"
        if session.durationSeconds >= 60 {
            detail += " · \(session.durationSeconds / 60) min"
        }

        return HStack(spacing: 12) {
            Image(systemName: "checkmark.circle.fill")
                .font(.title3)
                .foregroundStyle(statusColor)

            VStack(alignment: .leading, spacing: 3) {
                Text(session.templateName)
                    .font(.body.weight(.semibold))
                Text(session.completedAt.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day().hour().minute()))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            HStack(spacing: 6) {
                if wentWellCount > 0 {
                    outcomeBadge(count: wentWellCount, color: .green, icon: "checkmark")
                }
                if holdCount > 0 {
                    outcomeBadge(count: holdCount, color: .orange, icon: "pause")
                }
                if reduceCount > 0 {
                    outcomeBadge(count: reduceCount, color: .red, icon: "arrow.down")
                }
            }
        }
        .padding(.vertical, 4)
    }

    private struct MonthGroup {
        let title: String
        let sessions: [WorkoutSession]
    }

    private var monthGroups: [MonthGroup] {
        var groups: [MonthGroup] = []
        for session in sessions {
            let title = session.completedAt.formatted(.dateTime.month(.wide).year())
            if let last = groups.last, last.title == title {
                groups[groups.count - 1] = MonthGroup(title: title, sessions: last.sessions + [session])
            } else {
                groups.append(MonthGroup(title: title, sessions: [session]))
            }
        }
        return groups
    }

    private func outcomeBadge(count: Int, color: Color, icon: String) -> some View {
        HStack(spacing: 3) {
            Image(systemName: icon)
                .font(.caption2.bold())
            Text("\(count)")
                .font(.caption.weight(.semibold).monospacedDigit())
        }
        .foregroundStyle(color)
        .padding(.horizontal, 7)
        .padding(.vertical, 3)
        .background(color.opacity(0.14), in: Capsule())
    }

    private func deleteSessions(_ toDelete: [WorkoutSession]) {
        for session in toDelete {
            modelContext.delete(session)
        }
        try? modelContext.save()
    }
}
