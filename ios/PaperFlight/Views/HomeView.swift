import SwiftUI

enum PaperTab: Hashable {
    case home, focus, limits, circle, reports
}

struct HomeView: View {
    @Binding var selectedTheme: PaperThemeMode
    @State private var selectedTab: PaperTab = .home
    @State private var showSchedules = false
    @State private var showSettings = false

    var body: some View {
        TabView(selection: $selectedTab) {
            NavigationStack {
                homeContent
                    .navigationDestination(isPresented: $showSchedules) {
                        SchedulesView()
                    }
                    .navigationDestination(isPresented: $showSettings) {
                        SettingsView(selectedTheme: $selectedTheme)
                    }
            }
            .tabItem {
                Label("Home", systemImage: "house")
            }
            .tag(PaperTab.home)

            FocusView()
                .tabItem { Label("Focus", systemImage: "timer") }
                .tag(PaperTab.focus)

            LimitsView()
                .tabItem { Label("Limits", systemImage: "hourglass") }
                .tag(PaperTab.limits)

            GroupsView()
                .tabItem { Label("Circle", systemImage: "person.2") }
                .tag(PaperTab.circle)

            ReportsView()
                .tabItem { Label("Reports", systemImage: "chart.bar") }
                .tag(PaperTab.reports)
        }
        .tint(PaperColors.accentRocket)
    }

    private var homeContent: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                // Masthead
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("PAPERFLIGHT")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(PaperColors.accentRocket)
                        Text("Quiet Focus Desk")
                            .font(.system(.largeTitle, design: .serif, weight: .semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Spacer()
                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                            .font(.title3)
                            .foregroundStyle(PaperColors.inkSecondary)
                            .padding(8)
                            .background(PaperColors.paperSheet)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(PaperColors.hairlineBorder, lineWidth: 1))
                    }
                    .accessibilityLabel("Settings")
                }

                Divider()

                // Streak & Quick Launch
                VStack(alignment: .leading, spacing: 10) {
                    Text("FOCUS STREAK")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.accentRocket)
                    Text("7 days")
                        .font(.system(.title, design: .serif, weight: .semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("Complete at least 1 focus session per day to grow your streak. Everything in PaperFlight is free—no paywalls or locked tiers.")
                        .font(.subheadline)
                        .foregroundStyle(PaperColors.inkSecondary)

                    HStack(spacing: 10) {
                        Button("Start Focus") {
                            selectedTab = .focus
                        }
                        .buttonStyle(PaperPrimaryButtonStyle())

                        Button("Schedules") {
                            showSchedules = true
                        }
                        .buttonStyle(PaperSecondaryButtonStyle())
                    }
                    .padding(.top, 4)
                }
                .paperCard()

                // Quick Links to Companion Areas
                VStack(alignment: .leading, spacing: 10) {
                    Text("WORKSPACE")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)

                    quickRow(title: "Focus Schedules", subtitle: "4 starter schedules + custom blocks", icon: "calendar.badge.clock") {
                        showSchedules = true
                    }
                    Divider()
                    quickRow(title: "App Limits", subtitle: "Local reminders (Family Controls note)", icon: "hourglass") {
                        selectedTab = .limits
                    }
                    Divider()
                    quickRow(title: "Friend Circle (Demo)", subtitle: "Local demo groups & per-group privacy", icon: "person.2") {
                        selectedTab = .circle
                    }
                    Divider()
                    quickRow(title: "Daily Reports", subtitle: "Focus minutes, streak & iOS status", icon: "chart.bar") {
                        selectedTab = .reports
                    }
                    Divider()
                    quickRow(title: "Settings & Passcode", subtitle: "Theme, emergency override & about", icon: "gearshape") {
                        showSettings = true
                    }
                }
                .paperCard()

                // Theme quick picker
                VStack(alignment: .leading, spacing: 8) {
                    Text("Paper Appearance")
                        .font(.headline)
                        .foregroundStyle(PaperColors.inkPrimary)
                    Picker("Appearance", selection: $selectedTheme) {
                        ForEach(PaperThemeMode.allCases) { mode in
                            Text(mode.rawValue).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                }
                .paperCard()
            }
            .padding(20)
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
    }

    private func quickRow(title: String, subtitle: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .foregroundStyle(PaperColors.accentRocket)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }
        }
        .buttonStyle(.plain)
    }
}
