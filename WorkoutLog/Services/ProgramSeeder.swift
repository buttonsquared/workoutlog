import Foundation
import SwiftData

enum ProgramSeeder {
    @MainActor
    static func createSampleABProgram(in context: ModelContext) -> WorkoutProgram {
        let program = WorkoutProgram(
            name: "A/B Strength Program",
            scheduledWeekdays: [.sunday, .tuesday, .thursday],
            nextTemplateIndex: 0,
            defaultWeightUnit: .lbs,
            defaultRoundingIncrement: 5.0,
            deloadPercentage: 0.10
        )

        let dayA = WorkoutTemplate(name: "Day A", sortOrder: 0, program: program)
        let dayB = WorkoutTemplate(name: "Day B", sortOrder: 1, program: program)

        let squat = Exercise(
            name: "Squat",
            sortOrder: 0,
            setsRepsLabel: "3×5",
            startingWeight: 135,
            progressionMode: .everyWorkout,
            incrementAmount: 5,
            program: program
        )
        let benchPress = Exercise(
            name: "Bench Press",
            sortOrder: 1,
            setsRepsLabel: "3×5",
            startingWeight: 115,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 1,
            program: program
        )
        let barbellRow = Exercise(
            name: "Barbell Row",
            sortOrder: 2,
            setsRepsLabel: "3×8",
            startingWeight: 95,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 2,
            program: program
        )
        let dumbbellCurl = Exercise(
            name: "Dumbbell Curl",
            sortOrder: 3,
            setsRepsLabel: "3×10",
            startingWeight: 25,
            progressionMode: .manual,
            incrementAmount: 5,
            program: program
        )
        let deadlift = Exercise(
            name: "Deadlift",
            sortOrder: 4,
            setsRepsLabel: "1×5",
            startingWeight: 185,
            progressionMode: .everyWorkout,
            incrementAmount: 5,
            program: program
        )
        let overheadPress = Exercise(
            name: "Overhead Press",
            sortOrder: 5,
            setsRepsLabel: "3×5",
            startingWeight: 75,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 2,
            program: program
        )
        let latPulldown = Exercise(
            name: "Lat Pulldown",
            sortOrder: 6,
            setsRepsLabel: "3×8",
            startingWeight: 100,
            progressionMode: .everyNWeeks,
            incrementAmount: 5,
            intervalWeeks: 1,
            program: program
        )
        let lateralRaise = Exercise(
            name: "Lateral Raise",
            sortOrder: 7,
            setsRepsLabel: "3×12",
            startingWeight: 15,
            progressionMode: .manual,
            incrementAmount: 2.5,
            roundingIncrementOverride: 2.5,
            program: program
        )

        program.templates = [dayA, dayB]
        program.exercises = [
            squat,
            benchPress,
            barbellRow,
            dumbbellCurl,
            deadlift,
            overheadPress,
            latPulldown,
            lateralRaise
        ]

        context.insert(program)

        // Squat is shared across both Day A and Day B so its weight progresses every workout.
        let dayAExercises = [squat, benchPress, barbellRow, dumbbellCurl]
        for (idx, exercise) in dayAExercises.enumerated() {
            let link = TemplateExercise(sortOrder: idx, template: dayA, exercise: exercise)
            context.insert(link)
            dayA.templateExercises.append(link)
            exercise.templateEntries.append(link)
        }

        let dayBExercises = [squat, deadlift, overheadPress, latPulldown, lateralRaise]
        for (idx, exercise) in dayBExercises.enumerated() {
            let link = TemplateExercise(sortOrder: idx, template: dayB, exercise: exercise)
            context.insert(link)
            dayB.templateExercises.append(link)
            exercise.templateEntries.append(link)
        }

        try? context.save()
        return program
    }

    @MainActor
    static func createBlankProgram(in context: ModelContext) -> WorkoutProgram {
        let program = WorkoutProgram(
            name: "My Workout Program",
            scheduledWeekdays: [.sunday, .tuesday, .thursday],
            nextTemplateIndex: 0,
            defaultWeightUnit: .lbs,
            defaultRoundingIncrement: 5.0,
            deloadPercentage: 0.10
        )

        let dayA = WorkoutTemplate(name: "Day A", sortOrder: 0, program: program)
        let dayB = WorkoutTemplate(name: "Day B", sortOrder: 1, program: program)
        program.templates = [dayA, dayB]

        context.insert(program)
        try? context.save()
        return program
    }
}
