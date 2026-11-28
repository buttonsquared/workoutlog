import Foundation
import UserNotifications

/// Schedules a local notification for the end of a rest period so the alarm
/// sounds even when the app is in the background or another app is open.
@MainActor
final class RestAlarm: NSObject, UNUserNotificationCenterDelegate {
    static let shared = RestAlarm()

    private let requestID = "workoutlog.rest-timer"
    private var center: UNUserNotificationCenter { .current() }

    /// Call once at launch so alarms also play while the app is in the foreground.
    func configure() {
        center.delegate = self
    }

    func requestAuthorizationIfNeeded() {
        guard !AppEnvironment.isUITesting else { return }
        center.getNotificationSettings { settings in
            guard settings.authorizationStatus == .notDetermined else { return }
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in }
        }
    }

    func schedule(in seconds: Int, title: String, body: String) {
        cancel()
        guard seconds > 0 else { return }

        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        // Breaks through Focus modes when the Time Sensitive capability is enabled; otherwise treated as active.
        content.interruptionLevel = .timeSensitive

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: TimeInterval(seconds), repeats: false)
        center.add(UNNotificationRequest(identifier: requestID, content: content, trigger: trigger))
    }

    func cancel() {
        center.removePendingNotificationRequests(withIdentifiers: [requestID])
        center.removeDeliveredNotifications(withIdentifiers: [requestID])
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound, .list])
    }
}
