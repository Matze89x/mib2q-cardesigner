import Foundation

/// An adapter that is not there, in a car that is made up: to see the app and the way to the MMI without one
@MainActor public final class Demo: ElmLink {
    private let t0 = Date(); public init() {}
    public func ask(_ line: String, timeout: TimeInterval) async throws -> String {
        try await Task.sleep(for: .milliseconds(40)); let t = Date().timeIntervalSince(t0); func one(_ v: Double) -> String { Elm.hex(max(0, min(255, Int(v)))) }
        switch line {
        case "ATZ": return "ELM327 v1.5\r\r"; case "ATRV": return String(format: "%.1fV\r\r", 14.1 + 0.1 * sin(t / 5)); case "ATDPN": return "A6\r\r"
        case "0100": return "41 00 BE 3F A8 13\r\r"; case "0120": return "41 20 80 00 00 01\r\r"; case "0140": return "41 40 40 00 00 10\r\r"
        case "010F": return "41 0F \(one(40 + 31 + 9 * sin(t / 7)))\r\r"; case "0105": return "41 05 \(one(40 + min(92, 70 + t / 2)))\r\r"; case "015C": return "41 5C \(one(40 + min(101, 64 + t / 2)))\r\r"
        case "010E": return "41 0E \(one(128 + 2 * (15 + 12 * sin(t * 1.1))))\r\r"; case "010B": return "41 0B \(one(130 + 95 * sin(t / 3)))\r\r"
        case "010C": let r = Int(4 * (2600 + 1500 * sin(t / 3))); return "41 0C \(Elm.hex(r / 256)) \(Elm.hex(r % 256))\r\r"
        case "010D": return "41 0D \(one(70 + 40 * sin(t / 3)))\r\r"; case "0110": let g = Int(100 * (90 + 70 * sin(t / 3))); return "41 10 \(Elm.hex(g / 256)) \(Elm.hex(g % 256))\r\r"
        default: return line.hasPrefix("AT") ? "OK\r\r" : "NO DATA\r\r"
        }
    }
}
