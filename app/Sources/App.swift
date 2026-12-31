import ObdCore
import SwiftUI

@MainActor @Observable final class Model {
    let engine = Engine(), adapter: Adapter
    @ObservationIgnored private(set) var bridge: Bridge!
    var demo = false { didSet { guard demo != oldValue else { return }; engine.end(); if demo { engine.begin(Demo()) } else { adapter.start(); if adapter.state == .connected { engine.begin(adapter) } } } }
    var begun = UserDefaults.standard.bool(forKey: "begun")
    init() { adapter = Adapter(engine: engine); bridge = Bridge(engine: engine); adapter.changed = { [weak self] there in guard let self, !demo else { return }; if there { engine.begin(adapter) } else { engine.end() } }; if begun { go() }; if CommandLine.arguments.contains("-demo") { begun = true; bridge.start(); demo = true } }
    func begin() { begun = true; UserDefaults.standard.set(true, forKey: "begun"); go() }
    private func go() { adapter.start(); bridge.start() }
}

@main struct ObdApp: App {
    @State private var model = Model()
    @Environment(\.scenePhase) private var phase
    var body: some Scene { WindowGroup { Group { if model.begun { MainView() } else { WelcomeView() } }.environment(model).preferredColorScheme(.dark).tint(.accent).onChange(of: phase, initial: true) { model.engine.front = phase != .background } } }
}

extension Color { static let accent = Color(red: 0.96, green: 0, blue: 0.13), faint = Color(white: 0.55), line = Color(white: 0.16) }
/// German or English, as the MMI's menus
func word(_ de: String, _ en: String) -> String { Locale.preferredLanguages.first?.hasPrefix("de") == true ? de : en }
