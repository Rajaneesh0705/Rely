import WidgetKit
import SwiftUI

// MARK: - Widget Timeline Entry
// Widgets display local summaries only and cannot enforce app blocking on iOS.
struct PaperFlightWidgetEntry: TimelineEntry {
    let date: Date
    let streakDays: Int
    let todayFocusMinutes: Int
    let nextScheduleName: String
    let nextScheduleWindow: String
}

// MARK: - Timeline Provider
struct PaperFlightWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> PaperFlightWidgetEntry {
        PaperFlightWidgetEntry(
            date: Date(),
            streakDays: 7,
            todayFocusMinutes: 85,
            nextScheduleName: "Morning Focus",
            nextScheduleWindow: "07:00 – 09:00"
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (PaperFlightWidgetEntry) -> Void) {
        completion(loadEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<PaperFlightWidgetEntry>) -> Void) {
        let entry = loadEntry()
        // Refresh every 30 minutes within WidgetKit budget
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: Date()) ?? Date().addingTimeInterval(1800)
        let timeline = Timeline(entries: [entry], policy: .after(nextRefresh))
        completion(timeline)
    }

    private func loadEntry() -> PaperFlightWidgetEntry {
        // Read shared App Group UserDefaults when configured in Xcode:
        // UserDefaults(suiteName: "group.com.paperflight.app")
        let defaults = UserDefaults(suiteName: "group.com.paperflight.app") ?? .standard
        let streak = defaults.object(forKey: "pf_streak_days") as? Int ?? 7
        let focusMinutes = defaults.object(forKey: "pf_today_focus_minutes") as? Int ?? 85
        let scheduleName = defaults.string(forKey: "pf_next_schedule_name") ?? "Morning Focus"
        let scheduleWindow = defaults.string(forKey: "pf_next_schedule_window") ?? "07:00 – 09:00"
        return PaperFlightWidgetEntry(
            date: Date(),
            streakDays: streak,
            todayFocusMinutes: focusMinutes,
            nextScheduleName: scheduleName,
            nextScheduleWindow: scheduleWindow
        )
    }
}

// MARK: - Widget View
struct PaperFlightWidgetEntryView: View {
    @Environment(\.widgetFamily) var family
    var entry: PaperFlightWidgetEntry

    private let paperBg = Color(red: 0.969, green: 0.953, blue: 0.918)
    private let inkPrimary = Color(red: 0.118, green: 0.106, blue: 0.094)
    private let inkSecondary = Color(red: 0.361, green: 0.333, blue: 0.298)
    private let accentRocket = Color(red: 0.769, green: 0.341, blue: 0.227)

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("PAPERFLIGHT")
                .font(.system(size: 10, weight: .semibold))
                .foregroundStyle(accentRocket)

            if family == .systemSmall {
                Text("\(entry.streakDays)d streak")
                    .font(.system(.title2, design: .serif, weight: .semibold))
                    .foregroundStyle(inkPrimary)
                Text("\(entry.todayFocusMinutes)m focus today")
                    .font(.caption)
                    .foregroundStyle(inkSecondary)
                Spacer(minLength: 0)
                Text(entry.nextScheduleName)
                    .font(.caption2.weight(.medium))
                    .foregroundStyle(inkSecondary)
                    .lineLimit(1)
            } else {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(entry.streakDays)-day streak")
                            .font(.system(.title3, design: .serif, weight: .semibold))
                            .foregroundStyle(inkPrimary)
                        Text("\(entry.todayFocusMinutes) min focused today")
                            .font(.caption)
                            .foregroundStyle(inkSecondary)
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 2) {
                        Text("Next Schedule")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(accentRocket)
                        Text(entry.nextScheduleName)
                            .font(.caption.weight(.medium))
                            .foregroundStyle(inkPrimary)
                        Text(entry.nextScheduleWindow)
                            .font(.caption2)
                            .foregroundStyle(inkSecondary)
                    }
                }
                Spacer(minLength: 0)
                Text("Shorts/Reels count: Unavailable on iOS")
                    .font(.caption2)
                    .foregroundStyle(inkSecondary)
            }
        }
        .padding(14)
        .containerBackground(paperBg, for: .widget)
        .widgetURL(URL(string: "paperflight://focus"))
    }
}

// MARK: - Widget Definition
struct PaperFlightWidget: Widget {
    let kind: String = "PaperFlightWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: PaperFlightWidgetProvider()) { entry in
            PaperFlightWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("PaperFlight Desk")
        .description("Shows your focus streak, today's focus minutes, and next schedule.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
