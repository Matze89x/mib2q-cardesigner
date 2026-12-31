import Foundation
import Network

/// The adapter's place in the MMI's Wi-Fi. The MMI connects to the phone (its firewall lets that out); so that it knows where, the phone says so on a few UDP ports that the firewall lets in.
@MainActor public final class Bridge {
    public static let ports: ClosedRange<UInt16> = 49153...49162
    private let engine: Engine, port: UInt16, target: () -> String?; private var listener: NWListener?, client: NWConnection?, call: Task<Void, Never>?, line = ""
    /// target: where the MMI is, nil while the phone is not in its Wi-Fi
    public init(engine: Engine, port: UInt16 = 35000, target: @escaping @MainActor () -> String? = Bridge.mmi) { self.engine = engine; self.port = port; self.target = target }

    public func start() {
        guard listener == nil else { return }
        let tcp = NWProtocolTCP.Options(); tcp.noDelay = true; let p = NWParameters(tls: nil, tcp: tcp); p.allowLocalEndpointReuse = true
        do { let l = try NWListener(using: p, on: NWEndpoint.Port(rawValue: port)!); listener = l
            l.stateUpdateHandler = { [weak self] s in MainActor.assumeIsolated { if case .failed(let e) = s { self?.engine.note("listener: \(e)"); self?.listener = nil } } }
            l.newConnectionHandler = { [weak self] c in MainActor.assumeIsolated { self?.take(c) } }; l.start(queue: .main)
        } catch { engine.note("listener: \(error)") }
        call = Task { [weak self] in while !Task.isCancelled { guard let self else { return }; if self.listener == nil { self.call = nil; self.start(); return }; if self.client == nil, let to = self.target() { Bridge.say("a4obd \(self.port)", to: to) }; try? await Task.sleep(for: .seconds(2)) } }
    }
    public func stop() { call?.cancel(); call = nil; listener?.cancel(); listener = nil; drop() }

    /// one at a time, the newest counts: an MMI that has started anew leaves its old connection behind
    private func take(_ c: NWConnection) {
        drop(); client = c; line = ""; engine.mmi(true)
        c.stateUpdateHandler = { [weak self, weak c] s in MainActor.assumeIsolated { guard let self, let c, c === self.client else { return }; switch s { case .failed, .cancelled: self.drop(); default: break } } }
        c.start(queue: .main); listen(c)
    }
    private func drop() { guard let c = client else { return }; client = nil; c.cancel(); engine.mmi(false) }
    private func listen(_ c: NWConnection) {
        c.receive(minimumIncompleteLength: 1, maximumLength: 512) { [weak self] d, _, end, e in MainActor.assumeIsolated {
            guard let self, c === self.client else { return }; if e != nil || end { self.drop(); return }
            self.line += String(decoding: d ?? Data(), as: UTF8.self); if self.line.count > 200 { self.drop(); return }
            Task { @MainActor in
                while let i = self.line.firstIndex(of: "\r") { let q = self.line[..<i].filter { !$0.isWhitespace }.uppercased(); self.line = String(self.line[self.line.index(after: i)...])
                    do { let a = try await self.engine.pass(q); guard c === self.client else { return }; c.send(content: Data((a + ">").utf8), completion: .idempotent) } catch { if c === self.client { self.drop() }; return } }
                if c === self.client { self.listen(c) }
            }
        } }
    }

    /// The MMI's Wi-Fi has the same addresses in every car: 10.173.189.x, the MMI itself is 1. Nowhere else the phone says anything
    public static func mmi() -> String? {
        var list: UnsafeMutablePointer<ifaddrs>?; guard getifaddrs(&list) == 0 else { return nil }; defer { freeifaddrs(list) }
        for i in sequence(first: list, next: { $0?.pointee.ifa_next }) { guard let i, let a = i.pointee.ifa_addr, a.pointee.sa_family == UInt8(AF_INET) else { continue }
            let n = a.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { UInt32(bigEndian: $0.pointee.sin_addr.s_addr) }; if n >> 8 == 0x0AADBD { return "10.173.189.1" } }
        return nil
    }
    static func say(_ s: String, to host: String) {
        let f = socket(AF_INET, SOCK_DGRAM, 0); guard f >= 0 else { return }; defer { close(f) }
        for p in ports { var a = sockaddr_in(); a.sin_family = sa_family_t(AF_INET); a.sin_len = UInt8(MemoryLayout<sockaddr_in>.size); a.sin_port = p.bigEndian; inet_pton(AF_INET, host, &a.sin_addr)
            _ = withUnsafePointer(to: &a) { $0.withMemoryRebound(to: sockaddr.self, capacity: 1) { sendto(f, s, s.utf8.count, 0, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) } } }
    }
}
