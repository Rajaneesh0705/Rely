import SwiftUI

// MARK: - Reports Tab
// Shows daily focus summary, streak, honest iOS limitations for Shorts/Reels.
struct ReportsView: View {
    // Local demo data — replace with real persistence when backend is ready
    @State private var focusMinutesToday = 85
    @State private var sessionsToday = 3
    @State private var currentStreak = 7
    @State private var longestStreak = 12
    @State private var breaksUsed = 2
    @State private var overridesUsed = 0
    @State private var selectedDay = 0  // 0 = Today, 1 = Yesterday

    private let dayLabels = ["Today", "Yesterday"]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("Daily Report")

                // Day selector
                Picker("Day", selection: $selectedDay) {
                    ForEach(0..<dayLabels.count, id: \.self) { i in
                        Text(dayLabels[i]).tag(i)
                    }
                }
                .pickerStyle(.segmented)

                // Focus summary
                VStack(alignment: .leading, spacing: 12) {
                    Text("FOCUS SUMMARY")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(RelyColors.inkSecondary)

                    statRow(label: "Focus Time", value: "\(focusMinutesToday) min")
                    Divider()
                    statRow(label: "Sessions Completed", value: "\(sessionsToday)")
                    Divider()
                    statRow(label: "Breaks Used", value: "\(breaksUsed)")
                    Divider()
                    statRow(label: "Emergency Overrides", value: "\(overridesUsed)")
                }
                .relyCard()

                // Streak card
                VStack(alignment: .leading, spacing: 12) {
                    Text("STREAK")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(RelyColors.inkSecondary)
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("\(currentStreak)")
                                .font(.system(size: 48, weight: .thin, design: .serif))
                                .foregroundStyle(RelyColors.inkPrimary)
                            Text("day streak")
                                .font(.caption)
                                .foregroundStyle(RelyColors.inkSecondary)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 4) {
                            Text("Best: \(longestStreak)d")
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(RelyColors.inkPrimary)
                            Text("Complete ≥ 1 session\nper day to build streak")
                                .font(.caption)
                                .foregroundStyle(RelyColors.inkSecondary)
                                .multilineTextAlignment(.trailing)
                        }
                    }
                }
                .relyCard()

                // Shorts / Reels — honest unavailability notice
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "film")
                            .foregroundStyle(RelyColors.accentRocket)
                        Text("Shorts & Reels Counter")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(RelyColors.inkPrimary)
                    }
                    Text("Unavailable on iOS")
                        .font(.headline)
                        .foregroundStyle(RelyColors.inkSecondary)
                    Text("iOS does not provide APIs to count individual YouTube Shorts or Instagram Reels views. This counter is only available on Android, where Rely uses session-duration analysis to estimate short-form consumption (labeled as Estimated, not an exact count).")
                        .font(.caption)
                        .foregroundStyle(RelyColors.inkSecondary)
                }
                .relyCard()

                // Screen time note
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "iphone")
                            .foregroundStyle(RelyColors.accentRocket)
                        Text("Screen Time Data")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(RelyColors.inkPrimary)
                    }
                    Text("Per-app screen time data on iOS requires the Family Controls entitlement from Apple and the DeviceActivity framework. Without this entitlement, Rely can only track focus sessions started inside the app itself.")
                        .font(.caption)
                        .foregroundStyle(RelyColors.inkSecondary)
                    Text("Device unlock counts are not available to third-party iOS apps. Rely does not claim to count or report them.")
                        .font(.caption)
                        .foregroundStyle(RelyColors.inkSecondary)
                        .padding(.top, 2)
                }
                .relyCard()

                // Weekly chart placeholder
                VStack(alignment: .leading, spacing: 10) {
                    Text("WEEKLY FOCUS (MINUTES)")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(RelyColors.inkSecondary)
                    weeklyBars
                }
                .relyCard()
            }
            .padding(20)
        }
        .background(RelyColors.canvas.ignoresSafeArea())
    }

    private var weeklyBars: some View {
        let values: [Int] = [45, 90, 60, 75, 120, 85, 85]
        let days = ["Mo","Tu","We","Th","Fr","Sa","Su"]
        let maxV = values.max() ?? 1
        return HStack(alignment: .bottom, spacing: 8) {
            ForEach(0..<7, id: \.self) { i in
                VStack(spacing: 4) {
                    Rectangle()
                        .fill(i == 6 ? RelyColors.accentRocket : RelyColors.surfaceFold)
                        .frame(height: CGFloat(values[i]) / CGFloat(maxV) * 80)
                        .clipShape(RoundedRectangle(cornerRadius: 4))
                    Text(days[i])
                        .font(.caption2)
                        .foregroundStyle(RelyColors.inkSecondary)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .frame(height: 100)
    }

    private func statRow(label: String, value: String) -> some View {
        HStack {
            Text(label)
                .font(.subheadline)
                .foregroundStyle(RelyColors.inkSecondary)
            Spacer()
            Text(value)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(RelyColors.inkPrimary)
        }
    }

    private func sectionHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(.title2, design: .serif, weight: .semibold))
            .foregroundStyle(RelyColors.inkPrimary)
    }
}

#Preview {
    ReportsView()
}
