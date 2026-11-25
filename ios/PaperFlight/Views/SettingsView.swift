import SwiftUI

struct SettingsView: View {
    @Binding var selectedTheme: PaperThemeMode
    @State private var showPasscodeInfo = false
    @State private var showAbout = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("Settings")

                // Appearance
                VStack(alignment: .leading, spacing: 10) {
                    Text("APPEARANCE")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("Paper Appearance")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("System is the default. Light uses warm archival paper; Dark uses night-desk ink.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                    Picker("Appearance", selection: $selectedTheme) {
                        ForEach(PaperThemeMode.allCases) { mode in
                            Text(mode.rawValue).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                }
                .paperCard()

                // Emergency Override / Passcode
                VStack(alignment: .leading, spacing: 10) {
                    Text("EMERGENCY OVERRIDE")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Override Passcode")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(PaperColors.inkPrimary)
                            Text("Set a passcode that lets you end a focus session early. Requires effort by design — this is a soft commitment tool, not a lock.")
                                .font(.caption)
                                .foregroundStyle(PaperColors.inkSecondary)
                        }
                        Spacer()
                        Button {
                            showPasscodeInfo = true
                        } label: {
                            Image(systemName: "chevron.right")
                                .foregroundStyle(PaperColors.inkSecondary)
                        }
                    }
                }
                .paperCard()
                .alert("Emergency Override Passcode", isPresented: $showPasscodeInfo) {
                    Button("OK") { }
                } message: {
                    Text("On iOS, the passcode is stored in the device Keychain. It acts as an intentional friction point — you must enter it to end a session early. Passcode management uses PBKDF2 key derivation, the same as the Android app.")
                }

                // Notifications
                VStack(alignment: .leading, spacing: 8) {
                    Text("NOTIFICATIONS")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("Schedule & Focus Reminders")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("PaperFlight uses local UNUserNotificationCenter notifications for schedule reminders and session completion. No internet connection required. Enable notifications in iOS Settings > PaperFlight.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                    Button("Open iOS Settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    }
                    .font(.subheadline)
                    .foregroundStyle(PaperColors.accentRocket)
                }
                .paperCard()

                // Platform notes
                VStack(alignment: .leading, spacing: 8) {
                    Text("PLATFORM")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("About iOS Capabilities")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("• App blocking requires the Family Controls entitlement from Apple.\n• Shorts/Reels counting is unavailable on iOS.\n• Device unlocks cannot be counted by third-party apps.\n• The Android version provides stronger blocking enforcement.\n• Full setup instructions are in ios/README.md.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                .paperCard()

                // About
                VStack(alignment: .leading, spacing: 8) {
                    Text("ABOUT")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("PaperFlight")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(PaperColors.inkPrimary)
                            Text("Version 0.5.0  ·  iOS Companion")
                                .font(.caption)
                                .foregroundStyle(PaperColors.inkSecondary)
                        }
                        Spacer()
                    }
                    Text("All features are free. No paywalls, no subscriptions, no locked tiers.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("PaperFlight is an original product. The paper-first design and all feature implementations are original work. This app does not copy, decompile, or redistribute any third-party app.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                        .padding(.top, 2)
                }
                .paperCard()
            }
            .padding(20)
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
    }

    private func sectionHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(.title2, design: .serif, weight: .semibold))
            .foregroundStyle(PaperColors.inkPrimary)
    }
}

#Preview {
    SettingsView(selectedTheme: .constant(.system))
}
