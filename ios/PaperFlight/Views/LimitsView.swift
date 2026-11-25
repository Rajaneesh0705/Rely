import SwiftUI

// MARK: - App Limit Model (local, source-of-truth on device)
struct PaperAppLimit: Identifiable {
    let id: UUID
    var appName: String
    var packageId: String
    var dailyLimitMinutes: Int  // 0 = no limit; max 240 (4 hours)
    var isEnabled: Bool
    var isDefault: Bool
}

class LimitsState: ObservableObject {
    static let maxLimitMinutes = 240
    @Published var limits: [PaperAppLimit] = [
        PaperAppLimit(id: UUID(), appName: "YouTube", packageId: "com.google.ios.youtube",
                      dailyLimitMinutes: 60, isEnabled: false, isDefault: true),
        PaperAppLimit(id: UUID(), appName: "Instagram", packageId: "com.burbn.instagram",
                      dailyLimitMinutes: 45, isEnabled: false, isDefault: true),
    ]

    func updateLimit(id: UUID, minutes: Int) {
        guard let i = limits.firstIndex(where: { $0.id == id }) else { return }
        limits[i].dailyLimitMinutes = min(minutes, LimitsState.maxLimitMinutes)
    }

    func toggleEnabled(id: UUID) {
        guard let i = limits.firstIndex(where: { $0.id == id }) else { return }
        limits[i].isEnabled.toggle()
    }

    func delete(id: UUID) {
        limits.removeAll { $0.id == id && !$0.isDefault }
    }
}

// MARK: - Limits Tab
struct LimitsView: View {
    @StateObject private var state = LimitsState()
    @State private var showAddSheet = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("App Limits")

                // Capability notice — honest about iOS constraints
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "info.circle")
                            .foregroundStyle(PaperColors.accentRocket)
                        Text("iOS Capability Notice")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Text("Full per-app time enforcement on iOS requires the **Family Controls** entitlement from Apple and the **ManagedSettings** and **DeviceActivity** frameworks. These are only available to apps that have received Apple's approval and are provisioned with that entitlement.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("Until the entitlement is approved, PaperFlight stores your limit settings locally and shows reminders, but cannot prevent an app from opening. The Android version of PaperFlight provides stronger limit enforcement.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                        .padding(.top, 2)
                }
                .paperCard()

                // Shorts/Reels notice
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 6) {
                        Image(systemName: "film")
                            .foregroundStyle(PaperColors.accentRocket)
                        Text("Shorts & Reels Counting")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Text("iOS does not expose APIs to count individual YouTube Shorts or Instagram Reels views. This counter is unavailable on iOS. It is available (as an estimate) on Android via session-duration analysis.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                .paperCard()

                // Limit cards
                Text("CONFIGURED LIMITS")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(PaperColors.inkSecondary)

                ForEach(state.limits) { limit in
                    limitCard(limit: limit)
                }

                Button("Add App Limit") { showAddSheet = true }
                    .buttonStyle(PaperSecondaryButtonStyle())
                    .frame(maxWidth: .infinity)

                // FamilyControls setup guide
                VStack(alignment: .leading, spacing: 8) {
                    Text("Enable Enforcement (Requires Apple Approval)")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("To use Family Controls:\n1. Apply at developer.apple.com → App Review → Request Entitlement → Family Controls\n2. Add com.apple.developer.family-controls to your Entitlements.plist\n3. Import FamilyControls, ManagedSettings, DeviceActivity\n4. Add a DeviceActivityMonitor extension target in Xcode\n5. Add a DeviceActivityReport extension for the per-app usage UI\nSee ios/README.md for the full setup guide.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                .paperCard()
            }
            .padding(20)
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
        .sheet(isPresented: $showAddSheet) {
            AddLimitSheet { name, packageId, minutes in
                state.limits.append(PaperAppLimit(
                    id: UUID(), appName: name, packageId: packageId,
                    dailyLimitMinutes: minutes, isEnabled: true, isDefault: false
                ))
                showAddSheet = false
            }
        }
    }

    private func limitCard(limit: PaperAppLimit) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        if limit.isDefault {
                            Text("DEFAULT")
                                .font(.system(size: 9, weight: .semibold))
                                .foregroundStyle(PaperColors.accentRocket)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(PaperColors.accentRocket.opacity(0.12))
                                .clipShape(RoundedRectangle(cornerRadius: 4))
                        }
                        Text(limit.appName)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Text("Limit: \(limit.dailyLimitMinutes)m / day  ·  Enforcement: reminder only on iOS")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                Spacer()
                Toggle("", isOn: Binding(
                    get: { limit.isEnabled },
                    set: { _ in state.toggleEnabled(id: limit.id) }
                ))
                .labelsHidden()
                .tint(PaperColors.accentRocket)
            }
            if !limit.isDefault {
                Button("Remove") { state.delete(id: limit.id) }
                    .font(.caption)
                    .foregroundStyle(.red.opacity(0.7))
            }
        }
        .paperCard()
    }

    private func sectionHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(.title2, design: .serif, weight: .semibold))
            .foregroundStyle(PaperColors.inkPrimary)
    }
}

struct AddLimitSheet: View {
    @State private var appName = ""
    @State private var minutes = 60
    var onAdd: (String, String, Int) -> Void

    var body: some View {
        NavigationStack {
            Form {
                Section("App Name") {
                    TextField("e.g. TikTok", text: $appName)
                }
                Section("Daily Limit") {
                    Stepper("\(minutes) minutes", value: $minutes, in: 5...240, step: 5)
                    Text("Maximum: 4 hours (240 minutes). Reminder only on iOS.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("Add Limit")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { onAdd("","",0) } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") { onAdd(appName, appName.lowercased().replacingOccurrences(of: " ", with: "."), minutes) }
                        .disabled(appName.isEmpty)
                }
            }
        }
    }
}

#Preview {
    LimitsView()
}
