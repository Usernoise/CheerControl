import AppKit
import CoreGraphics

enum Output {
    static func send(_ action: RemoteAction,to pid: pid_t) -> Bool {
        let source = CGEventSource(stateID:.privateState)
        func key(_ code: CGKeyCode,_ flags: CGEventFlags = []) -> Bool {
            guard let down=CGEvent(keyboardEventSource:source,virtualKey:code,keyDown:true),
                  let up=CGEvent(keyboardEventSource:source,virtualKey:code,keyDown:false) else { return false }
            down.flags=flags; up.flags=flags
            down.postToPid(pid); up.postToPid(pid); return true
        }
        switch action {
        case .ignore: return true
        case .next: return key(125)
        case .previous: return key(126)
        case .back: return key(33,.maskCommand)
        case .forward: return key(30,.maskCommand)
        case .volumeUp,.volumeDown,.mute,.playPause:
            let code: Int = [.volumeUp:0,.volumeDown:1,.mute:7,.playPause:16][action]!
            for state in [0xA,0xB] {
                guard let e = NSEvent.otherEvent(with:.systemDefined,location:.zero,modifierFlags:NSEvent.ModifierFlags(rawValue:UInt(state<<8)),
                    timestamp:ProcessInfo.processInfo.systemUptime,windowNumber:0,context:nil,subtype:8,data1:(code<<16)|(state<<8),data2:-1)?.cgEvent else { return false }
                e.post(tap:.cghidEventTap)
            }
            return true
        case .scrollUp,.scrollDown,.click,.doubleClick:
            guard let windows = CGWindowListCopyWindowInfo([.optionOnScreenOnly,.excludeDesktopElements],kCGNullWindowID) as? [[String:Any]],
                  let frame = windows.lazy.compactMap({ win -> CGRect? in
                      guard win[kCGWindowOwnerPID as String] as? pid_t == pid, win[kCGWindowLayer as String] as? Int == 0,
                            let bounds=win[kCGWindowBounds as String] as? NSDictionary,
                            let rect=CGRect(dictionaryRepresentation:bounds), rect.width>40,rect.height>40 else { return nil }
                      return rect
                  }).first else { return false }
            let cursor = CGEvent(source:nil)?.location
            let point = cursor.flatMap { frame.contains($0) ? $0 : nil } ?? CGPoint(x:frame.midX,y:frame.midY)
            if action == .scrollUp || action == .scrollDown {
                let amount=Int32(min(frame.height*0.7,900)) * (action == .scrollUp ? 1 : -1)
                guard let e=CGEvent(scrollWheelEvent2Source:source,units:.pixel,wheelCount:1,wheel1:amount,wheel2:0,wheel3:0) else { return false }
                e.location=point; e.postToPid(pid); return true
            }
            for count in 1...(action == .doubleClick ? 2 : 1) {
                for type in [CGEventType.leftMouseDown,.leftMouseUp] {
                    guard let e=CGEvent(mouseEventSource:source,mouseType:type,mouseCursorPosition:point,mouseButton:.left) else { return false }
                    e.setIntegerValueField(.mouseEventClickState,value:Int64(count));e.postToPid(pid)
                }
            }
            return true
        }
    }
}
