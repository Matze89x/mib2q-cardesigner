import CryptoKit
import SwiftUI

/**
 * The customizer's page: the one that came with the app, or a newer one from GitHub. iOS does not let an app replace itself, but nearly everything is in the
 * page (designs, cars, building a look), and that can be fetched, as the Wi-Fi card does it. A page that needs something new of the app itself says so in
 * app/ios/needs.txt: then the app has to be installed again.
 */
@MainActor final class Web: ObservableObject {
    static let shared = Web()
    static let app = 1                                       // what app/ios/needs.txt is compared with: one more when a page needs new Swift code
    static let project = "wrngwrld/mmi-car-customizer"
    private static let kept = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("page")
    static let own = (try? String(contentsOf: Bundle.main.resourceURL!.appendingPathComponent("web-version.txt"), encoding: .utf8))?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""

    enum State: Equatable { case asking, offline, current, there(String), needsApp(String), loading(String), failed(String, String) }
    @Published var state = State.asking
    @Published private(set) var version = Web.own
    /// test versions too: as long as nobody has chosen, if this is one
    var betas: Bool {
        get { UserDefaults.standard.object(forKey: "betas") as? Bool ?? (Version(version)?.beta != nil) }
        set { UserDefaults.standard.set(newValue, forKey: "betas"); Task { await look() } }
    }
    var fetched: Bool { version != Web.own }
    /// where the page is now
    private(set) var folder = Bundle.main.resourceURL!.appendingPathComponent("web").standardizedFileURL

    private let net: URLSession = {
        let c = URLSessionConfiguration.ephemeral; c.timeoutIntervalForRequest = 20; c.requestCachePolicy = .reloadIgnoringLocalCacheData; c.httpMaximumConnectionsPerHost = 4
        return URLSession(configuration: c)
    }()

    private init() {
        // a fetched page counts only if it is newer than the app's own: the app itself may have been installed anew since
        guard let v = UserDefaults.standard.string(forKey: "page"), let there = Version(v) else { return }
        let f = Web.kept.appendingPathComponent(v).standardizedFileURL
        if there > (Version(Web.own) ?? .none), FileManager.default.fileExists(atPath: f.appendingPathComponent("index.html").path) { version = v; folder = f } else { back() }
    }
    /// the page that came with the app again
    func back() {
        UserDefaults.standard.removeObject(forKey: "page"); try? FileManager.default.removeItem(at: Web.kept)
        version = Web.own; folder = Bundle.main.resourceURL!.appendingPathComponent("web").standardizedFileURL
    }

    private struct Release: Decodable { let tag_name: String, draft: Bool }
    private struct Tree: Decodable { struct Entry: Decodable { let path: String, type: String, sha: String }; let tree: [Entry], truncated: Bool }
    private struct Trouble: LocalizedError { let errorDescription: String? }

    private func get(_ url: String) async throws -> Data {
        #if DEBUG
        let e = ProcessInfo.processInfo.environment
        if e["OFFLINE"] != nil { throw URLError(.notConnectedToInternet) }
        if let b = e["BROKEN"], url.hasSuffix(b) { return Data("broken".utf8) }
        #endif
        let (d, r) = try await net.data(from: URL(string: url)!)
        guard (r as? HTTPURLResponse)?.statusCode == 200 else { throw Trouble(errorDescription: "GitHub answered \((r as? HTTPURLResponse)?.statusCode ?? 0).") }
        return d
    }
    private func raw(_ tag: String, _ path: String) async throws -> Data { try await get("https://raw.githubusercontent.com/\(Web.project)/\(tag)/\(path)") }

    /// is there a newer version?
    func look() async {
        if case .loading = state { return }
        state = .asking
        for attempt in 0..<3 {                               // the internet in a car comes and goes
            if attempt > 0 { try? await Task.sleep(for: .seconds(4)) }
            guard let d = try? await get("https://api.github.com/repos/\(Web.project)/releases?per_page=30"), let all = try? JSONDecoder().decode([Release].self, from: d) else { continue }
            let mine = Version(version) ?? .none, best = all.filter { !$0.draft }.compactMap { Version($0.tag_name) }.filter { $0 > mine && (betas || $0.beta == nil) }.max()
            guard let best else { state = .current; return }
            // no such file: from before there was one
            let needs = (try? await raw(best.name, "app/ios/needs.txt")).flatMap { Int(String(decoding: $0, as: UTF8.self).trimmingCharacters(in: .whitespacesAndNewlines)) } ?? 1
            state = needs > Web.app ? .needsApp(best.name) : .there(best.name); return
        }
        state = .offline
    }

    /// fetches a version. Every file is compared with its checksum in the project, and only when all are there the app changes to it
    func fetch(_ tag: String) async {
        state = .loading(word("Wird geladen …", "Downloading …"))
        let files = FileManager.default, new = Web.kept.appendingPathComponent("new-" + UUID().uuidString)
        do {
            let t = try JSONDecoder().decode(Tree.self, from: try await get("https://api.github.com/repos/\(Web.project)/git/trees/\(tag)?recursive=1"))
            let list = t.tree.filter { $0.type == "blob" && $0.path.hasPrefix("web/") && !$0.path.split(separator: "/").contains("..") }
            guard !t.truncated, list.contains(where: { $0.path == "web/index.html" }) else { throw Trouble(errorDescription: word("Die Dateiliste ist nicht vollständig.", "The list of files is not complete.")) }
            var done = 0
            for f in list {
                var data: Data?
                for attempt in 0..<3 where data == nil {
                    if attempt > 0 { try? await Task.sleep(for: .seconds(2)) }
                    if let d = try? await raw(tag, f.path.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? f.path), Web.sum(d) == f.sha { data = d }
                }
                guard let data else { throw Trouble(errorDescription: word("\(f.path) kam nicht vollständig an.", "\(f.path) did not arrive whole.")) }
                let to = new.appendingPathComponent(String(f.path.dropFirst(4)))
                try files.createDirectory(at: to.deletingLastPathComponent(), withIntermediateDirectories: true); try data.write(to: to)
                done += 1; state = .loading(word("Datei \(done) von \(list.count)", "Downloading \(done) of \(list.count)"))
            }
            let place = Web.kept.appendingPathComponent(tag)
            try? files.removeItem(at: place); try files.moveItem(at: new, to: place)
            UserDefaults.standard.set(tag, forKey: "page"); version = tag; folder = place.standardizedFileURL
            for old in (try? files.contentsOfDirectory(at: Web.kept, includingPropertiesForKeys: nil)) ?? [] where old.lastPathComponent != tag { try? files.removeItem(at: old) }
            state = .current
        } catch { try? files.removeItem(at: new); state = .failed(tag, error.localizedDescription) }
    }
    /// a file's name in git
    private static func sum(_ d: Data) -> String { var h = Insecure.SHA1(); h.update(data: Data("blob \(d.count)\0".utf8)); h.update(data: d); return h.finalize().map { String(format: "%02x", $0) }.joined() }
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
        switch web.state {
        case .there(let v): offer(word("Update verfügbar", "Update available"), word("\(v)\(Version(v)?.beta != nil ? ", eine Testversion," : "") ist da, hier läuft \(web.version). Etwa 3 MB von GitHub. Einstellungen und Dateien bleiben.", "\(v)\(Version(v)?.beta != nil ? ", a test version," : "") is there, this is \(web.version). About 3 MB from GitHub. Your settings and files stay."), v, word("Aktualisieren", "Update"))
        case .failed(let v, let why): offer(word("Kein Update", "No update"), "\(why) " + word("Es hat sich nichts geändert.", "Nothing has changed."), v, word("Noch einmal", "Try again"))
        case .needsApp(let v): offer(word("Update verfügbar", "Update available"), word("\(v) braucht eine neuere App. iOS lässt eine App sich nicht selbst ersetzen, sie muss neu installiert werden.", "\(v) needs a newer app: iOS does not let an app replace itself, so it has to be installed again."), v, nil)
        case .loading(let s): HStack(spacing: 10) { ProgressView(); Text(s).monospacedDigit() }.frame(maxWidth: .infinity, alignment: .leading).card()
        default: EmptyView()
        }
    }
    private func offer(_ title: String, _ text: String, _ v: String, _ button: String?) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(.title2.bold())
            Text(text).foregroundStyle(.secondary)
            Link(word("Was ist neu?", "What's new"), destination: URL(string: "https://github.com/\(Web.project)/releases/tag/\(v)")!).underline()
            if let button { Button { Task { await web.fetch(v) } } label: { Text(button).bold().frame(maxWidth: .infinity).padding(.vertical, 6) }.buttonStyle(.borderedProminent) }
        }.card()
    }
}
/// and below everything: which version this is
struct Current: View {
    @ObservedObject private var web = Web.shared
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Version \(web.version.isEmpty ? "?" : web.version). " + (web.state == .asking ? word("Sucht nach Updates …", "Looking for updates …") : web.state == .offline ? word("GitHub war für die Update-Suche nicht erreichbar.", "GitHub was not reached to look for updates.") : web.state == .current ? word("Sie ist aktuell.", "It is up to date.") : "")).accessibilityIdentifier("version")
            Toggle(word("Testversionen anbieten", "Offer test versions"), isOn: Binding(get: { web.betas }, set: { web.betas = $0 })).tint(.green)
            if web.fetched { Button(word("Zurück zur Version aus der App (\(Web.own))", "Back to the version that came with the app (\(Web.own))")) { web.back(); Task { await web.look() } }.multilineTextAlignment(.leading).underline() }
        }.font(.footnote).foregroundStyle(.secondary).disabled({ if case .loading = web.state { true } else { false } }())
        .task {
            await web.look()
            #if DEBUG
            // for tests in the simulator
            let e = ProcessInfo.processInfo.environment
            if e["BACK"] != nil { web.back(); await web.look() }
            if e["UPDATE"] != nil, case .there(let v) = web.state { await web.fetch(v) }
            #endif
        }
    }
}
