import SwiftUI

// MARK: - Schedule Model (local, in-app state)
struct PaperSchedule: Identifiable {
    let id: UUID
    var name: String
    var startHour: Int   // 0–23
    var startMinute: Int
    var endHour: Int
    var endMinute: Int
    var days: Set<Int>   // 0=Sun … 6=Sat
    var isEnabled: Bool
    var isStarter: Bool  // the 4 built-in starters cannot be deleted

    var startLabel: String { String(format: "%02d:%02d", startHour, startMinute) }
    var endLabel: String   { String(format: "%02d:%02d", endHour,   endMinute)   }
    var dayLabels: String  {
        let names = ["Su","Mo","Tu","We","Th","Fr","Sa"]
        return days.sorted().map { names[$0] }.joined(separator: " ")
    }
}

class SchedulesState: ObservableObject {
    @Published var schedules: [PaperSchedule] = [
        PaperSchedule(id: UUID(), name: "Morning Focus",
                      startHour: 7, startMinute: 0, endHour: 9, endMinute: 0,
                      days: [1,2,3,4,5], isEnabled: true, isStarter: true),
        PaperSchedule(id: UUID(), name: "Deep Work Block",
                      startHour: 10, startMinute: 0, endHour: 12, endMinute: 0,
                      days: [1,2,3,4,5], isEnabled: false, isStarter: true),
        PaperSchedule(id: UUID(), name: "Evening Study",
                      startHour: 19, startMinute: 0, endHour: 21, endMinute: 0,
                      days: [0,1,2,3,4,5,6], isEnabled: false, isStarter: true),
        PaperSchedule(id: UUID(), name: "Weekend Deep Dive",
                      startHour: 9, startMinute: 0, endHour: 12, endMinute: 0,
                      days: [0,6], isEnabled: false, isStarter: true),
    ]

    func toggle(id: UUID) {
        guard let i = schedules.firstIndex(where: { $0.id == id }) else { return }
        schedules[i].isEnabled.toggle()
    }

    func delete(id: UUID) {
        schedules.removeAll { $0.id == id && !$0.isStarter }
    }

    func add(_ s: PaperSchedule) {
        schedules.append(s)
    }
}

// MARK: - Schedules Tab
struct SchedulesView: View {
    @StateObject private var state = SchedulesState()
    @State private var showCreate = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("Schedules")

                Text("Schedules define recurring focus windows. During a schedule window the app reminds you to start a session. Enable or disable any schedule without deleting it.")
                    .font(.subheadline)
                    .foregroundStyle(PaperColors.inkSecondary)

                ForEach($state.schedules) { $schedule in
                    scheduleCard(schedule: $schedule)
                }

                Button("Add Schedule") { showCreate = true }
                    .buttonStyle(PaperSecondaryButtonStyle())
                    .frame(maxWidth: .infinity)
            }
            .padding(20)
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
        .sheet(isPresented: $showCreate) {
            CreateScheduleSheet { newSchedule in
                state.add(newSchedule)
                showCreate = false
            }
        }
    }

    private func scheduleCard(schedule: Binding<PaperSchedule>) -> some View {
        let s = schedule.wrappedValue
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        if s.isStarter {
                            Text("STARTER")
                                .font(.system(size: 9, weight: .semibold))
                                .foregroundStyle(PaperColors.accentRocket)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(PaperColors.accentRocket.opacity(0.12))
                                .clipShape(RoundedRectangle(cornerRadius: 4))
                        }
                        Text(s.name)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    Text("\(s.startLabel) – \(s.endLabel)  ·  \(s.dayLabels)")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                Spacer()
                Toggle("", isOn: schedule.isEnabled)
                    .labelsHidden()
                    .tint(PaperColors.accentRocket)
                    .onChange(of: schedule.wrappedValue.isEnabled) { _, _ in
                        state.toggle(id: s.id)
                    }
            }
            if !s.isStarter {
                Button("Delete") { state.delete(id: s.id) }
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

// MARK: - Create Schedule Sheet
struct CreateScheduleSheet: View {
    @State private var name = ""
    @State private var startHour = 9
    @State private var startMinute = 0
    @State private var endHour = 10
    @State private var endMinute = 0
    @State private var selectedDays: Set<Int> = [1,2,3,4,5]
    var onCreate: (PaperSchedule) -> Void

    private let dayNames = ["Su","Mo","Tu","We","Th","Fr","Sa"]

    var body: some View {
        NavigationStack {
            Form {
                Section("Name") {
                    TextField("Schedule name", text: $name)
                }
                Section("Time Window") {
                    HStack {
                        Text("Start")
                        Spacer()
                        Picker("Start Hour", selection: $startHour) {
                            ForEach(0..<24, id: \.self) { h in Text(String(format: "%02d", h)).tag(h) }
                        }.labelsHidden().frame(width: 60)
                        Text(":")
                        Picker("Start Min", selection: $startMinute) {
                            ForEach([0,15,30,45], id: \.self) { m in Text(String(format: "%02d", m)).tag(m) }
                        }.labelsHidden().frame(width: 60)
                    }
                    HStack {
                        Text("End")
                        Spacer()
                        Picker("End Hour", selection: $endHour) {
                            ForEach(0..<24, id: \.self) { h in Text(String(format: "%02d", h)).tag(h) }
                        }.labelsHidden().frame(width: 60)
                        Text(":")
                        Picker("End Min", selection: $endMinute) {
                            ForEach([0,15,30,45], id: \.self) { m in Text(String(format: "%02d", m)).tag(m) }
                        }.labelsHidden().frame(width: 60)
                    }
                }
                Section("Repeat") {
                    HStack {
                        ForEach(0..<7, id: \.self) { d in
                            Button(dayNames[d]) {
                                if selectedDays.contains(d) { selectedDays.remove(d) }
                                else { selectedDays.insert(d) }
                            }
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(selectedDays.contains(d) ? PaperColors.paperSheet : PaperColors.inkSecondary)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 4)
                            .background(selectedDays.contains(d) ? PaperColors.accentRocket : PaperColors.paperFold)
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                        }
                    }
                }
            }
            .navigationTitle("New Schedule")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onCreate(PaperSchedule(id: UUID(), name: "", startHour: 0, startMinute: 0, endHour: 0, endMinute: 0, days: [], isEnabled: false, isStarter: false)) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        guard !name.isEmpty else { return }
                        let s = PaperSchedule(
                            id: UUID(), name: name,
                            startHour: startHour, startMinute: startMinute,
                            endHour: endHour, endMinute: endMinute,
                            days: selectedDays, isEnabled: true, isStarter: false
                        )
                        onCreate(s)
                    }
                    .disabled(name.isEmpty)
                }
            }
        }
    }
}

#Preview {
    SchedulesView()
}
