import AppKit
import ApplicationServices
import IOKit.hid
import IOKit.hidsystem
import SwiftUI

private struct Interface {
    let device: IOHIDDevice
    let channel: String
}

final class RemoteController: ObservableObject {
    @Published private(set) var config: Configuration
    @Published private(set) var online = false
    @Published private(set) var canRead = false
    @Published private(set) var canPost = false
    @Published private(set) var learning: Part?
    @Published private(set) var received: RemoteInput?
    @Published private(set) var feedback = ""
    @Published private(set) var journal: [String] = []
    @Published private(set) var hardwareError = ""

    private let settings = UserDefaults.standard
    private var devices: [UInt64:Interface] = [:]
    private var opened = Set<UInt64>()
    private var decoders: [UInt64:Decoder] = [:]
    private var lastStep: [RemoteInput:TimeInterval] = [:]
    private var timer: Timer?
    private var deadline: TimeInterval = 0
    private var sessionActive = true
    private var front = ""
    private let workspace = NSWorkspace.shared

    init() {
        config = UserDefaults.standard.data(forKey:"remote.settings").flatMap { try? JSONDecoder().decode(Configuration.self,from:$0) } ?? Configuration()
        let center = workspace.notificationCenter
        center.addObserver(self,selector:#selector(changedApp),name:NSWorkspace.didActivateApplicationNotification,object:nil)
        for event in [NSWorkspace.willSleepNotification,NSWorkspace.sessionDidResignActiveNotification] {
            center.addObserver(self,selector:#selector(suspend),name:event,object:nil)
        }
        for event in [NSWorkspace.didWakeNotification,NSWorkspace.sessionDidBecomeActiveNotification] {
            center.addObserver(self,selector:#selector(resume),name:event,object:nil)
        }
        NotificationCenter.default.addObserver(self,selector:#selector(suspend),name:NSApplication.willTerminateNotification,object:nil)
        poll()
        let t = Timer(timeInterval:1,repeats:true) { [weak self] _ in self?.poll() }
        RunLoop.main.add(t,forMode:.common)
        timer = t
    }

    deinit {
        timer?.invalidate()
        for id in opened { close(id) }
    }

    var profileName: String { config.profile == Configuration.all ? "Все приложения" : config.apps[config.profile] ?? config.profile }
    func binding(_ part: Part) -> Assignment? { config.effective(config.profile)[part.rawValue] }
    private func persist() {
        if let data = try? JSONEncoder().encode(config) { settings.set(data,forKey:"remote.settings") }
        reconcile()
    }
    func enabled(_ on: Bool) { config.enabled = on; persist() }
    func profile(_ id: String) { cancel(); config.profile = id; persist() }
    func chooseApplication() {
        let picker = NSOpenPanel()
        picker.canChooseFiles = true; picker.canChooseDirectories = false; picker.allowsMultipleSelection = false
        picker.allowedContentTypes = [.applicationBundle]; picker.directoryURL = URL(fileURLWithPath:"/Applications")
        picker.prompt = "Выбрать"; picker.message = "В какой программе использовать эти назначения?"
        guard picker.runModal() == .OK, let url = picker.url, let id = Bundle(url:url)?.bundleIdentifier else { return }
        config.apps[id] = FileManager.default.displayName(atPath:url.path).replacingOccurrences(of:".app",with:"")
        profile(id)
    }
    func save(_ input: RemoteInput, part: Part, action: RemoteAction) {
        config.save(Assignment(input:input,action:action),part:part)
        cancel(); persist()
    }
    func remove(_ part: Part) { config.assignments[config.profile]?[part.rawValue] = nil; cancel(); persist() }
    func learn(_ part: Part) {
        received = nil
        guard online else { feedback = "Подключи CheerPlay в настройках Bluetooth."; return }
        guard canRead else { feedback = "Для обучения нужен доступ к мониторингу ввода."; return }
        learning = part; deadline = ProcessInfo.processInfo.systemUptime + 12
        feedback = "Нажми нужную кнопку на CheerPlay или поверни колесо на один щелчок."
        decoders.removeAll(); reconcile()
    }
    func cancel() { learning = nil; received = nil; feedback = ""; reconcile() }
    func requestRead() {
        if !IOHIDRequestAccess(kIOHIDRequestTypeListenEvent) { openPrivacy("Privacy_ListenEvent") }
    }
    func requestPost() {
        if !CGRequestPostEventAccess() { openPrivacy("Privacy_Accessibility") }
    }
    private func openPrivacy(_ pane: String) {
        if let url = URL(string:"x-apple.systempreferences:com.apple.preference.security?"+pane) { workspace.open(url) }
    }
    private func log(_ text: String) {
        journal.insert(text,at:0)
        if journal.count > 20 { journal.removeLast() }
    }

    @objc private func changedApp(_ note: Notification) { reconcile() }
    @objc private func suspend(_ note: Notification) { sessionActive = false; cancel() }
    @objc private func resume(_ note: Notification) { sessionActive = true; poll() }
    private func poll() {
        let read = IOHIDCheckAccess(kIOHIDRequestTypeListenEvent) == kIOHIDAccessTypeGranted
        let post = CGPreflightPostEventAccess()
        if read != canRead { canRead = read }
        if post != canPost { canPost = post }
        discover()
        if learning != nil && (!online || !canRead || ProcessInfo.processInfo.systemUptime >= deadline) {
            learning = nil
            feedback = online ? "Сигнал не получен. Проверь режим пульта или попробуй другую кнопку." : "Пульт отключён."
        }
        reconcile()
    }

    private func discover() {
        var iterator: io_iterator_t = 0
        guard IOServiceGetMatchingServices(kIOMainPortDefault,IOServiceMatching("IOHIDDevice"),&iterator) == KERN_SUCCESS else { return }
        defer { IOObjectRelease(iterator) }
        var present = Set<UInt64>()
        while true {
            let service = IOIteratorNext(iterator)
            if service == 0 { break }
            defer { IOObjectRelease(service) }
            func property(_ key: String) -> Any? { IORegistryEntryCreateCFProperty(service,key as CFString,kCFAllocatorDefault,0)?.takeRetainedValue() }
            guard let name = property(kIOHIDProductKey) as? String,
                  name.lowercased().filter({ $0.isLetter || $0.isNumber }).contains("cheerplay"),
                  (property("Built-In") as? Bool) != true else { continue }
            var id: UInt64 = 0
            guard IORegistryEntryGetRegistryEntryID(service,&id) == KERN_SUCCESS else { continue }
            present.insert(id)
            if devices[id] == nil, let device = IOHIDDeviceCreate(kCFAllocatorDefault,service) {
                let identity = [kIOHIDVendorIDKey,kIOHIDProductIDKey,kIOHIDPrimaryUsagePageKey,kIOHIDPrimaryUsageKey].map {
                    (IOHIDDeviceGetProperty(device,$0 as CFString) as? NSNumber)?.stringValue ?? "-"
                }.joined(separator:":")
                devices[id] = Interface(device:device,channel:identity)
            }
        }
        for id in Array(devices.keys) where !present.contains(id) { close(id); devices.removeValue(forKey:id) }
        if online != !devices.isEmpty { online = !devices.isEmpty }
    }

    private func reconcile() {
        let app = workspace.frontmostApplication?.bundleIdentifier ?? ""
        if app != front { front = app; lastStep.removeAll(); decoders.removeAll() }
        let own = app == Bundle.main.bundleIdentifier
        if learning != nil && !own { learning = nil; feedback = "Обучение остановлено: окно неактивно." }
        let training = learning != nil && own
        let target = !own && !app.isEmpty && !["com.apple.loginwindow","com.apple.SecurityAgent"].contains(app)
        let channels = Set(config.effective(app).values.map { $0.input.channel })
        let wanted = Set(devices.filter { sessionActive && canRead && (training || (config.enabled && canPost && target && channels.contains($0.value.channel))) }.keys)
        for id in opened.subtracting(wanted) { close(id) }
        var failed = false
        for id in wanted.subtracting(opened) {
            guard let device = devices[id]?.device else { continue }
            guard IOHIDDeviceOpen(device,IOOptionBits(kIOHIDOptionsTypeSeizeDevice)) == kIOReturnSuccess else { failed = true; continue }
            IOHIDDeviceRegisterInputValueCallback(device,{ context,result,_,value in
                guard result == kIOReturnSuccess, let context else { return }
                Unmanaged<RemoteController>.fromOpaque(context).takeUnretainedValue().handle(value)
            },Unmanaged.passUnretained(self).toOpaque())
            opened.insert(id)
            IOHIDDeviceScheduleWithRunLoop(device,CFRunLoopGetMain(),CFRunLoopMode.commonModes.rawValue)
        }
        let text = failed ? "macOS не дала доступ к одному из интерфейсов CheerPlay. Проверь разрешения и перезапусти приложение." : ""
        if text != hardwareError { hardwareError = text }
    }
    private func close(_ id: UInt64) {
        guard opened.remove(id) != nil, let device = devices[id]?.device else { return }
        IOHIDDeviceUnscheduleFromRunLoop(device,CFRunLoopGetMain(),CFRunLoopMode.commonModes.rawValue)
        IOHIDDeviceRegisterInputValueCallback(device,nil,nil)
        IOHIDDeviceClose(device,IOOptionBits(kIOHIDOptionsTypeSeizeDevice))
        decoders[id] = nil
    }
    private func handle(_ value: IOHIDValue) {
        let element = IOHIDValueGetElement(value)
        var id: UInt64 = 0
        guard IOHIDValueGetLength(value) <= MemoryLayout<Int>.size,
              IORegistryEntryGetRegistryEntryID(IOHIDDeviceGetService(IOHIDElementGetDevice(element)),&id) == KERN_SUCCESS,
              opened.contains(id), let channel = devices[id]?.channel else { return }
        guard let signal = decoders[id,default:Decoder()].read(page:IOHIDElementGetUsagePage(element),
                usage:IOHIDElementGetUsage(element),value:IOHIDValueGetIntegerValue(value),
                relative:IOHIDElementIsRelative(element),minimum:IOHIDElementGetLogicalMin(element),maximum:IOHIDElementGetLogicalMax(element)) else { return }
        let input = RemoteInput(channel:channel,signal:signal)
        guard sessionActive, let target = workspace.frontmostApplication, target.bundleIdentifier == front else { return }
        if learning != nil && front == Bundle.main.bundleIdentifier {
            received = input; learning = nil; feedback = "Получен сигнал: "+signal; log(feedback)
            DispatchQueue.main.async { self.reconcile() }
            return
        }
        guard config.enabled, canPost, front != Bundle.main.bundleIdentifier else { return }
        guard let binding = config.effective(front).values.first(where:{ $0.input == input }) else {
            log("\(target.localizedName ?? front) · \(signal) → не назначено")
            return
        }
        if signal.hasPrefix("wheel.") {
            let now = ProcessInfo.processInfo.systemUptime
            if let last = lastStep[input], now-last < 0.15 { return }
            lastStep[input] = now
        }
        if Output.send(binding.action,to:target.processIdentifier) { log("\(target.localizedName ?? front) · \(signal) → \(binding.action.title)") }
        else { log("Не удалось отправить: "+binding.action.title) }
    }
}
