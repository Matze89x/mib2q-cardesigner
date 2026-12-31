import SwiftUI

/**
 * The customizer's page, which comes with the app, and whether there is a newer app on GitHub: there is one version for both. iOS does not let an app replace itself, so the
 * button leads to the release with the new IPA.
 */
@MainActor final class Web: ObservableObject {
    static let shared = Web()
    static let project = "wrngwrld/mmi-car-customizer"
    enum State: Equatable { case asking, offline, current, there(String) }
    @Published var state = State.asking
    let version = (try? String(contentsOf: Bundle.main.resourceURL!.appendingPathComponent("web-version.txt"), encoding: .utf8))?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    let folder = Bundle.main.resourceURL!.appendingPathComponent("web").standardizedFileURL
    /// test versions too: as long as nobody has chosen, if this is one
    var betas: Bool {
        get { UserDefaults.standard.object(forKey: "betas") as? Bool ?? (Version(version)?.beta != nil) }
        set { objectWillChange.send(); UserDefaults.standard.set(newValue, forKey: "betas"); Task { await look() } }
    }
    private let net: URLSession = { let c = URLSessionConfiguration.ephemeral; c.timeoutIntervalForRequest = 20; c.requestCachePolicy = .reloadIgnoringLocalCacheData; return URLSession(configuration: c) }()

    private init() {
        // up to v1.10-beta11 the page was updated without the app
        UserDefaults.standard.removeObject(forKey: "page"); try? FileManager.default.removeItem(at: FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("page"))
    }

    private struct Release: Decodable { struct Asset: Decodable { let name: String }; let tag_name: String, draft: Bool, assets: [Asset] }
    /// is there a newer version? Only one that has its IPA: that comes a few minutes after the release
    func look() async {
        state = .asking
        for attempt in 0..<3 {                               // the internet in a car comes and goes
            if attempt > 0 { try? await Task.sleep(for: .seconds(4)) }
            #if DEBUG
            if ProcessInfo.processInfo.environment["OFFLINE"] != nil { continue }
            #endif
            guard let (d, r) = try? await net.data(from: URL(string: "https://api.github.com/repos/\(Web.project)/releases?per_page=30")!), (r as? HTTPURLResponse)?.statusCode == 200, let all = try? JSONDecoder().decode([Release].self, from: d) else { continue }
            let mine = Version(version) ?? .none
            let best = all.filter { !$0.draft && $0.assets.contains { $0.name.hasSuffix(".ipa") } }.compactMap { Version($0.tag_name) }.filter { $0 > mine && (betas || $0.beta == nil) }.max()
            state = best.map { .there($0.name) } ?? .current; return
        }
        state = .offline
    }
}

/// v1.9, v1.9.1, v1.9-beta20 (before v1.9), and what git says between two of them: v1.9-beta20-3-g1234567
struct Version: Comparable {
    let name: String, numbers: [Int], beta: Int?
    static let none = Version(name: "", numbers: [0], beta: 0)
    init?(_ s: String) {
        guard let m = s.wholeMatch(of: /(v(\d+(?:\.\d+)*)(?:-beta(\d+))?)(?:-\d+-g[0-9a-f]+)?(?:-dirty)?/) else { return nil }
        name = String(m.1); numbers = m.2.split(separator: ".").compactMap { Int($0) }; beta = m.3.flatMap { Int($0) }
    }
    private init(name: String, numbers: [Int], beta: Int?) { self.name = name; self.numbers = numbers; self.beta = beta }
    private var key: [Int] { (0..<4).map { $0 < numbers.count ? numbers[$0] : 0 } + [beta ?? .max] }
    static func < (a: Version, b: Version) -> Bool { a.key.lexicographicallyPrecedes(b.key) }
    static func == (a: Version, b: Version) -> Bool { a.key == b.key }
}

/// on the first screen: a newer version, if there is one
struct Newer: View {
    @ObservedObject private var web = Web.shared
    var body: some View {
        if case .there(let v) = web.state {
            VStack(alignment: .leading, spacing: 12) {
                Text(word("Update verfügbar", "Update available")).font(.title2.bold())
                Text(word("\(v)\(Version(v)?.beta != nil ? ", eine Testversion," : "") ist da, hier läuft \(web.version). iOS lässt eine App sich nicht selbst ersetzen: Beim Release liegt die neue IPA, installiere sie wie diese App über die alte. Einstellungen und Dateien bleiben.", "\(v)\(Version(v)?.beta != nil ? ", a test version," : "") is there, this is \(web.version). iOS does not let an app replace itself: the new IPA is with the release, install it over this app the way you installed this one. Your settings and files stay.")).foregroundStyle(.secondary)
                Link(destination: URL(string: "https://github.com/\(Web.project)/releases/tag/\(v)")!) { Text(word("Zum Release", "Open the release")).bold().frame(maxWidth: .infinity).padding(.vertical, 6) }.buttonStyle(.borderedProminent)
            }.card()
        }
    }
}
/// and below everything: which version this is
struct Current: View {
    @ObservedObject private var web = Web.shared
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Version \(web.version.isEmpty ? "?" : web.version). " + (web.state == .asking ? word("Sucht nach Updates …", "Looking for updates …") : web.state == .offline ? word("GitHub war für die Update-Suche nicht erreichbar.", "GitHub was not reached to look for updates.") : web.state == .current ? word("Sie ist aktuell.", "It is up to date.") : "")).accessibilityIdentifier("version")
            Toggle(word("Testversionen anbieten", "Offer test versions"), isOn: Binding(get: { web.betas }, set: { web.betas = $0 })).tint(.green)
        }.font(.footnote).foregroundStyle(.secondary).task { await web.look() }
    }
}
