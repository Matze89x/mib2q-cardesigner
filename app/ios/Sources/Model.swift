import ObdCore
import SwiftUI

/// The engine's values: from the OBD adapter to the page Performance of the own menus. Starts nothing before the person has asked for it once
@MainActor @Observable final class Model {
    let engine = Engine(), adapter: Adapter
    @ObservationIgnored private(set) var bridge: Bridge!
    var demo = false { didSet { guard demo != oldValue else { return }; keep(example: oldValue); engine.end(); if demo { engine.begin(Demo()) } else { adapter.start(); if adapter.state == .connected { engine.begin(adapter) } } } }
    var begun = UserDefaults.standard.bool(forKey: "begun")
    init() { adapter = Adapter(engine: engine); bridge = Bridge(engine: engine); adapter.changed = { [weak self] there in guard let self, !demo else { return }; if there { engine.begin(adapter) } else { engine.end() } }; if begun { go() }; if CommandLine.arguments.contains("-demo") { begun = true; bridge.start(); demo = true } }
    /// the last recording, kept until the next one
    private(set) var last: URL? = Model.kept().first
    var trouble = ""
    func record() { trouble = ""; engine.record(); Task { [weak self] in while let self, let since = engine.records { if Date().timeIntervalSince(since) > Recording.most { keep(example: demo) } else { try? await Task.sleep(for: .seconds(1)) } } } }
    func keep() { keep(example: demo) }
    private func keep(example: Bool) {
        guard let t = engine.recorded() else { return }; guard !t.isEmpty else { trouble = word("Es kamen keine Werte", "No values came"); return }
        let de = word("de", "en") == "de", old = Model.kept(), to = Model.folder.appendingPathComponent(t.name(example: example, german: de))
        do { try FileManager.default.createDirectory(at: Model.folder, withIntermediateDirectories: true); try Data(t.table(german: de, title: \.name, unit: \.unit).utf8).write(to: to, options: .atomic); for f in old where f.lastPathComponent != to.lastPathComponent { try? FileManager.default.removeItem(at: f) }; last = to } catch { trouble = error.localizedDescription }
    }
    private static let folder = URL.applicationSupportDirectory.appendingPathComponent("recordings")
    private static func kept() -> [URL] { ((try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)) ?? []).filter { $0.pathExtension == "csv" }.sorted { $0.lastPathComponent > $1.lastPathComponent } }
    func begin() { begun = true; UserDefaults.standard.set(true, forKey: "begun"); go() }
    private func go() { adapter.start(); bridge.start() }
}

extension Color { static let accent = Color(red: 0.96, green: 0, blue: 0.13), faint = Color(white: 0.6), line = Color(white: 0.24) }
/// German or English, as the MMI's menus
func word(_ de: String, _ en: String) -> String { Locale.preferredLanguages.first?.hasPrefix("de") == true ? de : en }
