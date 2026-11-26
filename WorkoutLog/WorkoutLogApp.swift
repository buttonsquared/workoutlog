import SwiftUI
import SwiftData

@main
struct WorkoutLogApp: App {
    init() {
        RestAlarm.shared.configure()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
        .modelContainer(for: [
            WorkoutProgram.self,
            WorkoutTemplate.self,
            Exercise.self,
            TemplateExercise.self,
            WorkoutSession.self,
            ExerciseLogEntry.self
        ])
    }
}
