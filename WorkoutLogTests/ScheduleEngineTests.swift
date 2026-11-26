import XCTest
#if canImport(WorkoutLogCore)
import WorkoutLogCore
#else
@testable import WorkoutLog
#endif

final class ScheduleEngineTests: XCTestCase {
    private var calendar: Calendar!
    private var dayA: TemplateSummary!
    private var dayB: TemplateSummary!

    override func setUp() {
        super.setUp()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        calendar = cal
        dayA = TemplateSummary(id: UUID(), name: "Day A", sortOrder: 0)
        dayB = TemplateSummary(id: UUID(), name: "Day B", sortOrder: 1)
    }

    private func makeDate(year: Int, month: Int, day: Int) -> Date {
        let components = DateComponents(year: year, month: month, day: day, hour: 10)
        return calendar.date(from: components)!
    }

    func testMissedTuesdayCarriesOverDayAToThursdayAndDayBToSunday() {
        // Nov 2026:
        // Sun Nov 15, Tue Nov 17, Thu Nov 19, Sun Nov 22, Tue Nov 24
        let schedule: Set<Weekday> = [.tuesday, .thursday, .sunday]
        let programStart = makeDate(year: 2026, month: 11, day: 1)
        let completedSundayNov15 = makeDate(year: 2026, month: 11, day: 15)

        // Completed Day B on Sun Nov 15 -> nextTemplateIndex is 0 (Day A).
        // Missed Tue Nov 17. Now it is Thu Nov 19!
        let thursdayNov19 = makeDate(year: 2026, month: 11, day: 19)

        let missed = ScheduleEngine.mostRecentMissedScheduledDate(
            scheduledWeekdays: schedule,
            lastCompletedSessionDate: completedSundayNov15,
            programStartDate: programStart,
            asOf: thursdayNov19,
            calendar: calendar
        )
        XCTAssertEqual(missed, calendar.startOfDay(for: makeDate(year: 2026, month: 11, day: 17)))

        let upcoming = ScheduleEngine.upcomingWorkouts(
            templates: [dayA, dayB],
            scheduledWeekdays: schedule,
            nextTemplateIndex: 0,
            lastCompletedSessionDate: completedSundayNov15,
            programStartDate: programStart,
            from: thursdayNov19,
            count: 3,
            calendar: calendar
        )

        XCTAssertEqual(upcoming.count, 3)

        // Thu Nov 19 -> Day A (today, carried over from Tue)
        XCTAssertEqual(upcoming[0].weekday, .thursday)
        XCTAssertEqual(upcoming[0].template.name, "Day A")
        XCTAssertTrue(upcoming[0].isToday)
        XCTAssertTrue(upcoming[0].isCarriedOver)

        // Sun Nov 22 -> Day B
        XCTAssertEqual(upcoming[1].weekday, .sunday)
        XCTAssertEqual(upcoming[1].template.name, "Day B")
        XCTAssertFalse(upcoming[1].isToday)
        XCTAssertFalse(upcoming[1].isCarriedOver)

        // Tue Nov 24 -> Day A
        XCTAssertEqual(upcoming[2].weekday, .tuesday)
        XCTAssertEqual(upcoming[2].template.name, "Day A")
        XCTAssertFalse(upcoming[2].isCarriedOver)
    }

    func testCompletingTodayAdvancesNextSlotToFutureScheduledDay() {
        let schedule: Set<Weekday> = [.tuesday, .thursday, .sunday]
        let programStart = makeDate(year: 2026, month: 11, day: 1)
        let tuesdayNov17 = makeDate(year: 2026, month: 11, day: 17)

        // Completed Day A on Tue Nov 17 -> nextTemplateIndex advanced to 1 (Day B)
        let nextIndex = ScheduleEngine.nextIndexAfterCompleting(completedTemplateIndex: 0, templateCount: 2)
        XCTAssertEqual(nextIndex, 1)

        let upcoming = ScheduleEngine.upcomingWorkouts(
            templates: [dayA, dayB],
            scheduledWeekdays: schedule,
            nextTemplateIndex: nextIndex,
            lastCompletedSessionDate: tuesdayNov17,
            programStartDate: programStart,
            from: tuesdayNov17,
            count: 2,
            calendar: calendar
        )

        XCTAssertEqual(upcoming.count, 2)
        XCTAssertEqual(upcoming[0].weekday, .thursday)
        XCTAssertEqual(upcoming[0].template.name, "Day B")
        XCTAssertFalse(upcoming[0].isToday)
        XCTAssertFalse(upcoming[0].isCarriedOver)

        XCTAssertEqual(upcoming[1].weekday, .sunday)
        XCTAssertEqual(upcoming[1].template.name, "Day A")
    }

    func testThreeDayRotationCyclesCorrectly() {
        let dayC = TemplateSummary(id: UUID(), name: "Day C", sortOrder: 2)
        let schedule: Set<Weekday> = [.monday, .wednesday, .friday]
        let mondayNov16 = makeDate(year: 2026, month: 11, day: 16)

        let upcoming = ScheduleEngine.upcomingWorkouts(
            templates: [dayA, dayB, dayC],
            scheduledWeekdays: schedule,
            nextTemplateIndex: 1,
            lastCompletedSessionDate: nil,
            programStartDate: mondayNov16,
            from: mondayNov16,
            count: 4,
            calendar: calendar
        )

        XCTAssertEqual(upcoming.map(\.template.name), ["Day B", "Day C", "Day A", "Day B"])
    }
}
