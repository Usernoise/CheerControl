import ImageIO
import SwiftUI
import AppKit

private let accent = Color(red:0.68,green:0.27,blue:0.08)
private let paper = Color(red:0.96,green:0.96,blue:0.97)

@main
struct CheerControl: App {
    @StateObject private var remote = RemoteController()
    var body: some Scene {
        Window("CheerControl",id:"remote") {
            Home(remote:remote).preferredColorScheme(.light).tint(accent)
        }
        .defaultSize(width:800,height:550)
        .windowResizability(.contentMinSize)
        MenuBarExtra("CheerControl",systemImage:"dot.radiowaves.left.and.right") {
            RemoteMenu(remote:remote)
        }
    }
}

private struct RemoteMenu: View {
    @ObservedObject var remote: RemoteController
    @Environment(\.openWindow) var openWindow
    var body: some View {
        Button("Открыть CheerControl") { openWindow(id:"remote"); NSApp.activate(ignoringOtherApps:true) }
        Button(remote.config.enabled ? "Поставить на паузу" : "Включить переназначение") { remote.enabled(!remote.config.enabled) }
        Divider()
        Button("Завершить CheerControl") { NSApp.terminate(nil) }
    }
}

private struct Home: View {
    @ObservedObject var remote: RemoteController
    @State private var editing: Part?
    @State private var logOpen = false
    @State private var accessOpen = false
    var body: some View {
        VStack(alignment:.leading,spacing:18) {
            HStack {
                VStack(alignment:.leading,spacing:0) {
                    Text("cheerdots").font(.subheadline.weight(.semibold)).foregroundStyle(accent)
                    Text("CheerPlay").font(.system(size:36,weight:.bold)).tracking(-1.4)
                }
                Spacer()
                Button { logOpen.toggle() } label:{ Label("Журнал",systemImage:"list.bullet.rectangle") }
                Toggle("Переназначение",isOn:Binding(get:{remote.config.enabled},set:remote.enabled)).toggleStyle(.switch)
            }
            HStack(alignment:.top,spacing:20) {
                VStack(alignment:.leading,spacing:0) {
                    ProductMap { editing=$0 }.frame(minHeight:242,maxHeight:.infinity)
                    HStack(spacing:8) {
                        Circle().fill(remote.online ? Color.green : Color.secondary).frame(width:7,height:7)
                        Text(remote.online ? "CheerPlay подключён" : "Пульт не подключён").font(.callout.weight(.medium))
                        Spacer()
                        if !remote.online {
                            Button("Bluetooth") { NSWorkspace.shared.open(URL(string:"x-apple.systempreferences:com.apple.BluetoothSettings")!) }
                                .buttonStyle(.link)
                        }
                    }.padding(14).background(.white)
                }.frame(maxWidth:.infinity).clipShape(RoundedRectangle(cornerRadius:17))
                VStack(alignment:.leading,spacing:0) {
                    HStack {
                        Text("Назначения").font(.title2.bold())
                        Spacer()
                        Menu {
                            Button("Все приложения"){remote.profile(Configuration.all)}
                            ForEach(remote.config.apps.keys.sorted(),id:\.self) { id in
                                Button(remote.config.apps[id] ?? id){remote.profile(id)}
                            }
                            Divider()
                            Button("Выбрать приложение…"){remote.chooseApplication()}
                        } label:{Text(remote.profileName).lineLimit(1)}.fixedSize(horizontal:false,vertical:true)
                            .frame(maxWidth:155)
                    }.padding(.bottom,9)
                    ForEach(Part.allCases) { part in
                        Button { editing=part } label:{
                            HStack {
                                Image(systemName:part.icon).foregroundStyle(.secondary).frame(width:23)
                                Text(part.name).fontWeight(.medium)
                                Spacer(minLength:6)
                                if let binding=remote.binding(part) {
                                    Text(binding.action.title).font(.caption).foregroundStyle(.secondary).lineLimit(2)
                                    Image(systemName:"chevron.right").font(.caption2).foregroundStyle(.secondary)
                                } else {Image(systemName:"plus").foregroundStyle(accent)}
                            }.padding(.horizontal,12).frame(minHeight:42).contentShape(Rectangle())
                        }.buttonStyle(.plain)
                        if part != Part.allCases.last { Divider().padding(.leading,40) }
                    }
                }.padding(12).background(.white,in:RoundedRectangle(cornerRadius:17)).frame(maxWidth:.infinity)
            }
            if !remote.hardwareError.isEmpty { Text(remote.hardwareError).font(.callout).foregroundStyle(accent) }
            HStack {
                Image(systemName:"hand.raised").foregroundStyle(.secondary)
                Text(remote.canRead && remote.canPost ? "Разрешения macOS выданы" : "Для управления нужны разрешения macOS").foregroundStyle(.secondary)
                Spacer();Button("Разрешения…"){accessOpen=true}
            }.font(.callout)
        }.padding(22).frame(minWidth:730,minHeight:530).background(paper)
        .sheet(item:$editing,onDismiss:{remote.cancel()}) { part in Editor(remote:remote,part:part) }
        .sheet(isPresented:$accessOpen) { Access(remote:remote) }
        .sheet(isPresented:$logOpen) {
            VStack(alignment:.leading,spacing:15) {
                HStack {Text("Журнал").font(.title2.bold());Spacer();Button("Готово"){logOpen=false}.keyboardShortcut(.defaultAction)}
                ScrollView {
                    VStack(alignment:.leading,spacing:8){
                        if remote.journal.isEmpty {Text("Пока нет событий. Выбери кнопку пульта для обучения.").foregroundStyle(.secondary)}
                        ForEach(Array(remote.journal.enumerated()),id:\.offset) { _,line in Text(line).textSelection(.enabled);Divider() }
                    }.frame(maxWidth:.infinity,alignment:.leading)
                }
            }.padding(22).frame(width:470,height:330)
        }
    }
}

private struct Access: View {
    @ObservedObject var remote: RemoteController
    @Environment(\.dismiss) var dismiss
    var body: some View {
        VStack(alignment:.leading,spacing:14) {
            Text("Разрешения macOS").font(.title2.bold())
            HStack {Text("Мониторинг ввода — для чтения пульта");Spacer();permission(remote.canRead,remote.requestRead)}
            HStack {Text("Универсальный доступ — для действий");Spacer();permission(remote.canPost,remote.requestPost)}
            Text("Если macOS попросит, перезапусти CheerControl после выдачи доступа.").font(.callout).foregroundStyle(.secondary)
            HStack {Spacer();Button("Готово"){dismiss()}.keyboardShortcut(.defaultAction)}
        }.padding(22).frame(width:460)
    }
    @ViewBuilder private func permission(_ granted:Bool,_ request:@escaping ()->Void)->some View {
        if granted {Image(systemName:"checkmark.circle.fill").foregroundStyle(.green).accessibilityLabel("Разрешено")}
        else {Button("Разрешить",action:request)}
    }
}

private struct Editor: View {
    @ObservedObject var remote: RemoteController
    let part:Part
    @State private var action:RemoteAction
    @Environment(\.dismiss) var dismiss
    init(remote:RemoteController,part:Part){
        self.remote=remote;self.part=part
        _action=State(initialValue:remote.binding(part)?.action ?? part.suggested)
    }
    var body: some View {
        let input=remote.received ?? remote.binding(part)?.input
        let enable = !remote.config.enabled && remote.canPost && remote.canRead
        VStack(alignment:.leading,spacing:14){
            Text(remote.profileName).font(.subheadline).foregroundStyle(.secondary)
            Text(part.name).font(.title.bold())
            HStack {Text("Сигнал пульта");Spacer();Text(input?.signal ?? "Не назначен").font(.system(.body,design:.monospaced)).foregroundStyle(.secondary)}
            Button(remote.learning == part ? "Жду нажатия…" : input == nil ? "Распознать сигнал" : "Распознать заново"){remote.learn(part)}
                .disabled(remote.learning != nil)
            if !remote.feedback.isEmpty {Text(remote.feedback).font(.callout).foregroundStyle(.secondary)}
            if !remote.hardwareError.isEmpty {Text(remote.hardwareError).font(.callout).foregroundStyle(accent)}
            if !remote.canRead {Button("Разрешить мониторинг ввода",action:remote.requestRead)}
            if !remote.canPost {Button("Разрешить универсальный доступ",action:remote.requestPost)}
            Divider()
            Picker("Действие",selection:$action){ForEach(RemoteAction.allCases,id:\.self){Text($0.title).tag($0)}}
            if let input,let other=remote.config.effective(remote.config.profile).first(where:{$0.key != part.rawValue && $0.value.input==input}),
               let previous=Part(rawValue:other.key){
                Text("Этот сигнал уже у «\(previous.name)». Сохранение назначит его выбранной кнопке в этом профиле.").font(.callout).foregroundStyle(accent)
            }
            Text("При управлении приложение забирает назначенный HID-интерфейс CheerPlay целиком. Пауза в строке меню возвращает штатное управление.").font(.caption).foregroundStyle(.secondary)
            HStack {
                if remote.config.assignments[remote.config.profile]?[part.rawValue] != nil {
                    Button("Удалить",role:.destructive){remote.remove(part);dismiss()}
                }
                Spacer();Button("Отмена"){dismiss()}.keyboardShortcut(.cancelAction)
                Button(enable ? "Сохранить и включить" : "Сохранить"){
                    if let input {remote.save(input,part:part,action:action);if enable {remote.enabled(true)};dismiss()}
                }.keyboardShortcut(.defaultAction).disabled(input == nil || remote.learning != nil)
            }
        }.padding(22).frame(width:435)
        .onAppear { if remote.binding(part)==nil { remote.learn(part) } }
    }
}

private struct ProductMap: View {
    let pick:(Part)->Void
    @State private var wheelOpen=false
    private static let picture: (CGImage?,CGImage?) = {
        guard let url=Bundle.main.url(forResource:"cheerplay",withExtension:"png"),
              let source=CGImageSourceCreateWithURL(url as CFURL,nil),let full=CGImageSourceCreateImageAtIndex(source,0,nil) else {return (nil,nil)}
        return (full.cropping(to:CGRect(x:1041,y:225,width:328,height:581)),full.cropping(to:CGRect(x:60,y:0,width:3,height:1023)))
    }()
    private struct Pin {let part:Part;let x,y:CGFloat;let left:Bool;let level:CGFloat;let title:String}
    private let pins=[Pin(part:.wheelUp,x:1123,y:280,left:true,level:0.12,title:"Колесо"),Pin(part:.shutter,x:1317,y:250,left:false,level:0.10,title:"Кнопка"),
        Pin(part:.back,x:1135,y:426,left:true,level:0.38,title:"Return"),Pin(part:.pad,x:1250,y:560,left:false,level:0.52,title:"Тачпад"),
        Pin(part:.minus,x:1123,y:721,left:true,level:0.82,title:"Минус"),Pin(part:.plus,x:1298,y:721,left:false,level:0.82,title:"Плюс")]
    var body: some View {
        GeometryReader { geo in
            let w=geo.size.width,h=geo.size.height,scale=min((h-24)/581,w/720)
            ZStack {
                if let stripe=Self.picture.1 {
                    Image(decorative:stripe,scale:1).resizable().frame(width:w,height:1023*scale)
                        .position(x:w/2,y:h/2-4*scale).allowsHitTesting(false)
                }
                if let photo=Self.picture.0 {Image(decorative:photo,scale:1).resizable().frame(width:328*scale,height:581*scale).allowsHitTesting(false)}
                ForEach(pins.indices,id:\.self) { i in
                    let p=pins[i], x=w/2+(p.x-1205)*scale, y=h/2+(p.y-515.5)*scale
                    let edge=p.left ? CGFloat(16) : w-16, ly=h*p.level
                    Path { line in line.move(to:CGPoint(x:edge,y:ly));line.addLine(to:CGPoint(x:x,y:y)) }.stroke(.gray.opacity(0.65),lineWidth:1).allowsHitTesting(false)
                    Circle().fill(accent).overlay(Circle().stroke(.white,lineWidth:2)).frame(width:9,height:9).position(x:x,y:y).allowsHitTesting(false)
                    Text(p.title).font(.callout.weight(.medium)).padding(.horizontal,5).padding(.vertical,2).background(.white,in:Capsule())
                        .position(x:p.left ? edge+19 : edge-19,y:ly).allowsHitTesting(false).accessibilityHidden(true)
                    Button { if p.part == .wheelUp {wheelOpen=true} else {pick(p.part)} } label:{
                        Color.clear.frame(width:abs(x-edge)+20,height:max(26,abs(y-ly)+18)).contentShape(Rectangle())
                    }.buttonStyle(.plain).accessibilityLabel(p.title)
                    .popover(isPresented:Binding(get:{p.part == .wheelUp && wheelOpen},set:{if p.part == .wheelUp {wheelOpen=$0}})){
                        VStack(alignment:.leading){ForEach([Part.wheelUp,.wheelDown]){part in Button(part.name){wheelOpen=false;pick(part)}}}.padding()
                    }.position(x:(x+edge)/2,y:(y+ly)/2)
                }
            }.frame(width:w,height:h).clipped()
        }
    }
}
