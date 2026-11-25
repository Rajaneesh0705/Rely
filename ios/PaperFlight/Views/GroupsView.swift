import SwiftUI

// MARK: - Local Group Models
struct PaperMember: Identifiable {
    let id: UUID
    let name: String
    let avatarLetter: Character
    let focusMinutes: Int
    let sessionsCompleted: Int
    let streakDays: Int
    let shortReelsCount: Int  // -1 = not shared
    let isYou: Bool
}

struct PaperGroup: Identifiable {
    let id: UUID
    var name: String
    var inviteCode: String
    var members: [PaperMember]
    var isDemo: Bool  // fictional demo data
    var shareMinutes: Bool
    var shareSessions: Bool
    var shareStreak: Bool
    var shareReels: Bool
}

class GroupsState: ObservableObject {
    @Published var groups: [PaperGroup] = [
        PaperGroup(
            id: UUID(), name: "Monsoon Study Desk",
            inviteCode: "MSDEMO",
            members: [
                PaperMember(id: UUID(), name: "You (Demo)",     avatarLetter: "Y", focusMinutes: 85,  sessionsCompleted: 3, streakDays: 7,  shortReelsCount: 12, isYou: true),
                PaperMember(id: UUID(), name: "Ravi",           avatarLetter: "R", focusMinutes: 110, sessionsCompleted: 4, streakDays: 12, shortReelsCount: 8,  isYou: false),
                PaperMember(id: UUID(), name: "Priya",          avatarLetter: "P", focusMinutes: 60,  sessionsCompleted: 2, streakDays: 3,  shortReelsCount: 25, isYou: false),
            ],
            isDemo: true,
            shareMinutes: true, shareSessions: true, shareStreak: true, shareReels: true
        ),
        PaperGroup(
            id: UUID(), name: "Night Owl Readers",
            inviteCode: "NORDEMO",
            members: [
                PaperMember(id: UUID(), name: "You (Demo)",  avatarLetter: "Y", focusMinutes: 50,  sessionsCompleted: 2, streakDays: 7,  shortReelsCount: -1, isYou: true),
                PaperMember(id: UUID(), name: "Sindhu",      avatarLetter: "S", focusMinutes: 75,  sessionsCompleted: 3, streakDays: 5,  shortReelsCount: -1, isYou: false),
                PaperMember(id: UUID(), name: "Mahesh",      avatarLetter: "M", focusMinutes: 120, sessionsCompleted: 5, streakDays: 21, shortReelsCount: -1, isYou: false),
            ],
            isDemo: true,
            shareMinutes: true, shareSessions: true, shareStreak: false, shareReels: false
        )
    ]

    @Published var selectedGroupId: UUID?

    var selectedGroup: PaperGroup? {
        guard let id = selectedGroupId else { return groups.first }
        return groups.first { $0.id == id }
    }

    func focusLeader(in group: PaperGroup) -> [PaperMember] {
        group.members
            .filter { group.shareMinutes }
            .sorted { $0.focusMinutes > $1.focusMinutes }
    }

    func scrollLeader(in group: PaperGroup) -> [PaperMember] {
        group.members
            .filter { $0.shortReelsCount >= 0 && group.shareReels }
            .sorted { $0.shortReelsCount < $1.shortReelsCount }
    }
}

// MARK: - Groups Tab
struct GroupsView: View {
    @StateObject private var state = GroupsState()
    @State private var showJoinSheet = false
    @State private var showCreateSheet = false
    @State private var joinCode = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("Circle")

                // Demo notice
                demoNotice

                // Group Picker
                if state.groups.count > 1 {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 10) {
                            ForEach(state.groups) { g in
                                Button(g.name) {
                                    state.selectedGroupId = g.id
                                }
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(state.selectedGroup?.id == g.id ? PaperColors.paperSheet : PaperColors.accentRocket)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .background(state.selectedGroup?.id == g.id ? PaperColors.accentRocket : PaperColors.paperFold)
                                .clipShape(RoundedRectangle(cornerRadius: 20))
                            }
                        }
                    }
                }

                if let group = state.selectedGroup {
                    groupDetail(group)
                }

                // Join / Create
                HStack(spacing: 12) {
                    Button("Join Group") { showJoinSheet = true }
                        .buttonStyle(PaperSecondaryButtonStyle())
                    Button("Create Group") { showCreateSheet = true }
                        .buttonStyle(PaperPrimaryButtonStyle())
                }

                // Privacy note
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 6) {
                        Image(systemName: "lock.shield")
                            .foregroundStyle(PaperColors.accentRocket)
                        Text("Privacy")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Text("Raw app usage, app names, unlock events, and schedule details stay on your device. For each group you choose exactly what to share: focus minutes, sessions, streak, or Shorts/Reels count. Groups are independent — joining one group never reveals your data to another.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                    Text("Cross-device syncing requires a backend. Demo groups are local fictional data only and do not sync with real people.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                        .padding(.top, 2)
                }
                .paperCard()
            }
            .padding(20)
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
        .sheet(isPresented: $showJoinSheet) {
            joinSheet
        }
        .sheet(isPresented: $showCreateSheet) {
            createSheet
        }
    }

    private var demoNotice: some View {
        HStack(spacing: 8) {
            Image(systemName: "sparkles")
                .foregroundStyle(PaperColors.accentRocket)
            VStack(alignment: .leading, spacing: 2) {
                Text("Demo Groups")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(PaperColors.inkPrimary)
                Text("The groups below use fictional local data to show how Circle works. Real cross-device groups require a backend that hasn't shipped yet.")
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }
        }
        .paperCard()
    }

    private func groupDetail(_ group: PaperGroup) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            // Group header
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(group.name)
                        .font(.headline)
                        .foregroundStyle(PaperColors.inkPrimary)
                    if group.isDemo {
                        Text("DEMO")
                            .font(.system(size: 9, weight: .semibold))
                            .foregroundStyle(PaperColors.accentRocket)
                            .padding(.horizontal, 5).padding(.vertical, 2)
                            .background(PaperColors.accentRocket.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 4))
                    }
                }
                Text("Invite code: \(group.inviteCode)")
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }
            .paperCard()

            // Focus Battle leaderboard
            if group.shareMinutes {
                leaderboardCard(title: "Focus Battle — Today",
                                subtitle: "Highest shared focus minutes wins",
                                rows: state.focusLeader(in: group).enumerated().map { (i, m) in
                                    LeaderRow(rank: i+1, name: m.name, isYou: m.isYou,
                                              value: "\(m.focusMinutes)m", isWinner: i == 0)
                                })
            }

            // Scroll Battle leaderboard
            let scrollers = state.scrollLeader(in: group)
            if !scrollers.isEmpty {
                leaderboardCard(title: "Scroll Battle — Today",
                                subtitle: "Lowest Shorts/Reels count wins (estimated)",
                                rows: scrollers.enumerated().map { (i, m) in
                                    LeaderRow(rank: i+1, name: m.name, isYou: m.isYou,
                                              value: "\(m.shortReelsCount) reels", isWinner: i == 0)
                                })
            }

            // Members list
            VStack(alignment: .leading, spacing: 8) {
                Text("MEMBERS")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(PaperColors.inkSecondary)
                ForEach(group.members) { member in
                    HStack(spacing: 10) {
                        Circle()
                            .fill(PaperColors.accentRocket.opacity(0.2))
                            .frame(width: 32, height: 32)
                            .overlay(Text(String(member.avatarLetter)).font(.subheadline.weight(.semibold)).foregroundStyle(PaperColors.accentRocket))
                        Text(member.name)
                            .font(.subheadline)
                            .foregroundStyle(member.isYou ? PaperColors.accentRocket : PaperColors.inkPrimary)
                        Spacer()
                        if group.shareStreak {
                            Text("\(member.streakDays)d streak")
                                .font(.caption)
                                .foregroundStyle(PaperColors.inkSecondary)
                        }
                    }
                }
            }
            .paperCard()
        }
    }

    private func leaderboardCard(title: String, subtitle: String, rows: [LeaderRow]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(PaperColors.inkPrimary)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }
            Divider()
            ForEach(rows) { row in
                HStack {
                    Text("#\(row.rank)").font(.caption.weight(.semibold)).foregroundStyle(row.isWinner ? PaperColors.accentRocket : PaperColors.inkSecondary).frame(width: 28, alignment: .leading)
                    Text(row.name).font(.subheadline).foregroundStyle(row.isYou ? PaperColors.accentRocket : PaperColors.inkPrimary)
                    Spacer()
                    Text(row.value).font(.caption.weight(.medium)).foregroundStyle(PaperColors.inkSecondary)
                }
            }
        }
        .paperCard()
    }

    private var joinSheet: some View {
        NavigationStack {
            Form {
                Section("Invite Code") {
                    TextField("Enter code or paste link", text: $joinCode)
                        .textInputAutocapitalization(.characters)
                }
                Text("Ask a group owner for their invite code or paperflight://join/CODE link. Cross-device joining requires a backend — demo codes only work locally.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            .navigationTitle("Join Group")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showJoinSheet = false } }
                ToolbarItem(placement: .confirmationAction) { Button("Join") { showJoinSheet = false }.disabled(joinCode.isEmpty) }
            }
        }
    }

    private var createSheet: some View {
        NavigationStack {
            Form {
                Section { Text("Give your group a name. Members join using the invite code shown after creation.") }
                Section("Group Name") {
                    TextField("e.g. Study Squad", text: $joinCode)
                }
            }
            .navigationTitle("Create Group")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showCreateSheet = false } }
                ToolbarItem(placement: .confirmationAction) { Button("Create") { showCreateSheet = false }.disabled(joinCode.isEmpty) }
            }
        }
    }

    private func sectionHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(.title2, design: .serif, weight: .semibold))
            .foregroundStyle(PaperColors.inkPrimary)
    }
}

struct LeaderRow: Identifiable {
    let id = UUID()
    let rank: Int
    let name: String
    let isYou: Bool
    let value: String
    let isWinner: Bool
}

#Preview {
    GroupsView()
}
