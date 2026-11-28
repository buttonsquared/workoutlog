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
            ScrollView {
                VStack(spacing: 16) {
                    VStack(spacing: 12) {
                        Image(systemName: "dumbbell.fill")
                            .font(.system(size: 48, weight: .semibold))
                            .foregroundStyle(Color.accentColor)
                            .frame(width: 96, height: 96)
                            .background(Color.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 26, style: .continuous))

                        Text("WELCOME")
                            .font(.caption.weight(.bold))
                            .tracking(1)
                            .foregroundStyle(Color.accentColor)
                            .padding(.top, 6)

                        Text("Workout Log")
                            .font(.largeTitle.bold())

                        Text("Smart A/B rotation that carries over missed days and adjusts your weights automatically.")
                            .font(.body)
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 8)
                    }
                    .padding(.top, 32)
                    .padding(.bottom, 8)

                    VStack(spacing: 0) {
                        FeatureRow(
                            icon: "arrow.triangle.2.circlepath",
                            tint: .accentColor,
                            title: "Carry-Over Rotation",
                            subtitle: "Miss Tuesday? Your Day A waits for Thursday."
                        )
                        Divider().padding(.leading, 56)
                        FeatureRow(
                            icon: "flame.fill",
                            tint: .orange,
                            title: "Warm-ups & Rest Timer",
                            subtitle: "Step through every set with an alarm between them."
                        )
                        Divider().padding(.leading, 56)
                        FeatureRow(
                            icon: "chart.line.uptrend.xyaxis",
                            tint: .green,
                            title: "Flexible Progression",
                            subtitle: "Go up every workout, every few weeks, or manually."
                        )
                        Divider().padding(.leading, 56)
                        FeatureRow(
                            icon: "checkmark.circle.fill",
                            tint: .green,
                            title: "Fast In-Gym Rating",
                            subtitle: "Went Well, Hold, or Reduce after each exercise."
                        )
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                    .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }
            .background(Color(.systemGroupedBackground))
            .safeAreaInset(edge: .bottom) {
                VStack(spacing: 10) {
                    Button {
                        onStart(true)
                    } label: {
                        Label("Start with Sample A/B Program", systemImage: "play.fill")
                            .font(.title3.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 58)
                            .foregroundStyle(.white)
                            .background(Color.accentColor, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)

                    Button {
                        onStart(false)
                    } label: {
                        Text("Build Custom Program from Scratch")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .frame(height: 52)
                            .foregroundStyle(Color.accentColor)
                            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .background(Color(.systemGroupedBackground))
            }
        }
    }
}

private struct FeatureRow: View {
    let icon: String
    let tint: Color
    let title: String
    let subtitle: String

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.body.weight(.semibold))
                .foregroundStyle(tint)
                .frame(width: 40, height: 40)
                .background(tint.opacity(0.14), in: Circle())

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer(minLength: 0)
        }
        .padding(.vertical, 12)
    }
}
