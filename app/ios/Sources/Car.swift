import Foundation

/// The script on the MMI (wifi_card/server.py): the PIN, and what the page asks of it
final class Car: NSObject {
    static let shared = Car()
    static let usual = "10.173.189.1:49152"

    /// address and port as the MMI shows them
    var address: String {
        get { UserDefaults.standard.string(forKey: "address") ?? Car.usual }
        set { UserDefaults.standard.set(newValue, forKey: "address") }
    }
    private var key = ""                                    // the server's cookie: this app knows the PIN
    private lazy var session: URLSession = {
        let c = URLSessionConfiguration.ephemeral
        c.allowsCellularAccess = false                      // the car is only in its own Wi-Fi
        c.httpShouldSetCookies = false; c.httpCookieAcceptPolicy = .never; c.httpMaximumConnectionsPerHost = 4
        c.timeoutIntervalForRequest = 60; c.requestCachePolicy = .reloadIgnoringLocalCacheData
        return URLSession(configuration: c, delegate: self, delegateQueue: .main)
    }()
    private var running: [Int: (head: (HTTPURLResponse) -> Void, data: (Data) -> Void, end: (Error?) -> Void)] = [:]

    struct Trouble: LocalizedError { let errorDescription: String? }

    func enter(pin: String) async throws {
        guard let url = URL(string: "http://\(address)/") else { throw Trouble(errorDescription: word("Das ist keine Adresse.", "This is not an address.")) }
        var r = URLRequest(url: url, timeoutInterval: 8); r.httpMethod = "POST"; r.httpBody = Data("pin=\(pin)".utf8)
        r.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        let data: Data, answer: URLResponse
        do { (data, answer) = try await session.data(for: r, delegate: NoRedirect()) } catch {
            throw Trouble(errorDescription: word("Das MMI antwortet nicht. Ist das iPhone im WLAN des Autos, und zeigt das MMI eine PIN? Falls das iPhone nach dem lokalen Netzwerk gefragt hat, muss es erlaubt sein (Einstellungen, Datenschutz, Lokales Netzwerk).", "The MMI does not answer. Is the phone in the car's Wi-Fi, and does the MMI show a PIN? If the phone asked about the local network, the answer has to be yes (Settings, Privacy, Local Network)."))
        }
        let h = answer as? HTTPURLResponse
        if h?.statusCode == 303, let c = h?.value(forHTTPHeaderField: "Set-Cookie"), let first = c.split(separator: ";").first { key = String(first); return }
        throw Trouble(errorDescription: String(decoding: data, as: UTF8.self).contains("Too many") ? word("Zu viele falsche PINs. Bitte das Skript auf dem MMI neu starten.", "Too many wrong PINs. Start the script on the MMI again.") : word("Falsche PIN, bitte noch einmal.", "Wrong PIN, please try again."))
    }

    /// a file of the MMI's, whole
    func get(_ path: String) async -> Data? {
        await withCheckedContinuation { done in
            var all = Data(), ok = false
            _ = ask(URLRequest(url: URL(string: "mmi://app" + path)!), head: { ok = $0.statusCode == 200 }, data: { all.append($0) }, end: { done.resume(returning: $0 == nil && ok ? all : nil) })
        }
    }

    /// passes a request of the page on. What comes back goes on in pieces, so that the page can show how far it is
    func ask(_ request: URLRequest, head: @escaping (HTTPURLResponse) -> Void, data: @escaping (Data) -> Void, end: @escaping (Error?) -> Void) -> URLSessionTask? {
        guard let from = request.url, let to = URL(string: "http://\(address)\(from.path)") else { end(URLError(.badURL)); return nil }
        var r = URLRequest(url: to, timeoutInterval: 180); r.httpMethod = request.httpMethod
        r.setValue(key, forHTTPHeaderField: "Cookie")
        if let t = request.value(forHTTPHeaderField: "Content-Type") { r.setValue(t, forHTTPHeaderField: "Content-Type") }
        if let b = request.httpBody { r.httpBody = b } else if let s = request.httpBodyStream { r.httpBody = Data(reading: s) }
        if r.httpMethod != "GET", r.httpBody == nil { r.httpBody = Data() }
        let t = session.dataTask(with: r); running[t.taskIdentifier] = (head, data, end); t.resume(); return t
    }
}

extension Car: URLSessionDataDelegate {
    func urlSession(_ s: URLSession, dataTask t: URLSessionDataTask, didReceive r: URLResponse, completionHandler go: @escaping (URLSession.ResponseDisposition) -> Void) {
        if let h = r as? HTTPURLResponse { running[t.taskIdentifier]?.head(h) }
        go(.allow)
    }
    func urlSession(_ s: URLSession, dataTask t: URLSessionDataTask, didReceive d: Data) { running[t.taskIdentifier]?.data(d) }
    func urlSession(_ s: URLSession, task t: URLSessionTask, didCompleteWithError e: Error?) { running.removeValue(forKey: t.taskIdentifier)?.end(e) }
    func urlSession(_ s: URLSession, task: URLSessionTask, willPerformHTTPRedirection r: HTTPURLResponse, newRequest: URLRequest, completionHandler go: @escaping (URLRequest?) -> Void) { go(nil) }
}

private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ s: URLSession, task: URLSessionTask, willPerformHTTPRedirection r: HTTPURLResponse, newRequest: URLRequest, completionHandler go: @escaping (URLRequest?) -> Void) { go(nil) }
}

private extension Data {
    init(reading s: InputStream) {
        self.init(); s.open(); defer { s.close() }
        var part = [UInt8](repeating: 0, count: 65536)
        while true { let n = s.read(&part, maxLength: part.count); if n <= 0 { break }; append(part, count: n) }
    }
}
