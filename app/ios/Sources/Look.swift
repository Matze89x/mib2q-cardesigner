import SwiftUI
import UniformTypeIdentifiers
import WebKit

/// What the page says about itself (../Shared/native.js): its settings, what it shows and how far it is
struct Look: Decodable, Equatable {
    struct Choice: Decodable, Identifiable, Equatable { let v: String, label: String, on: Bool, off: Bool, colour: String?, picture: String?; var id: String { v } }
    struct Own: Decodable, Equatable { let id: String, colour: String, on: Bool }
    struct Setting: Decodable, Identifiable, Equatable { let kind: String, id: String, name: String, value: Double?, low: Double?, high: Double?, step: Double?, text: String?, on: Bool?, off: Bool?, choices: [Choice]?, own: Own? }
    struct Part: Decodable, Identifiable, Equatable { let id: String, title: String, settings: [Setting], below: String }
    struct Group: Decodable, Identifiable, Equatable { let id: String, name: String, sections: [Part] }
    struct Named: Decodable, Identifiable, Hashable { let id: String, label: String }
    struct Bar: Decodable, Equatable { let text: String, more: String, part: Double }
    struct Line: Decodable, Equatable { let text: String, `is`: String }
    struct Update: Decodable, Equatable { let text: String, button: String, off: Bool }
    let ready: Bool, car: String, cars: [Named], note: String, files: [Line], missing: Bool, loading: Bar?, says: String, stopped: Bool, groups: [Group]
    let view: String, pages: [Named], page: String, mode: String, stage: String, menus: Bool, boots: Bool, caption: String, gauges: Bool
    let building: Bool, bar: Bar?, sent: String, failed: String, done: String, log: String, online: String, update: Update?
    var name: String { cars.first { $0.id == car }?.label ?? "" }
}

/// The page, which draws the car and builds the files. Only its canvas is seen
@MainActor @Observable final class Studio: NSObject, WKScriptMessageHandler {
    private(set) var look: Look?
    let inCar: Bool
    @ObservationIgnored let web: WKWebView
    @ObservationIgnored private let guide: Guide
    init(inCar: Bool, leave: @escaping () -> Void) {
        self.inCar = inCar; guide = Guide(leave: leave)
        let c = Page.settings(guide), shared = Bundle.main.resourceURL!.appendingPathComponent("Shared/native.js"), code = (try? String(contentsOf: shared, encoding: .utf8)) ?? ""
        c.userContentController.addUserScript(WKUserScript(source: "window.nativeLang = '\(word("de", "en"))';\n" + code, injectionTime: .atDocumentEnd, forMainFrameOnly: true))
        web = Page.view(c, guide); super.init()
        c.userContentController.add(Ear(self), name: "look")
        web.scrollView.contentInsetAdjustmentBehavior = .never; web.scrollView.bounces = false; web.allowsBackForwardNavigationGestures = false
        web.load(URLRequest(url: Page.start(inCar)))
    }
    /// the web view keeps its listeners for good: not the page itself
    private final class Ear: NSObject, WKScriptMessageHandler { weak var to: Studio?; init(_ to: Studio) { self.to = to }; func userContentController(_ u: WKUserContentController, didReceive m: WKScriptMessage) { to?.userContentController(u, didReceive: m) } }
    func userContentController(_ u: WKUserContentController, didReceive m: WKScriptMessage) {
        guard let s = m.body as? String else { return }
        do { let new = try JSONDecoder().decode(Look.self, from: Data(s.utf8)); if new != look { look = new } } catch { print("look:", error) }
    }
    private func call(_ js: String, _ with: [String: Any] = [:]) { web.callAsyncJavaScript(js, arguments: with, in: nil, in: .page) { if case .failure(let e) = $0 { print("page:", e) } } }
    func reload() { look = nil; web.reload() }
    func set(_ id: String, _ v: Any) { call("native.set(id, v)", ["id": id, "v": v]) }
    func stage(_ s: String) { call("native.stage(s)", ["s": s]) }
    func view(_ v: String) { stage("car"); set("views", v) }
    func go(_ what: String) { call("native.go(what)", ["what": what]) }
    func stock(_ on: Bool) { call("native.stock(on)", ["on": on]) }
    /// Audi's files from one's own backup: the page reads them from the app
    func add(_ all: [URL]) {
        let list = all.enumerated().compactMap { i, u -> [String]? in
            let open = u.startAccessingSecurityScopedResource(); defer { if open { u.stopAccessingSecurityScopedResource() } }
            guard let d = try? Data(contentsOf: u) else { return nil }; guide.files.given["given/\(i)"] = d; return [u.lastPathComponent, "given/\(i)"]
        }
        web.callAsyncJavaScript("await native.add(all)", arguments: ["all": list], in: nil, in: .page) { [guide] _ in MainActor.assumeIsolated { guide.files.given = [:] } }
    }
}

struct Stage: UIViewRepresentable { let web: WKWebView; func makeUIView(context: Context) -> WKWebView { web }; func updateUIView(_ w: WKWebView, context: Context) {} }

/// The customizer. Its page is made once, when it is opened
struct Customizer: View {
    let inCar: Bool
    /// true: the car wants its PIN again
    let leave: (Bool) -> Void
    @State private var studio: Studio?
    var body: some View { if let studio { Bench(studio: studio, leave: leave) } else { Color.black.ignoresSafeArea().onAppear { studio = Studio(inCar: inCar) { leave(true) } } } }
}
/// the car stays on top, below it one group of settings at a time
private struct Bench: View {
    let studio: Studio, leave: (Bool) -> Void
    @State private var group = "paint"
    @State private var sending = false
    @State private var choosing = false
    @State private var tools = false
    @State private var resetting = false
    @Environment(\.verticalSizeClass) private var height
    var body: some View {
        NavigationStack {
            SwiftUI.Group { if height == .compact { HStack(spacing: 0) { stage; VStack(spacing: 0) { settings }.frame(maxWidth: 420) } } else { VStack(spacing: 0) { stage.frame(height: look?.ready == true ? 256 : 0); settings } } }
                .background(Color.black.ignoresSafeArea()).navigationBarTitleDisplayMode(.inline).toolbar { bar }
        }
        .sheet(isPresented: $sending) { Sending(studio: studio) }
        .sheet(isPresented: $tools) { NavigationStack { Page(inCar: true, address: "tools.html?car", leave: { tools = false; leave(true) }, back: { tools = false }).ignoresSafeArea(edges: .bottom).navigationTitle("Tools").navigationBarTitleDisplayMode(.inline).toolbar { Button(word("Fertig", "Done")) { tools = false } } } }
        .fileImporter(isPresented: $choosing, allowedContentTypes: [.item], allowsMultipleSelection: true) { if case .success(let all) = $0 { studio.add(all) } }
        .confirmationDialog(word("Alles auf Anfang?", "Start over?"), isPresented: $resetting, titleVisibility: .visible) { Button(word("Zurücksetzen", "Reset"), role: .destructive) { studio.go("reset") } }
        #if DEBUG
        .onAppear { if let g = ProcessInfo.processInfo.environment["GROUP"] { group = g } }
        .task { if let all = ProcessInfo.processInfo.environment["FILES"] { while look == nil { try? await Task.sleep(for: .milliseconds(100)) }; if look?.ready != true { studio.add(all.split(separator: ",").map { URL(fileURLWithPath: String($0)) }) } } }
        .task { if let all = ProcessInfo.processInfo.environment["SET"] { while look?.ready != true { try? await Task.sleep(for: .milliseconds(100)) }; for s in all.split(separator: ",") { let p = s.split(separator: "=").map(String.init); if p[0] == "stage" { studio.stage(p[1]) } else if p[0] == "go" { studio.go(p[1]) } else if p[0] == "sheet" { sending = true } else { studio.set(p[0], ["true": true, "false": false][p[1]] ?? p[1] as Any) }; try? await Task.sleep(for: .seconds(1)) } } }
        #endif
    }
    private var look: Look? { studio.look }

    @ToolbarContentBuilder private var bar: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) { Button { leave(false) } label: { Image(systemName: "chevron.left") }.tint(.white).accessibilityLabel(word("Zurück", "Back")) }
        ToolbarItem(placement: .principal) {
            Menu { Picker(word("Auto", "Car"), selection: Binding(get: { look?.car ?? "" }, set: { studio.set("model", $0) })) { ForEach(look?.cars ?? []) { Text($0.label).tag($0.id) } } }
                label: { HStack(spacing: 5) { Text(look?.name ?? ""); Image(systemName: "chevron.up.chevron.down").font(.caption2).foregroundStyle(.secondary) }.font(.headline).foregroundStyle(.white) }.accessibilityIdentifier("car")
        }
        ToolbarItem(placement: .topBarTrailing) {
            Menu {
                Button(word("Bild teilen", "Share a picture"), systemImage: "square.and.arrow.up") { studio.go("share") }.disabled(look?.ready != true)
                if studio.inCar { Button("Tools", systemImage: "wrench.and.screwdriver") { tools = true }; Button(word("Audis Originale zurück", "Put Audi's originals back"), systemImage: "arrow.uturn.backward") { sending = true } }
                else { Button(word("Dateien hinzufügen", "Add files"), systemImage: "folder") { choosing = true }; Button(word("Andere Dateien verwenden", "Use other files"), systemImage: "trash") { studio.go("forget") }.disabled(look?.ready != true) }
                Button(word("Zurücksetzen", "Reset"), systemImage: "arrow.counterclockwise", role: .destructive) { resetting = true }.disabled(look?.ready != true)
            } label: { Image(systemName: "ellipsis") }.tint(.white).accessibilityLabel(word("Mehr", "More"))
        }
        ToolbarItem(placement: .topBarTrailing) { Button { sending = true } label: { Text(studio.inCar ? word("Übertragen", "Install") : word("Paket", "Package")).fontWeight(.semibold).foregroundStyle(.white) }.buttonStyle(.borderedProminent).disabled(look?.ready != true).accessibilityIdentifier("send") }
    }

    // ---- on top: the car, or another of the MMI's screens
    private var stage: some View {
        Stage(web: studio.web).opacity(look?.ready == true ? 1 : 0)
            .overlay(alignment: .top) { edge(.top) }.overlay(alignment: .bottom) { edge(.bottom) }
            .overlay(alignment: .bottomTrailing) { if look?.ready == true { views.padding(12) } }
            .overlay(alignment: .bottomLeading) {
                if look?.stage == "car", look?.ready == true {
                    Image(systemName: "circle.lefthalf.filled").font(.body.weight(.medium)).frame(width: 40, height: 40).background(.ultraThinMaterial, in: Circle()).padding(12)
                        .onLongPressGesture(minimumDuration: 60, perform: {}, onPressingChanged: { studio.stock($0) }).accessibilityLabel(word("Halten: Audis Original", "Hold: Audi's original"))
                } else if look?.stage == "menus", look?.ready == true {
                    HStack { small(word("Design", "Design")) { studio.go("menusNext") }; small("Performance") { studio.go("menusGauges") }; if look?.gauges == true { small(word("Seite", "Page")) { studio.go("menusPage") } } }.padding(12)
                }
            }
    }
    private func small(_ s: String, _ go: @escaping () -> Void) -> some View { Button(s, action: go).font(.footnote.weight(.medium)).padding(.horizontal, 12).frame(height: 34).background(.ultraThinMaterial, in: Capsule()).buttonStyle(.plain) }
    private func edge(_ e: Edge) -> some View { LinearGradient(colors: [.black, .clear], startPoint: e == .top ? .top : .bottom, endPoint: e == .top ? .bottom : .top).frame(height: 36).allowsHitTesting(false) }
    private var views: some View {
        Menu {
            Button(word("Rundum drehen", "Turn it freely"), systemImage: "rotate.3d") { studio.view("orbit") }
            Menu("Drive Select") { ForEach(["comfort", "efficiency", "dynamic"], id: \.self) { m in Button(m.capitalized) { studio.view("driveSelect"); studio.set("mode", m) } } }
            Menu(word("Car-Menü", "Car menu")) { ForEach(look?.pages ?? []) { p in Button(p.label) { studio.view("carMenu"); studio.set("page", p.id) } } }
            Button(word("Andere Anzeigen", "Other screens"), systemImage: "rectangle.on.rectangle") { studio.stage("pics") }
            if look?.menus == true { Button(word("Eigene Menüs", "Own menus"), systemImage: "square.grid.2x2") { studio.stage("menus") } }
            if look?.boots == true { Button(word("Startanimation", "Boot animation"), systemImage: "play.circle") { studio.stage("boot") } }
        } label: { Image(systemName: "eye").font(.body.weight(.medium)).frame(width: 40, height: 40).background(.ultraThinMaterial, in: Circle()) }.tint(.white).accessibilityLabel(word("Ansicht", "View")).accessibilityIdentifier("views")
    }

    // ---- below: the settings, or what is still missing
    @ViewBuilder private var settings: some View {
        if let look, look.ready {
            Picker("", selection: $group) { ForEach(look.groups) { Text($0.name).tag($0.id) } }.pickerStyle(.segmented).padding(.horizontal, 16).padding(.vertical, 8)
            List {
                ForEach(look.groups.first { $0.id == group }?.sections ?? []) { s in
                    Section { ForEach(s.settings) { row($0) } }
                        header: { if !s.title.isEmpty { HStack { Text(s.title); Spacer(); if s.settings.first?.kind == "dots" || s.settings.first?.kind == "rims" { Text(chosen(s.settings[0])).foregroundStyle(.secondary) } } } }
                        footer: { if !s.below.isEmpty { Text(s.below) } }
                }
                if !look.note.isEmpty || !look.says.isEmpty { Section { } footer: { Text([look.note, look.says].filter { !$0.isEmpty }.joined(separator: " ")) } }
            }.listStyle(.insetGrouped).scrollContentBackground(.hidden).listSectionSpacing(16).id(group)
                .onChange(of: group) { if group == "menu", look.menus { studio.stage("menus") } else if look.stage != "car" { studio.stage("car") } }
                // what was just chosen is seen on top; what was taken away is not
                .onChange(of: look.menus) { if group == "menu" { studio.stage(look.menus ? "menus" : "car") } }
                .onChange(of: look.boots) { if group == "menu" { studio.stage(look.boots ? "boot" : look.menus ? "menus" : "car") } }
        } else if let look { Loading(look: look, inCar: studio.inCar, choose: { choosing = true }, again: studio.reload) } else { ProgressView().controlSize(.large).frame(maxWidth: .infinity, maxHeight: .infinity) }
    }
    private func chosen(_ s: Look.Setting) -> String { s.choices?.first(where: \.on)?.label ?? (s.own?.on == true ? s.own!.colour.uppercased() : "") }
    @ViewBuilder private func row(_ s: Look.Setting) -> some View {
        switch s.kind {
        case "toggle": Toggle(s.name, isOn: Binding(get: { s.on == true }, set: { studio.set(s.id, $0) })).disabled(s.off == true).tint(.accent).accessibilityIdentifier(s.id)
        case "slider": Slide(setting: s) { studio.set(s.id, "\($0)") }
        case "pick":
            Picker(s.name, selection: Binding(get: { s.choices?.first(where: \.on)?.v ?? "" }, set: { studio.set(s.id, $0) })) { ForEach(s.choices ?? []) { Text($0.label).tag($0.v).selectionDisabled($0.off) } }.tint(.secondary).accessibilityIdentifier(s.id)
            if let o = s.own { own(o, word("Eigene Farbe", "Own colour")) }
        case "dots":
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: s.own == nil ? 7 : 6), spacing: 14) {
                ForEach(s.choices ?? []) { c in
                    Button { studio.set(s.id, c.v) } label: {
                        if let h = c.colour, !h.isEmpty { Circle().fill(Color(css: h)).overlay(Circle().strokeBorder(.white.opacity(0.22))).padding(c.on ? 5 : 1).overlay(Circle().strokeBorder(c.on ? Color.accent : .clear, lineWidth: 2.5)).frame(width: 40, height: 40) }
                        else { Image(systemName: "nosign").font(.system(size: 33, weight: .light)).foregroundStyle(c.on ? Color.accent : .faint).frame(width: 40, height: 40) }
                    }.buttonStyle(.plain).accessibilityLabel(c.label).accessibilityAddTraits(c.on ? .isSelected : []).accessibilityIdentifier("\(s.id).\(c.v)")
                }
                if let o = s.own { own(o, "").frame(width: 40, height: 40).overlay(Circle().strokeBorder(o.on ? Color.accent : .clear, lineWidth: 2.5)) }
            }.padding(.vertical, 6)
        case "rims":
            ScrollViewReader { there in
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 14) { ForEach(s.choices ?? []) { c in
                        Button { studio.set(s.id, c.v) } label: {
                            VStack(spacing: 8) {
                                Rim.picture(c.picture).resizable().frame(width: 92, height: 92).clipShape(Circle()).padding(5).overlay(Circle().strokeBorder(c.on ? Color.accent : .clear, lineWidth: 3))
                                Text(c.label).font(.caption).foregroundStyle(c.on ? .white : Color.faint).lineLimit(1).frame(width: 104)
                            }.opacity(c.off ? 0.35 : 1)
                        }.buttonStyle(.plain).disabled(c.off).accessibilityAddTraits(c.on ? .isSelected : []).accessibilityIdentifier("rims.\(c.v)").id(c.v)
                    } }.padding(.horizontal, 12).padding(.vertical, 12)
                }.onAppear { if let c = s.choices?.first(where: \.on) { there.scrollTo(c.v, anchor: .center) } }
            }.frame(height: 152).listRowInsets(EdgeInsets())
        default: EmptyView()
        }
    }
    private func own(_ o: Look.Own, _ name: String) -> some View {
        ColorPicker(name, selection: Binding(get: { Color(css: o.colour) }, set: { studio.set(o.id, $0.css) }), supportsOpacity: false).labelsHidden(name.isEmpty).accessibilityLabel(word("Eigene Farbe", "Own colour"))
    }
}

/// moves with the finger, whatever the page still has to draw
private struct Slide: View {
    let setting: Look.Setting, set: (Double) -> Void
    @State private var mine: Double?
    var body: some View {
        let low = setting.low ?? 0, high = max(setting.high ?? 1, low + 0.001)
        VStack(alignment: .leading, spacing: 4) {
            HStack { Text(setting.name); Spacer(); Text(setting.text ?? "").foregroundStyle(.secondary).monospacedDigit() }
            Slider(value: Binding(get: { min(high, max(low, mine ?? setting.value ?? low)) }, set: { mine = $0; set($0) }), in: low...high, step: setting.step ?? 0.01) { if !$0 { Task { try? await Task.sleep(for: .milliseconds(250)); mine = nil } } }
                .accessibilityLabel(setting.name).accessibilityIdentifier(setting.id)
        }.padding(.vertical, 2)
    }
}
@MainActor private enum Rim {
    private static var kept: [String: Image] = [:]
    static func picture(_ name: String?) -> Image {
        guard let name else { return Image(systemName: "circle") }; if let i = kept[name] { return i }
        let i = UIImage(contentsOfFile: Bundle.main.resourceURL!.appendingPathComponent("Shared/rims/\(name).jpg").path).map(Image.init(uiImage:)) ?? Image(systemName: "circle"); kept[name] = i; return i
    }
}

/// before the car is there: in the car its files come from the MMI, at home from one's own backup
private struct Loading: View {
    let look: Look, inCar: Bool, choose: () -> Void, again: () -> Void
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text(look.stopped ? word("Laden abgebrochen", "Loading stopped") : inCar ? word("Dein Auto wird geladen", "Your car is on its way") : word("Originaldateien laden", "Load the original files")).font(.title2.weight(.semibold))
                if inCar {
                    if !look.stopped { Text(word("Das MMI schickt die Dateien deines Autos an dieses iPhone. Das dauert etwa eine Minute.", "The MMI sends your car's files to this phone. It takes about a minute.")).foregroundStyle(Color.faint) }
                    if let b = look.loading, !look.stopped { Track(bar: b) } else if look.says.isEmpty { ProgressView() }
                    if !look.says.isEmpty { Text(look.says).foregroundStyle(look.stopped ? .orange : .secondary) }
                    if look.stopped { Button(word("Noch einmal", "Try again"), action: again).buttonStyle(.borderedProminent) }
                } else {
                    Text(word("Oben dein Auto wählen, dann seine Dateien aus dem Ordner a4carmenu_backup deiner Karte. Sie bleiben auf diesem iPhone.", "Choose your car above, then its files from the folder a4carmenu_backup of your card. They stay on this phone.")).foregroundStyle(Color.faint)
                    Button(action: choose) { Text(word("Dateien auswählen", "Choose files")).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 8) }.buttonStyle(.borderedProminent)
                    VStack(alignment: .leading, spacing: 9) { ForEach(Array(look.files.enumerated()), id: \.offset) { _, f in
                        Label { Text(f.text).font(.footnote).foregroundStyle(f.is == "bad" ? .orange : .secondary) } icon: { Image(systemName: f.is == "ok" ? "checkmark.circle.fill" : f.is == "bad" ? "exclamationmark.triangle" : "circle").foregroundStyle(f.is == "ok" ? .green : f.is == "bad" ? .orange : Color.faint) }
                    } }
                }
            }.padding(24).frame(maxWidth: 560, alignment: .leading).frame(maxWidth: .infinity)
        }
    }
}
private struct Track: View {
    let bar: Look.Bar
    var body: some View { VStack(alignment: .leading, spacing: 8) { ProgressView(value: min(1, max(0, bar.part))); HStack { Text(bar.text); Spacer(); Text(bar.more).monospacedDigit() }.font(.footnote).foregroundStyle(.secondary) } }
}

/// building the files and sending them to the MMI, or packing them for the SD card
private struct Sending: View {
    let studio: Studio
    @State private var back = false
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        NavigationStack {
            ScrollView {
                if let l = studio.look {
                    VStack(alignment: .leading, spacing: 20) {
                        if !l.sent.isEmpty {
                            Label(l.sent, systemImage: "checkmark.circle.fill").font(.title3.weight(.semibold)).foregroundStyle(.white, .green)
                            Text(word("Das MMI prüft jede Datei und installiert sie, das siehst du auf seiner Anzeige. Danach startet es von selbst neu. Lass so lange die Zündung an. Steht dort FAILED, nicht neu starten, sondern die Meldung lesen.", "The MMI checks every file and installs it; you can follow it on its screen. Then it restarts by itself. Leave the ignition on until then. If it says FAILED, don't restart: read the message.")).foregroundStyle(Color.faint)
                        } else {
                            Text(studio.inCar ? word("Look für den \(l.name) auf dem MMI installieren. Lass die Zündung an, bis das MMI neu gestartet ist. Es dauert ein bis drei Minuten.", "Install this look for the \(l.name) on the MMI. Leave the ignition on until the MMI has restarted. It takes one to three minutes.")
                                 : word("Baut ein Paket für die SD-Karte. Im Auto kannst du es auch über „Tools“ senden.", "Builds a package for the SD card. In the car you can also send it from Tools.")).foregroundStyle(Color.faint)
                            if let b = l.bar { Track(bar: b) }
                            if !l.failed.isEmpty { Label(word("Hat nicht geklappt: ", "It did not work: ") + l.failed, systemImage: "exclamationmark.triangle").foregroundStyle(.orange) }
                            if !l.done.isEmpty, !l.building { Label(l.done, systemImage: "doc.zipper").font(.footnote); wide(word("Paket sichern", "Save the package")) { studio.go("download") } }
                            else { wide(l.building ? word("Wird gebaut …", "Building …") : studio.inCar ? word("Jetzt installieren", "Install now") : word("Paket bauen", "Build the package")) { studio.go("build") }.disabled(l.building).accessibilityIdentifier("build") }
                        }
                        if studio.inCar, l.sent.isEmpty {
                            if let u = l.update { VStack(alignment: .leading, spacing: 12) { Text(u.text).font(.subheadline); if !u.button.isEmpty { Button(u.button) { studio.go("updateGo") }.buttonStyle(.bordered).tint(.white).disabled(u.off || l.building) } }.card() }
                            else if !l.online.isEmpty { Text(l.online).font(.footnote).foregroundStyle(.secondary) }
                            Button(word("Audis Originale zurück", "Put Audi's originals back")) { back = true }.disabled(l.building).tint(.white)
                        }
                        if !l.log.isEmpty { DisclosureGroup(word("Protokoll", "Log")) { Text(l.log).font(.caption2.monospaced()).textSelection(.enabled).frame(maxWidth: .infinity, alignment: .leading).padding(.top, 8) }.tint(.faint).foregroundStyle(Color.faint) }
                    }.padding(24).frame(maxWidth: 560, alignment: .leading).frame(maxWidth: .infinity)
                }
            }.navigationTitle(studio.inCar ? word("Übertragen", "Install") : word("Paket", "Package")).navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(word("Fertig", "Done")) { dismiss() }.tint(.white).disabled(studio.look?.building == true) } }
                .confirmationDialog(word("Audis Originale auf allen Anzeigen wiederherstellen? Das MMI startet danach neu.", "Put Audi's originals back on all screens? The MMI restarts afterwards."), isPresented: $back, titleVisibility: .visible) { Button(word("Originale zurück", "Put them back"), role: .destructive) { studio.go("restore") } }
        }.presentationDetents([.medium, .large]).interactiveDismissDisabled(studio.look?.building == true)
    }
    private func wide(_ s: String, _ go: @escaping () -> Void) -> some View { Button(action: go) { Text(s).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 8) }.buttonStyle(.borderedProminent) }
}

private extension View { @ViewBuilder func labelsHidden(_ yes: Bool) -> some View { if yes { labelsHidden() } else { self } } }
extension Color {
    init(css s: String) { let n = UInt32(s.dropFirst(), radix: 16) ?? 0x888888; self.init(.sRGB, red: Double(n >> 16 & 255) / 255, green: Double(n >> 8 & 255) / 255, blue: Double(n & 255) / 255) }
    var css: String { var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0; UIColor(self).getRed(&r, green: &g, blue: &b, alpha: nil); let v = { (x: CGFloat) in Int((min(1, max(0, x)) * 255).rounded()) }; return String(format: "#%02x%02x%02x", v(r), v(g), v(b)) }
}
