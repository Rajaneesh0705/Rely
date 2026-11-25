import SwiftUI

enum PaperThemeMode: String, CaseIterable, Identifiable {
    case system = "System"
    case light = "Light"
    case dark = "Dark"

    var id: String { rawValue }

    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

@main
struct PaperFlightApp: App {
    @AppStorage("paperflight_theme_mode") private var storedTheme: String = PaperThemeMode.system.rawValue

    var body: some Scene {
        WindowGroup {
            let mode = PaperThemeMode(rawValue: storedTheme) ?? .system
            HomeView(selectedTheme: Binding(
                get: { PaperThemeMode(rawValue: storedTheme) ?? .system },
                set: { storedTheme = $0.rawValue }
            ))
            .preferredColorScheme(mode.colorScheme)
        }
    }
}
