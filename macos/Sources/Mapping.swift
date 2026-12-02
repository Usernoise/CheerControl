import Foundation

enum Part: String, CaseIterable, Identifiable, Codable {
    case wheelUp, wheelDown, shutter, back, pad, minus, plus
    var id: Self { self }
    var name: String {
        switch self {
        case .wheelUp: return "Колесо вверх"
        case .wheelDown: return "Колесо вниз"
        case .shutter: return "Верхняя кнопка"
        case .back: return "Return / Home"
        case .pad: return "Нажатие на тачпад"
        case .minus: return "Громкость −"
        case .plus: return "Громкость +"
        }
    }
    var icon: String {
        switch self {
        case .wheelUp: return "arrow.up"
        case .wheelDown: return "arrow.down"
        case .shutter: return "camera"
        case .back: return "arrow.uturn.backward"
        case .pad: return "rectangle.and.hand.point.up.left"
        case .minus: return "speaker.minus"
        case .plus: return "speaker.wave.2"
        }
    }
    var suggested: RemoteAction {
        switch self {
        case .wheelUp: return .previous
        case .wheelDown: return .next
        case .shutter, .pad: return .click
        case .back: return .back
        case .minus: return .volumeDown
        case .plus: return .volumeUp
        }
    }
}

enum RemoteAction: String, CaseIterable, Codable {
    case next, previous, scrollDown, scrollUp, click, doubleClick, back, forward, playPause, volumeDown, volumeUp, mute, ignore
    var title: String {
        switch self {
        case .next: return "Следующий ролик (↓)"
        case .previous: return "Предыдущий ролик (↑)"
        case .scrollDown: return "Прокрутить вниз"
        case .scrollUp: return "Прокрутить вверх"
        case .click: return "Клик"
        case .doubleClick: return "Двойной клик"
        case .back: return "Назад (⌘[)"
        case .forward: return "Вперёд (⌘])"
        case .playPause: return "Воспроизведение / пауза"
        case .volumeDown: return "Громкость −"
        case .volumeUp: return "Громкость +"
        case .mute: return "Включить / выключить звук"
        case .ignore: return "Без действия"
        }
    }
}

struct RemoteInput: Hashable, Codable {
    let channel: String
    let signal: String
}

struct Assignment: Codable, Equatable {
    let input: RemoteInput
    let action: RemoteAction
}

struct Configuration: Codable {
    static let all = "*"
    var enabled = false
    var profile = all
    var apps: [String:String] = [:]
    var assignments: [String:[String:Assignment]] = [:]

    func effective(_ app: String) -> [String:Assignment] {
        let local = assignments[app] ?? [:]
        guard app != Self.all else { return local }
        let inputs = Set(local.values.map(\.input))
        let inherited = (assignments[Self.all] ?? [:]).filter { local[$0.key] == nil && !inputs.contains($0.value.input) }
        return inherited.merging(local) { _, selected in selected }
    }

    mutating func save(_ binding: Assignment, part: Part) {
        var local = assignments[profile] ?? [:]
        local = local.filter { $0.value.input != binding.input }
        local[part.rawValue] = binding
        assignments[profile] = local
    }
}

// One decoder per HID interface. Mouse movement alone never triggers an assignment.
struct Decoder {
    private var held = Set<UInt64>()
    private var pressing = false
    private var dx = 0.0, dy = 0.0, peakX = 0.0, peakY = 0.0
    private var absolute: [UInt32:Double] = [:]
    private var scrolled = false

    mutating func read(page: UInt32, usage: UInt32, value: Int, relative: Bool, minimum: Int, maximum: Int) -> String? {
        if (page == 1 && usage == 0x38) || (page == 0x0c && usage == 0x238) {
            guard value != 0 else { return nil }
            if pressing { scrolled = true }
            if page == 1 { return value > 0 ? "wheel.up" : "wheel.down" }
            return value > 0 ? "wheel.right" : "wheel.left"
        }
        if page == 1 && (usage == 0x30 || usage == 0x31) {
            var delta = Double(value)
            if !relative {
                let previous = absolute.updateValue(delta, forKey: usage)
                guard let previous, maximum > minimum else { return nil }
                delta = (delta - previous) * 1000 / (Double(maximum) - Double(minimum))
            }
            if pressing {
                if usage == 0x30 { dx += delta } else { dy += delta }
                if dx*dx + dy*dy > peakX*peakX + peakY*peakY { peakX = dx; peakY = dy }
            }
            return nil
        }
        if (page == 9 && usage == 1) || (page == 0x0d && usage == 0x42) {
            if value != 0 {
                if !pressing {
                    if page == 0x0d { absolute.removeAll() }
                    pressing = true; dx = 0; dy = 0; peakX = 0; peakY = 0; scrolled = false
                }
                return nil
            }
            guard pressing else { return nil }
            pressing = false
            guard !scrolled else { return nil }
            if max(abs(peakX),abs(peakY)) < 4 { return "primary.click" }
            if abs(peakY) >= abs(peakX) { return peakY > 0 ? "drag.down" : "drag.up" }
            return peakX > 0 ? "drag.right" : "drag.left"
        }
        // Only remote controls, navigation keys and standard consumer buttons are eligible.
        let navigation: Set<UInt32> = [0x28,0x29,0x2a,0x2c,0x4a,0x4b,0x4d,0x4e,0x4f,0x50,0x51,0x52,0x7f,0x80,0x81]
        guard (page == 9 && (2...32).contains(usage)) || (page == 0x0c && usage > 0) ||
              (page == 7 && navigation.contains(usage)) || (page == 1 && (0x90...0x93).contains(usage)) else { return nil }
        let key = UInt64(page) << 32 | UInt64(usage)
        if value == 0 { held.remove(key); return nil }
        return held.insert(key).inserted ? "hid.\(page).\(usage)" : nil
    }
}
