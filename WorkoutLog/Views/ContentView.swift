import SwiftUI
import SwiftData

struct ContentView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \WorkoutProgram.createdAt) private var programs: [WorkoutProgram]

    @State private var selectedTab: AppTab = .today

    enum AppTab: Hashable {
        case today
        case program
        case history
    }

    var body: some View {
        Group {
            if let program = programs.first {
                TabView(selection: $selectedTab) {
                    TodayView(program: program, openProgramTab: { selectedTab = .program })
                        .tabItem {
                            Label("Today", systemImage: "figure.strengthtraining.traditional")
                        }
                        .tag(AppTab.today)

                    ProgramView(program: program)
                        .tabItem {
                            Label("Program", systemImage: "calendar.badge.clock")
                        }
                        .tag(AppTab.program)

                    HistoryView()
                        .tabItem {
                            Label("History", systemImage: "clock.arrow.circlepath")
                        }
                        .tag(AppTab.history)
                }
            } else {
                OnboardingView { loadSample in
                    if loadSample {
                        _ = ProgramSeeder.createSampleABProgram(in: modelContext)
                        selectedTab = .today
                    } else {
                        _ = ProgramSeeder.createBlankProgram(in: modelContext)
                        selectedTab = .program
                    }
                }
            }
        }
    }
}

private struct OnboardingView: View {
    let onStart: (Bool) -> Void

    var body: some View {
        NavigationStack {
            VStack(spacing: 28) {
                Spacer()

                VStack(spacing: 14) {
                    Image(systemName: "dumbbell.fill")
                        .font(.system(size: 56))
                        .foregroundStyle(.tint)
                        .padding(22)
                        .background(.tint.opacity(0.12), in: RoundedRectangle(cornerRadius: 24, style: .continuous))

                    Text("Workout Log")
                        .font(.largeTitle.bold())

                    Text("Smart A/B workout rotation that carries over missed days and automatically adjusts your weights.")
                        .font(.body)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 12)
                }

                VStack(alignment: .leading, spacing: 14) {
                    FeatureBullet(
                        icon: "arrow.triangle.2.circlepath",
                        title: "Carry-Over Rotation",
                        subtitle: "Miss Tuesday? Your Day A waits for Thursday automatically."
                    )
                    FeatureBullet(
                        icon: "chart.line.uptrend.xyaxis",
                        title: "Flexible Progression",
                        subtitle: "Increase every workout, every 1–2+ weeks, or track manually."
                    )
                    FeatureBullet(
                        icon: "checkmark.circle",
                        title: "Fast In-Gym Rating",
                        subtitle: "Tap Went Well, Hold, or Reduce (-10%) after each exercise."
                    )
                }
                .padding(20)
                .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))

                Spacer()

                VStack(spacing: 12) {
                    Button {
                        onStart(true)
                    } label: {
                        Text("Start with Sample A/B Program")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                    }
                    .buttonStyle(.borderedProminent)

                    Button {
                        onStart(false)
                    } label: {
                        Text("Build Custom Program from Scratch")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                    }
                    .buttonStyle(.bordered)
                }
            }
            .padding(24)
            .background(Color(.systemGroupedBackground))
        }
    }
}

private struct FeatureBullet: View {
    let icon: String
    let title: String
    let subtitle: String

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(.tint)
                .frame(width: 28)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }
}
