import SwiftUI
import SwiftData

enum AppEnvironment {
    /// Set by UI tests (`-uiTesting` launch argument): use a throwaway in-memory store
    /// and skip system permission prompts so every test starts from a clean slate.
    static let isUITesting = ProcessInfo.processInfo.arguments.contains("-uiTesting")
}

@main
struct WorkoutLogApp: App {
    private let container: ModelContainer

    init() {
        RestAlarm.shared.configure()

        let schema = Schema([
            WorkoutProgram.self,
            WorkoutTemplate.self,
            Exercise.self,
            TemplateExercise.self,
            WorkoutSession.self,
            ExerciseLogEntry.self
        ])
        let config = ModelConfiguration(schema: schema, isStoredInMemoryOnly: AppEnvironment.isUITesting)
        do {
            container = try ModelContainer(for: schema, configurations: [config])
        } catch {
            fatalError("Failed to create model container: \(error)")
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
        .modelContainer(container)
    }
}
