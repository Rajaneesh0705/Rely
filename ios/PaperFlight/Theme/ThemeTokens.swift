import SwiftUI

enum PaperColors {
    static let paperCanvas = Color(light: Color(hex: 0xF7F3EA), dark: Color(hex: 0x171513))
    static let paperSheet = Color(light: Color(hex: 0xFFFDF8), dark: Color(hex: 0x211E1B))
    static let paperFold = Color(light: Color(hex: 0xEDE6D6), dark: Color(hex: 0x2B2723))
    static let inkPrimary = Color(light: Color(hex: 0x1E1B18), dark: Color(hex: 0xF2ECE1))
    static let inkSecondary = Color(light: Color(hex: 0x5C554C), dark: Color(hex: 0xB8AFA2))
    static let hairlineBorder = Color(light: Color(hex: 0xDDD4C2), dark: Color(hex: 0x35302A))
    static let accentRocket = Color(light: Color(hex: 0xC4573A), dark: Color(hex: 0xE07356))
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
