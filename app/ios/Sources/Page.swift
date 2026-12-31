import SwiftUI
import WebKit

/**
 * The customizer's page out of the phone itself (Web.swift), at mmi://app/. That is why it is quick: Safari runs a page that comes from the car (http) without its
 * JavaScript compiler, and so would a web view here; a page of the app's own has it. What is not in the app (/original/, /look/, /install ...) goes to the car.
 */
final class Files: NSObject, WKURLSchemeHandler {
    static let types = ["html": "text/html; charset=utf-8", "js": "text/javascript; charset=utf-8", "css": "text/css; charset=utf-8", "json": "application/json",
                        "woff2": "font/woff2", "png": "image/png", "jpg": "image/jpeg", "svg": "image/svg+xml", "txt": "text/plain; charset=utf-8"]
    private let root: URL                                    // of the version that was there when the page was opened
    private let disk = DispatchQueue(label: "files", attributes: .concurrent)
    init(root: URL) { self.root = root }
    /// what the page may read besides: files chosen in the app
    var given: [String: Data] = [:]
    private var open: [ObjectIdentifier: URLSessionTask?] = [:]           // a task that was stopped must not be answered

    func webView(_ w: WKWebView, start task: WKURLSchemeTask) {
        let id = ObjectIdentifier(task), url = task.request.url!; open[id] = .some(nil)
        guard let r = url.path.range(of: "/web/") else { return toCar(task, id) }
        if let d = given[String(url.path[r.upperBound...])] { open.removeValue(forKey: id); return answer(task, url, 200, "application/octet-stream", d) }
        let file = root.appendingPathComponent(String(url.path[r.upperBound...])).standardizedFileURL
        disk.async { [self] in
            let data = file.path.hasPrefix(root.path + "/") ? try? Data(contentsOf: file) : nil
            DispatchQueue.main.async { [self] in
                guard open.removeValue(forKey: id) != nil else { return }
                answer(task, url, data == nil ? 404 : 200, Files.types[file.pathExtension] ?? "application/octet-stream", data ?? Data())
            }
        }
    }
    func webView(_ w: WKWebView, stop task: WKURLSchemeTask) { if let t = open.removeValue(forKey: ObjectIdentifier(task)) { t?.cancel() } }

    private func answer(_ task: WKURLSchemeTask, _ url: URL, _ status: Int, _ type: String, _ data: Data) {
        task.didReceive(HTTPURLResponse(url: url, statusCode: status, httpVersion: "HTTP/1.1", headerFields: ["Content-Type": type, "Content-Length": "\(data.count)", "Cache-Control": "no-store"])!)
        task.didReceive(data); task.didFinish()
    }
    private func toCar(_ task: WKURLSchemeTask, _ id: ObjectIdentifier) {
        let url = task.request.url!, there = { [self] in open[id] != nil }
        let t = Car.shared.ask(task.request, head: { h in
            guard there() else { return }
            var f = ["Cache-Control": "no-store"]; for k in ["Content-Type", "Content-Length"] { f[k] = h.value(forHTTPHeaderField: k) }
            task.didReceive(HTTPURLResponse(url: url, statusCode: h.statusCode, httpVersion: "HTTP/1.1", headerFields: f)!)
        }, data: { if there() { task.didReceive($0) } }, end: { [self] e in
            guard open.removeValue(forKey: id) != nil else { return }
            if let e { task.didFailWithError(e) } else { task.didFinish() }
        })
        if there() { open[id] = .some(t) }
    }
}

@MainActor enum Page {
    // the folder's name as on the page of the test versions: worker.js then has the MMI show what the car says about its lamps
    static func start(_ inCar: Bool) -> URL { URL(string: "mmi://app/develop/web/index.html" + (inCar ? "?car" : ""))! }
    /// one of ../Shared's scripts goes into the page and tells what it knows
    static func put(_ script: String, into c: WKWebViewConfiguration, heard: @escaping (String) -> Void) {
        let code = (try? String(contentsOf: Bundle.main.resourceURL!.appendingPathComponent("Shared/\(script).js"), encoding: .utf8)) ?? ""
        c.userContentController.addUserScript(WKUserScript(source: "window.nativeLang = '\(word("de", "en"))';\n" + code, injectionTime: .atDocumentEnd, forMainFrameOnly: true)); c.userContentController.add(Ear(heard), name: "look")
    }
    private final class Ear: NSObject, WKScriptMessageHandler { let heard: (String) -> Void; init(_ heard: @escaping (String) -> Void) { self.heard = heard }; func userContentController(_ u: WKUserContentController, didReceive m: WKScriptMessage) { if let s = m.body as? String { heard(s) } } }
    static func settings(_ g: Guide) -> WKWebViewConfiguration { let c = WKWebViewConfiguration(); c.setURLSchemeHandler(g.files, forURLScheme: "mmi"); c.allowsInlineMediaPlayback = true; return c }
    static func view(_ c: WKWebViewConfiguration, _ g: Guide) -> WKWebView {
        let w = WKWebView(frame: .zero, configuration: c); w.navigationDelegate = g; w.uiDelegate = g; w.allowsBackForwardNavigationGestures = true
        w.isOpaque = false; w.backgroundColor = UIColor(Color.ground); w.scrollView.backgroundColor = UIColor(Color.ground)
        #if DEBUG
        w.isInspectable = true
        #endif
        return w
    }
}

final class Guide: NSObject, WKNavigationDelegate, WKUIDelegate, WKDownloadDelegate {
    let files = Files(root: MainActor.assumeIsolated { Web.shared.folder }), leave: () -> Void
    private var saved: [ObjectIdentifier: URL] = [:]
    init(leave: @escaping () -> Void) { self.leave = leave }

    func webView(_ w: WKWebView, decidePolicyFor a: WKNavigationAction, decisionHandler go: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = a.request.url else { return go(.cancel) }
        if a.shouldPerformDownload { return go(.download) }
        if url.scheme == "mmi", url.path == "/" || url.path.isEmpty { go(.cancel); return leave() }
        if url.scheme == "http" || url.scheme == "https" { go(.cancel); UIApplication.shared.open(url); return }
        go(.allow)
    }
    func webView(_ w: WKWebView, createWebViewWith c: WKWebViewConfiguration, for a: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = a.request.url, url.scheme == "https" { UIApplication.shared.open(url) }
        return nil
    }
    #if DEBUG
    /// for tests in the simulator: runs the JavaScript of the file JS in the page and writes what it says to OUT
    func webView(_ w: WKWebView, didFinish n: WKNavigation!) {
        let e = ProcessInfo.processInfo.environment
        guard let js = e["JS"], let out = e["OUT"], let code = try? String(contentsOfFile: js, encoding: .utf8) else { return }
        w.callAsyncJavaScript(code, arguments: [:], in: nil, in: .page) { r in
            var text = ""; switch r { case .success(let v): text = "\(v)"; case .failure(let x): text = "ERROR \(x)" }
            try? text.write(toFile: out, atomically: true, encoding: .utf8)
        }
    }
    #endif
    /// the phone was short of memory: the page starts again. Its settings are kept
    func webViewWebContentProcessDidTerminate(_ w: WKWebView) { w.reload() }

    // a finished package, a report, a picture: into the share sheet, from where it can go to Files
    func webView(_ w: WKWebView, navigationAction: WKNavigationAction, didBecome d: WKDownload) { d.delegate = self }
    func webView(_ w: WKWebView, navigationResponse: WKNavigationResponse, didBecome d: WKDownload) { d.delegate = self }
    func download(_ d: WKDownload, decideDestinationUsing r: URLResponse, suggestedFilename name: String, completionHandler go: @escaping (URL?) -> Void) {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let to = folder.appendingPathComponent(name); saved[ObjectIdentifier(d)] = to; go(to)
    }
    func downloadDidFinish(_ d: WKDownload) {
        guard let file = saved.removeValue(forKey: ObjectIdentifier(d)) else { return }
        let s = UIActivityViewController(activityItems: [file], applicationActivities: nil); s.popoverPresentationController?.sourceView = top?.view; top?.present(s, animated: true)
    }
    func download(_ d: WKDownload, didFailWithError e: Error, resumeData: Data?) { saved.removeValue(forKey: ObjectIdentifier(d)); say(e.localizedDescription) {} }

    // the page's questions
    func webView(_ w: WKWebView, runJavaScriptAlertPanelWithMessage m: String, initiatedByFrame f: WKFrameInfo, completionHandler done: @escaping () -> Void) { say(m, done) }
    func webView(_ w: WKWebView, runJavaScriptConfirmPanelWithMessage m: String, initiatedByFrame f: WKFrameInfo, completionHandler done: @escaping (Bool) -> Void) {
        guard let top else { return done(false) }
        let a = UIAlertController(title: nil, message: m, preferredStyle: .alert)
        a.addAction(UIAlertAction(title: word("Abbrechen", "Cancel"), style: .cancel) { _ in done(false) }); a.addAction(UIAlertAction(title: "OK", style: .default) { _ in done(true) })
        top.present(a, animated: true)
    }
    private func say(_ m: String, _ done: @escaping () -> Void) {
        guard let top else { return done() }
        let a = UIAlertController(title: nil, message: m, preferredStyle: .alert); a.addAction(UIAlertAction(title: "OK", style: .default) { _ in done() }); top.present(a, animated: true)
    }
    private var top: UIViewController? {
        var v = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow?.rootViewController }.first
        while let next = v?.presentedViewController { v = next }
        return v
    }
}
