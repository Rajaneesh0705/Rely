import SwiftUI

enum RelyColors {
    static let canvas = Color(light: Color(hex: 0xE6F8FF), dark: Color(hex: 0x0B2A3D))
    static let surface = Color(light: Color(hex: 0xFFFFFF), dark: Color(hex: 0x104E6F))
    static let surfaceFold = Color(light: Color(hex: 0xD6F1FC), dark: Color(hex: 0x0E3E59))
    static let inkPrimary = Color(light: Color(hex: 0x0B2A3D), dark: Color(hex: 0xE6F8FF))
    static let inkSecondary = Color(light: Color(hex: 0x104E6F), dark: Color(hex: 0xA9E4F7).opacity(0.85))
    static let hairlineBorder = Color(light: Color(hex: 0x1E7EA0).opacity(0.25), dark: Color(hex: 0x1E7EA0).opacity(0.40))
    static let accentRocket = Color(light: Color(hex: 0x1E7EA0), dark: Color(hex: 0x4DB6D6))
    static let accentPressed = Color(light: Color(hex: 0x104E6F), dark: Color(hex: 0x1E7EA0))
    static let highlight = Color(hex: 0xA9E4F7)
    static let success = Color(light: Color(hex: 0x0FA3A8), dark: Color(hex: 0x2ED4C7))
    static let streak = Color(light: Color(hex: 0xA66B2E), dark: Color(hex: 0xD1A450))
    static let streakLight = Color(hex: 0xF2D7A4)
    static let warning = Color(light: Color(hex: 0xC94D38), dark: Color(hex: 0xFF806A))
    static let danger = Color(light: Color(hex: 0xA52E36), dark: Color(hex: 0xE25454))
    static let insights = Color(light: Color(hex: 0x7038A5), dark: Color(hex: 0xA56DE2))
    static let insightsLight = Color(hex: 0xD6B6F5)
}

private extension Color {
    init(hex: UInt32) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b)
    }

    init(light: Color, dark: Color) {
        self.init(UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(dark) : UIColor(light)
        })
    }
}
