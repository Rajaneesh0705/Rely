import SwiftUI

// MARK: - Focus Mode Enum
enum FocusModeOption: String, CaseIterable, Identifiable {
    case timer = "Timer"
    case stopwatch = "Stopwatch"
    case pomodoro = "Pomodoro"
    var id: String { rawValue }
}

// MARK: - Focus Session State (local, in-memory)
class FocusSessionState: ObservableObject {
    @Published var isRunning = false
    @Published var isPaused = false
    @Published var elapsed: TimeInterval = 0
    @Published var mode: FocusModeOption = .timer
    // Timer / Pomodoro config
    @Published var timerDuration: TimeInterval = 25 * 60
    @Published var breakDuration: TimeInterval = 5 * 60
    @Published var maxBreaks: Int = 2
    @Published var breaksUsed: Int = 0
    @Published var isOnBreak = false
    @Published var pomodoroInterval: TimeInterval = 25 * 60
    @Published var pomodoroIntervalsCompleted = 0
    @Published var sessionLabel: String = ""

    private var timer: Timer?
    private var startDate: Date?

    var remainingTimerTime: TimeInterval {
        max(0, timerDuration - elapsed)
    }

    var remainingBreak: TimeInterval {
        max(0, breakDuration - (elapsed - breakStartElapsed))
    }
    private var breakStartElapsed: TimeInterval = 0

    func start() {
        guard !isRunning else { return }
        isRunning = true
        isPaused = false
        elapsed = 0
        breaksUsed = 0
        isOnBreak = false
        pomodoroIntervalsCompleted = 0
        startDate = Date()
        startTicking()
    }

    func pause() {
        guard isRunning && !isPaused else { return }
        isPaused = true
        timer?.invalidate()
        timer = nil
    }

    func resume() {
        guard isRunning && isPaused else { return }
        isPaused = false
        startTicking()
    }

    func takeBreak() {
        guard isRunning && !isOnBreak && breaksUsed < maxBreaks else { return }
        isOnBreak = true
        breakStartElapsed = elapsed
        breaksUsed += 1
    }

    func endBreak() {
        isOnBreak = false
    }

    func finish() {
        isRunning = false
        isPaused = false
        timer?.invalidate()
        timer = nil
    }

    func abandon() {
        finish()
        elapsed = 0
        breaksUsed = 0
        isOnBreak = false
        pomodoroIntervalsCompleted = 0
    }

    private func startTicking() {
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            guard let self = self else { return }
            self.elapsed += 1
            self.checkAutoAdvance()
        }
    }

    private func checkAutoAdvance() {
        switch mode {
        case .timer:
            if elapsed >= timerDuration { finish() }
        case .pomodoro:
            if !isOnBreak && elapsed.truncatingRemainder(dividingBy: pomodoroInterval) == 0 {
                pomodoroIntervalsCompleted += 1
                if breaksUsed < maxBreaks { takeBreak() }
            }
            if isOnBreak && elapsed - breakStartElapsed >= breakDuration { endBreak() }
        case .stopwatch:
            break // runs until user finishes
        }
    }
}

// MARK: - Focus Tab Screen
struct FocusView: View {
    @StateObject private var session = FocusSessionState()
    @State private var showConfig = true
    @State private var showAbandonAlert = false

    var body: some View {
        Group {
            if session.isRunning {
                activeSessionView
            } else {
                configView
            }
        }
        .background(PaperColors.paperCanvas.ignoresSafeArea())
        .alert("Abandon Session?", isPresented: $showAbandonAlert) {
            Button("Abandon", role: .destructive) { session.abandon() }
            Button("Keep Going", role: .cancel) { }
        } message: {
            Text("Your progress for this session will not count toward your streak.")
        }
    }

    // MARK: Config View
    private var configView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                sectionHeader("Focus Session")

                // Mode Picker
                VStack(alignment: .leading, spacing: 8) {
                    Text("Mode")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    Picker("Mode", selection: $session.mode) {
                        ForEach(FocusModeOption.allCases) { m in
                            Text(m.rawValue).tag(m)
                        }
                    }
                    .pickerStyle(.segmented)
                }
                .paperCard()

                // Duration Settings
                VStack(alignment: .leading, spacing: 12) {
                    if session.mode == .timer || session.mode == .pomodoro {
                        durationRow(
                            label: session.mode == .pomodoro ? "Focus Interval" : "Focus Duration",
                            value: $session.timerDuration,
                            options: [15*60, 20*60, 25*60, 30*60, 45*60, 60*60]
                        )
                    }
                    if session.mode == .pomodoro || session.mode == .timer {
                        durationRow(
                            label: "Break Duration",
                            value: $session.breakDuration,
                            options: [5*60, 10*60, 15*60]
                        )
                        Stepper("Max Breaks: \(session.maxBreaks)", value: $session.maxBreaks, in: 0...8)
                            .font(.subheadline)
                            .foregroundStyle(PaperColors.inkPrimary)
                    }
                    if session.mode == .stopwatch {
                        Text("Stopwatch runs until you finish or abandon.")
                            .font(.subheadline)
                            .foregroundStyle(PaperColors.inkSecondary)
                    }
                }
                .paperCard()

                // Session label (optional)
                VStack(alignment: .leading, spacing: 8) {
                    Text("Session Label (optional)")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(PaperColors.inkSecondary)
                    TextField("e.g. Deep Work, Study", text: $session.sessionLabel)
                        .textFieldStyle(.roundedBorder)
                }
                .paperCard()

                // App Blocking Notice
                VStack(alignment: .leading, spacing: 6) {
                    Text("App Limits & Blocking")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(PaperColors.inkPrimary)
                    Text("On iOS, full per-app blocking requires the Family Controls entitlement from Apple (available to commercial apps in App Review). PaperFlight honours the focus intent locally: the timer runs and your streak is recorded. Configure per-app limits in the Limits tab.")
                        .font(.caption)
                        .foregroundStyle(PaperColors.inkSecondary)
                }
                .paperCard()

                Button("Start Session") {
                    session.start()
                }
                .buttonStyle(PaperPrimaryButtonStyle())
                .padding(.top, 4)
            }
            .padding(20)
        }
    }

    // MARK: Active Session View
    private var activeSessionView: some View {
        VStack(spacing: 24) {
            Spacer()

            if session.isOnBreak {
                breakBanner
            } else {
                focusRing
            }

            // Break controls
            if !session.isOnBreak {
                HStack(spacing: 16) {
                    if session.breaksUsed < session.maxBreaks && session.mode != .stopwatch {
                        Button("Take a Break") { session.takeBreak() }
                            .buttonStyle(PaperSecondaryButtonStyle())
                    } else if session.maxBreaks > 0 {
                        Text("No breaks remaining")
                            .font(.caption)
                            .foregroundStyle(PaperColors.inkSecondary)
                    }
                }
            } else {
                Button("End Break — Back to Focus") { session.endBreak() }
                    .buttonStyle(PaperPrimaryButtonStyle())
            }

            // Pause / resume
            if !session.isOnBreak {
                HStack(spacing: 16) {
                    if session.isPaused {
                        Button("Resume") { session.resume() }
                            .buttonStyle(PaperPrimaryButtonStyle())
                    } else {
                        Button("Pause") { session.pause() }
                            .buttonStyle(PaperSecondaryButtonStyle())
                    }
                }
            }

            HStack(spacing: 20) {
                Button("Finish Session") { session.finish() }
                    .foregroundStyle(PaperColors.accentRocket)
                    .font(.subheadline.weight(.semibold))
                Button("Abandon") { showAbandonAlert = true }
                    .foregroundStyle(PaperColors.inkSecondary)
                    .font(.subheadline)
            }

            Spacer()
        }
        .frame(maxWidth: .infinity)
        .padding(24)
    }

    private var focusRing: some View {
        VStack(spacing: 12) {
            Text(session.isPaused ? "PAUSED" : (session.isOnBreak ? "BREAK" : "FOCUS"))
                .font(.caption.weight(.semibold))
                .foregroundStyle(PaperColors.accentRocket)

            Text(timeString(session.mode == .stopwatch ? session.elapsed : session.remainingTimerTime))
                .font(.system(size: 64, weight: .thin, design: .monospaced))
                .foregroundStyle(PaperColors.inkPrimary)

            if session.mode == .pomodoro {
                Text("Interval \(session.pomodoroIntervalsCompleted + 1)")
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }

            if session.maxBreaks > 0 {
                Text("Breaks: \(session.maxBreaks - session.breaksUsed) remaining")
                    .font(.caption)
                    .foregroundStyle(PaperColors.inkSecondary)
            }

            if !session.sessionLabel.isEmpty {
                Text(session.sessionLabel)
                    .font(.subheadline)
                    .foregroundStyle(PaperColors.inkSecondary)
            }
        }
        .padding(32)
        .background(
            RoundedRectangle(cornerRadius: 24)
                .fill(PaperColors.paperSheet)
                .shadow(color: .black.opacity(0.06), radius: 12, x: 0, y: 4)
        )
    }

    private var breakBanner: some View {
        VStack(spacing: 10) {
            Text("BREAK")
                .font(.caption.weight(.semibold))
                .foregroundStyle(PaperColors.accentRocket)
            Text(timeString(session.remainingBreak))
                .font(.system(size: 56, weight: .thin, design: .monospaced))
                .foregroundStyle(PaperColors.inkPrimary)
            Text("Break \(session.breaksUsed) of \(session.maxBreaks)")
                .font(.caption)
                .foregroundStyle(PaperColors.inkSecondary)
        }
        .padding(32)
        .background(
            RoundedRectangle(cornerRadius: 24)
                .fill(PaperColors.paperFold)
                .shadow(color: .black.opacity(0.06), radius: 12, x: 0, y: 4)
        )
    }

    // MARK: Helpers
    private func durationRow(label: String, value: Binding<TimeInterval>, options: [TimeInterval]) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(.caption.weight(.semibold))
                .foregroundStyle(PaperColors.inkSecondary)
            Picker(label, selection: value) {
                ForEach(options, id: \.self) { opt in
                    Text(shortDuration(opt)).tag(opt)
                }
            }
            .pickerStyle(.menu)
            .tint(PaperColors.accentRocket)
        }
    }

    private func shortDuration(_ t: TimeInterval) -> String {
        let m = Int(t) / 60
        return m >= 60 ? "\(m/60)h" : "\(m)m"
    }

    private func timeString(_ t: TimeInterval) -> String {
        let total = max(0, Int(t))
        let h = total / 3600
        let m = (total % 3600) / 60
        let s = total % 60
        if h > 0 { return String(format: "%d:%02d:%02d", h, m, s) }
        return String(format: "%02d:%02d", m, s)
    }

    private func sectionHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(.title2, design: .serif, weight: .semibold))
            .foregroundStyle(PaperColors.inkPrimary)
    }
}

// MARK: - Button Styles
struct PaperPrimaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(PaperColors.paperSheet)
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .background(PaperColors.accentRocket.opacity(configuration.isPressed ? 0.8 : 1))
            .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}

struct PaperSecondaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.medium))
            .foregroundStyle(PaperColors.accentRocket)
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .background(PaperColors.paperFold.opacity(configuration.isPressed ? 0.6 : 1))
            .clipShape(RoundedRectangle(cornerRadius: 10))
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(PaperColors.accentRocket.opacity(0.5), lineWidth: 1)
            )
    }
}

// MARK: - Paper Card View Modifier
struct PaperCardModifier: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(16)
            .background(PaperColors.paperSheet)
            .clipShape(RoundedRectangle(cornerRadius: 14))
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(PaperColors.hairlineBorder, lineWidth: 1)
            )
    }
}

extension View {
    func paperCard() -> some View {
        modifier(PaperCardModifier())
    }
}

#Preview {
    FocusView()
}
