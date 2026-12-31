import Foundation
import Network
import ObdCore
/// On a Mac: an adapter on TCP (tests' made-up one) in place of the Bluetooth one, the rest as in the app. obdtry ADAPTERPORT|demo LISTENPORT SECONDS
@MainActor final class Tcp: ElmLink {
    let c: NWConnection, a = Asker()
    init(_ port: UInt16) { c = NWConnection(host: "127.0.0.1", port: NWEndpoint.Port(rawValue: port)!, using: .tcp); c.start(queue: .main); more() }
    func more() { c.receive(minimumIncompleteLength: 1, maximumLength: 7) { d, _, end, e in MainActor.assumeIsolated { if let d { self.a.received(d) }; if e == nil && !end { self.more() } else { self.a.fail() } } } }
    func ask(_ line: String, timeout: TimeInterval) async throws -> String { try await a.ask(line, timeout: timeout) { c.send(content: $0, completion: .idempotent) } }
}
let a = CommandLine.arguments
Task { @MainActor in
    let e = Engine(), b = Bridge(engine: e, port: UInt16(a[2])!, target: { "127.0.0.1" }); b.start(); e.begin(a[1] == "demo" ? Demo() : Tcp(UInt16(a[1])!))
    try? await Task.sleep(for: .seconds(Double(a[3])!)); print(e.report, "car \(e.car) mmi \(e.mmi) refused \(e.refused)"); exit(0)
}
RunLoop.main.run()
