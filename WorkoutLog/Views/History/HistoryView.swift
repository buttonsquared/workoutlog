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
                        ForEach(sessions) { session in
                            NavigationLink {
                                SessionDetailView(session: session)
                            } label: {
                                sessionRow(session)
                            }
                        }
                        .onDelete(perform: deleteSessions)
                    }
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

        return HStack {
            VStack(alignment: .leading, spacing: 4) {
                Text(session.templateName)
                    .font(.headline)
                Text(session.completedAt.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day().hour().minute()))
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
        .padding(.vertical, 2)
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

    private func deleteSessions(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(sessions[index])
        }
        try? modelContext.save()
    }
}
