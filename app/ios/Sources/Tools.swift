import SwiftUI
import UniformTypeIdentifiers
import WebKit

/// What the Tools page says about the MMI (../Shared/tools.js)
struct Workshop: Decodable, Equatable {
    struct Part: Decodable, Equatable { let name: String, mine: Bool, state: String }
    struct Log: Decodable, Equatable, Identifiable { let name: String, label: String, size: String; var id: String { name } }
    struct Reading: Decodable, Equatable { let name: String, text: String }
    struct Job: Decodable, Equatable { let says: String, ready: Bool, busy: Bool, done: Bool, bad: Bool }
    let ready: Bool, away: Bool, version: String, state: String, ours: Bool, odd: Bool, parts: [Part]
    let shots: [String], taking: Bool, taken: Int, wanted: Int, able: Bool, asking: Bool, shotSays: String
    let logs: [Log], reading: Reading, update: Job, look: Job, report: Job, restart: String, restarting: Bool
}

@MainActor @Observable final class Bench {
    private(set) var now: Workshop?
    private(set) var pictures: [String: UIImage] = [:]
    @ObservationIgnored let web: WKWebView
    @ObservationIgnored private let guide: Guide
    @ObservationIgnored private var asked: Set<String> = []
    @ObservationIgnored private var last: Task<Void, Never>?
    init(leave: @escaping () -> Void) {
        guide = Guide(leave: leave); let c = Page.settings(guide); web = Page.view(c, guide)
        Page.put("tools", into: c) { [weak self] s in
            do { let new = try JSONDecoder().decode(Workshop.self, from: Data(s.utf8)); if new != self?.now { self?.now = new } } catch { print("tools:", error) }
        }
        web.load(URLRequest(url: URL(string: "mmi://app/develop/web/tools.html?car")!))
    }
    func call(_ js: String, _ with: [String: Any] = [:]) { web.callAsyncJavaScript("await native." + js, arguments: with, in: nil, in: .page) { if case .failure(let e) = $0 { print("tools:", e) } } }
    /// one after the other: the script on the MMI answers one question at a time
    func fetch(_ name: String) {
        guard asked.insert(name).inserted else { return }; let before = last
        last = Task { await before?.value; if let d = await Car.shared.get("/tools/shot/\(name)"), let i = UIImage(data: d) { pictures[name] = i } else { asked.remove(name) } }
    }
    /// a removed picture's number can come again
    func remove(_ name: String) { call("removeShot(name)", ["name": name]); pictures[name] = nil; asked.remove(name) }
    func file(_ what: String, _ u: URL) {
        let open = u.startAccessingSecurityScopedResource(); defer { if open { u.stopAccessingSecurityScopedResource() } }
        guard let d = try? Data(contentsOf: u) else { return }; let at = "given/\(what)"; guide.files.given[at] = d
        web.callAsyncJavaScript("await native.file(what, name, at)", arguments: ["what": what, "name": u.lastPathComponent, "at": at], in: nil, in: .page) { [guide] _ in MainActor.assumeIsolated { guide.files.given[at] = nil } }
    }
}

/// pictures of the MMI's screen, what is installed, files from home, logs, restart
struct Tools: View {
    /// the MMI still sends the car to the customizer, and it answers one question after the other
    let waits: Bool
    let leave: () -> Void
    @State private var bench: Bench?
    var body: some View { if let bench { Shelves(bench: bench, waits: waits) } else { Color.black.ignoresSafeArea().onAppear { bench = Bench(leave: leave) } } }
}
private struct Shelves: View {
    let bench: Bench, waits: Bool
    @State private var choosing: String?
    @State private var restarting = false
    @State private var withShots = false
    @State private var seen: String?
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        NavigationStack {
            SwiftUI.Group { if let n = bench.now, n.ready { list(n) } else if bench.now?.away == true { ContentUnavailableView(word("Keine Verbindung", "No connection"), systemImage: "wifi.slash", description: Text(word("Das MMI antwortet nicht. Ist das iPhone im WLAN des Autos, und läuft das Skript noch?", "The MMI does not answer. Is the phone in the car's Wi-Fi, and is the script still running?"))) } else { VStack(spacing: 20) { ProgressView().controlSize(.large); if waits { Text(word("Das MMI schickt noch die Dateien deines Autos. Danach geht es hier weiter.", "The MMI is still sending your car's files. This goes on afterwards.")).font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.center).padding(.horizontal, 40) } }.frame(maxWidth: .infinity, maxHeight: .infinity) } }
                .background(Stage(web: bench.web).frame(width: 1, height: 1).opacity(0.01).accessibilityHidden(true)).background(Color.black.ignoresSafeArea())
                .navigationTitle("Tools").navigationBarTitleDisplayMode(.inline).toolbar { Button(word("Fertig", "Done")) { dismiss() }.tint(.white) }
        }
        .fileImporter(isPresented: Binding(get: { choosing != nil }, set: { _ in }), allowedContentTypes: [.zip], allowsMultipleSelection: false) { if case .success(let all) = $0, let u = all.first, let choosing { bench.file(choosing, u) }; choosing = nil } onCancellation: { choosing = nil }
        .fullScreenCover(item: Binding(get: { seen.map(Shot.init) }, set: { seen = $0?.id })) { Viewer(bench: bench, name: $0.id) }
        #if DEBUG
        .task { if let f = ProcessInfo.processInfo.environment["LOOKZIP"] { while bench.now?.ready != true { try? await Task.sleep(for: .milliseconds(100)) }; bench.file("look", URL(fileURLWithPath: f)) } }
        #endif
    }
    private func list(_ n: Workshop) -> some View {
        List {
            Section {
                Label { Text(n.state) } icon: { Image(systemName: n.odd ? "exclamationmark.triangle.fill" : n.ours ? "paintbrush.fill" : "checkmark.circle.fill").foregroundStyle(n.odd ? .orange : n.ours ? Color.accent : .green) }
                if !n.parts.isEmpty { DisclosureGroup(word("Einzelne Anzeigen", "Each screen")) { ForEach(Array(n.parts.enumerated()), id: \.offset) { _, p in HStack { Text(p.name); Spacer(); Text(p.state).foregroundStyle(p.mine ? .white : .secondary) }.font(.subheadline) } }.tint(.faint) }
            } header: { Text(word("Auf dem MMI", "On the MMI")) } footer: { Text(word("Version auf der Karte: \(n.version). Stand beim Start des Skripts.", "Version on the card: \(n.version). As it was when the script was started.")) }

            Section {
                if n.taking { HStack { ProgressView(value: Double(n.taken), total: Double(max(1, n.wanted))); Text(word("\(n.taken) von \(n.wanted)", "\(n.taken) of \(n.wanted)")).monospacedDigit().foregroundStyle(.secondary); Button("Stop") { bench.call("stop()") }.buttonStyle(.bordered).tint(.white) } }
                else {
                    Button { bench.call("shoot(false)") } label: { Label { Text(word("Ein Bild aufnehmen", "Take one picture")) } icon: { if n.asking { ProgressView() } else { Image(systemName: "camera") } } }.disabled(!n.able || n.asking)
                    Button { bench.call("shoot(true)") } label: { Label(word("20 Bilder, alle 5 Sekunden", "20 pictures, one every 5 seconds"), systemImage: "camera.badge.clock") }.disabled(!n.able || n.asking)
                }
                if !n.shots.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) { LazyHStack(spacing: 10) { ForEach(n.shots.prefix(12), id: \.self) { s in Thumb(bench: bench, name: s) { seen = s }.frame(width: 168) } }.padding(.horizontal, 16) }.frame(height: 86).listRowInsets(EdgeInsets(top: 12, leading: 0, bottom: 12, trailing: 0))
                    if n.shots.count > 12 { NavigationLink(word("Alle \(n.shots.count) anzeigen", "Show all \(n.shots.count)")) { All(bench: bench) } }
                }
            } header: { Text(word("Bildschirmfotos", "Screenshots")) } footer: { Text(n.shotSays.isEmpty ? word("Tippen, dann am MMI durch die Menüs gehen. Vor dem Teilen auf Namen, Telefonnummern und Orte achten.", "Tap, then go through the menus on the MMI. Look for names, phone numbers and places before you share one.") : n.shotSays) }

            Section { job(n.look, "look", word("Fertigen Look installieren", "Install a ready-made look"), "shippingbox", word("Auf dem MMI installieren", "Install on the MMI")) }
                header: { Text(word("Von zu Hause mitgebracht", "Brought from home")) } footer: { Text(n.look.ready || n.look.done ? word("Lass die Zündung an, bis das MMI neu gestartet ist.", "Leave the ignition on until the MMI has restarted.") : word("Das Zip, das der Customizer zu Hause gebaut hat.", "The zip that the customizer built at home.")) }
            Section { job(n.update, "card", word("Karte aus Datei aktualisieren", "Update the card from a file"), "sdcard", word("Auf die Karte spielen", "Put it on the card")) }
                footer: { Text(word("Die Datei a4carmenu-wifi-card-….zip von GitHub. Dein Look bleibt, wie er ist.", "The file a4carmenu-wifi-card-….zip from GitHub. Your look stays as it is.")) }

            Section(word("Protokolle", "Logs")) {
                if n.logs.isEmpty { Text(word("Noch keine", "None yet")).foregroundStyle(.secondary) }
                ForEach(n.logs) { l in NavigationLink { Paper(bench: bench, log: l) } label: { HStack { Text(l.label); Spacer(); Text(l.size).foregroundStyle(.secondary) } } }
            }
            Section {
                Toggle(word("Mit Bildschirmfotos", "With the screenshots"), isOn: $withShots).tint(.accent).disabled(n.shots.isEmpty)
                Button { bench.call("report(shots)", ["shots": withShots]) } label: { Label { Text(word("Bericht teilen", "Share a report")) } icon: { if n.report.busy { ProgressView() } else { Image(systemName: "square.and.arrow.up") } } }.disabled(n.report.busy)
                Link(destination: URL(string: "https://github.com/wrngwrld/mmi-car-customizer/issues")!) { Label(word("Problem auf GitHub melden", "Report it on GitHub"), systemImage: "ladybug") }
            } header: { Text(word("Etwas stimmt nicht?", "Something wrong?")) } footer: { Text(n.report.says.isEmpty ? word("Zustand und Protokolle in einer Datei.", "Status and logs in one file.") : n.report.says) }

            Section {
                Button(role: .destructive) { restarting = true } label: { Label(word("MMI neu starten", "Restart the MMI"), systemImage: "power") }.disabled(n.restarting)
                    .confirmationDialog(word("MMI neu starten?", "Restart the MMI?"), isPresented: $restarting, titleVisibility: .visible) { Button(word("Neu starten", "Restart"), role: .destructive) { bench.call("restart()") } }
            } footer: { Text(n.restart.isEmpty ? word("Ton und Navigation sind etwa eine Minute weg. Danach das Skript neu starten, um wiederzukommen.", "Sound and navigation are gone for about a minute. To come back, run the script again.") : n.restart) }
        }.listStyle(.insetGrouped).scrollContentBackground(.hidden).tint(.white)
    }
    @ViewBuilder private func job(_ j: Workshop.Job, _ what: String, _ name: String, _ sign: String, _ go: String) -> some View {
        if j.done { Label { Text(j.says) } icon: { Image(systemName: "checkmark.circle.fill").foregroundStyle(.green) } } else {
            Button { choosing = what } label: { Label(name, systemImage: sign) }.disabled(j.busy).accessibilityIdentifier("pick." + what)
            if !j.says.isEmpty { Text(j.says).font(.subheadline).foregroundStyle(j.bad ? .orange : .secondary) }
            if j.ready { Button { bench.call("put(what)", ["what": what]) } label: { Text(go).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 6) }.buttonStyle(.borderedProminent).tint(.accent).accessibilityIdentifier("put." + what) }
        }
    }
}
private struct Shot: Identifiable { let id: String }
private struct Thumb: View {
    let bench: Bench, name: String, open: () -> Void
    var body: some View {
        Button(action: open) { Color(white: 0.16).overlay { if let i = bench.pictures[name] { Image(uiImage: i).resizable().scaledToFill() } else { ProgressView() } }.aspectRatio(2, contentMode: .fit).clipShape(RoundedRectangle(cornerRadius: 10)) }
            .buttonStyle(.plain).onAppear { bench.fetch(name) }.accessibilityLabel(word("Bildschirmfoto ", "Screenshot ") + "\(Int(name.prefix(4)) ?? 0)").accessibilityIdentifier("shot." + name)
    }
}
private struct All: View {
    let bench: Bench
    @State private var seen: String?
    var body: some View {
        ScrollView { LazyVGrid(columns: [GridItem(.adaptive(minimum: 160), spacing: 10)], spacing: 10) { ForEach(bench.now?.shots ?? [], id: \.self) { s in Thumb(bench: bench, name: s) { seen = s } } }.padding(16) }.background(Color.black).navigationTitle(word("Bildschirmfotos", "Screenshots"))
            .fullScreenCover(item: Binding(get: { seen.map(Shot.init) }, set: { seen = $0?.id })) { Viewer(bench: bench, name: $0.id) }
    }
}
private struct Viewer: View {
    let bench: Bench
    @State var name: String
    @State private var removing = false
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        let all = bench.now?.shots ?? []
        NavigationStack {
            TabView(selection: $name) { ForEach(all, id: \.self) { s in SwiftUI.Group { if let i = bench.pictures[s] { Image(uiImage: i).resizable().scaledToFit() } else { ProgressView() } }.onAppear { bench.fetch(s) }.tag(s) } }.tabViewStyle(.page(indexDisplayMode: .never)).background(Color.black.ignoresSafeArea())
                .navigationTitle(word("Bild ", "Picture ") + "\(Int(name.prefix(4)) ?? 0)").navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .topBarLeading) { Button(word("Fertig", "Done")) { dismiss() } }
                    ToolbarItemGroup(placement: .topBarTrailing) {
                        if let i = bench.pictures[name] { let p = Image(uiImage: i); ShareLink(item: p, preview: SharePreview("MMI \(name)", image: p)) }
                        Button { removing = true } label: { Image(systemName: "trash") }.accessibilityLabel(word("Löschen", "Delete"))
                            .confirmationDialog(word("Dieses Bild von der Karte löschen?", "Delete this picture from the card?"), isPresented: $removing, titleVisibility: .visible) { Button(word("Löschen", "Delete"), role: .destructive) { remove(all) } }
                    }
                }.tint(.white)
        }
    }
    private func remove(_ all: [String]) {
        let old = name, rest = all.filter { $0 != old }, at = all.firstIndex(of: old) ?? 0
        bench.remove(old); if rest.isEmpty { dismiss() } else { name = rest[min(at, rest.count - 1)] }
    }
}
private struct Paper: View {
    let bench: Bench, log: Workshop.Log
    var body: some View {
        let r = bench.now?.reading, text = r?.name == log.name ? r!.text : ""
        ScrollView { if text.isEmpty { ProgressView().padding(40) } else { Text(text).font(.caption.monospaced()).textSelection(.enabled).frame(maxWidth: .infinity, alignment: .leading).padding(16) } }.defaultScrollAnchor(text.isEmpty ? .top : .bottom)
            .frame(maxWidth: .infinity).background(Color.black).navigationTitle(log.label).navigationBarTitleDisplayMode(.inline).toolbar { if !text.isEmpty { ShareLink(item: text).tint(.white) } }.onAppear { bench.call("read(name)", ["name": log.name]) }
    }
}
