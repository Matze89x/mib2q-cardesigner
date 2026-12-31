import Foundation
import Observation

/// Between the adapter and the MMI. Only the app asks the adapter; the MMI, which thinks it speaks with an ELM327, is told what the app knows. So the two never get in each other's way: finding
/// the car can take longer than the MMI waits for an answer (seen in an A4 with v1.10-beta9).
@MainActor @Observable public final class Engine {
    public enum Car: Sendable { case unknown, silent, answers }
    public private(set) var car = Car.unknown
    public private(set) var values: [Reading: Double] = [:]
    public private(set) var most: [Reading: Double] = [:]
    public private(set) var can: Set<Int> = []
    public private(set) var mmi = false
    @ObservationIgnored public private(set) var log: [String] = []
    @ObservationIgnored public private(set) var refused = 0
    @ObservationIgnored private var heard: [Reading: Date] = [:]
    @ObservationIgnored private var raw: [Reading: String] = [:]
    @ObservationIgnored private var link: ElmLink?
    @ObservationIgnored private var work: Task<Void, Never>?
    @ObservationIgnored private var ready = false
    /// is the app on the screen? If not, a parked car is left in peace: see rest()
    @ObservationIgnored public var front = true
    @ObservationIgnored private var silentSince: Date?
    @ObservationIgnored private let start = Date()
    public init() {}

    public func note(_ s: String) { let line = String(format: "%7.1f  ", Date().timeIntervalSince(start)) + s; log.append(line); if log.count > 600 { log.removeFirst(100) } }

    public func begin(_ l: ElmLink) { end(); link = l; note("adapter connected"); work = Task { [weak self] in while !Task.isCancelled { guard let self else { return }; await self.turn() } } }
    public func end() { work?.cancel(); work = nil; if link != nil { note("adapter gone") }; link = nil; ready = false; car = .unknown; forget() }
    public func forgetMost() { most = values }
    private func forget() { values = [:]; heard = [:]; raw = [:] }

    /// the MMI is there or has gone
    public func mmi(_ there: Bool) { guard there != mmi else { return }; mmi = there; note(there ? "MMI connected" : "MMI gone") }
    /// a question of the MMI's: answered as the adapter would, from what the app knows. Nothing of it goes to the car
    public func pass(_ q: String) async throws -> String {
        guard Elm.allowed(q) else { refused += 1; note("refused: " + q.prefix(20)); return "?\r" }
        guard link != nil else { throw LinkError.gone }
        switch q {
        case "ATZ", "ATI": return "ELM327 v1.5\r"
        case "ATDPN": return "A6\r"
        case "ATRV": return values[.voltage].map { String(format: "%.1fV\r", $0) } ?? "?\r"
        default: if q.hasPrefix("AT") { return "OK\r" }
        }
        let p = Int(q.dropFirst(2), radix: 16) ?? 0
        if p % 0x20 == 0 {
            let until = Date() + 12                          // the MMI waits 15 seconds for the first list; meanwhile the app may still be looking for the car
            while !ready, car != .silent, link != nil, Date() < until { try? await Task.sleep(for: .milliseconds(100)) }
            guard ready else { return p == 0 ? "UNABLE TO CONNECT\r" : "NO DATA\r" }
            var b = [0, 0, 0, 0]; for x in Reading.allCases.compactMap(\.pid) where can.contains(x) { if x > p + 0x20 { b[3] |= 1 } else if x > p { b[(x - p - 1) / 8] |= 0x80 >> ((x - p - 1) % 8) } }
            return b == [0, 0, 0, 0] && p > 0 ? "NO DATA\r" : "41" + Elm.hex(p) + b.map(Elm.hex).joined() + "\r"
        }
        old(); return Reading.allCases.first { $0.pid == p }.flatMap { raw[$0] }.map { "41" + Elm.hex(p) + $0 + "\r" } ?? "NO DATA\r"
    }

    private func turn() async {
        old()
        do { if ready { silentSince = nil; try await ask() } else if try await rest() { return } else { try await setUp() } }
        catch LinkError.gone { try? await Task.sleep(for: .seconds(1)) }
        catch { ready = false; note("no answer"); try? await Task.sleep(for: .seconds(2)) }
    }
    /// The car does not answer and nobody looks: then only the adapter is asked for the voltage, nothing goes to the car, so that it can sleep. Over 13 V its engine runs. After ten minutes not even that:
    /// iOS then lays the app to rest until the adapter comes back or the app is opened
    private func rest() async throws -> Bool {
        guard car == .silent, !front, !mmi else { silentSince = nil; return false }
        let since = silentSince ?? Date(); if silentSince == nil { silentSince = since; note("resting") }
        if Date().timeIntervalSince(since) > 600 { try? await Task.sleep(for: .seconds(30)); return true }
        _ = try await own("ATRV"); if let v = values[.voltage], v > 13 { return false }; try? await Task.sleep(for: .seconds(4)); return true
    }
    private func own(_ q: String, _ timeout: TimeInterval = 5) async throws -> String {
        guard let link, !Task.isCancelled else { throw LinkError.gone }; let a = Elm.clean(try await link.ask(q, timeout: timeout), question: q); read(q, a); return a
    }
    /// the car's list of what it can, from this number on; a broken answer is asked for again
    private func tells(_ from: Int) async throws -> Bool { for _ in 0..<3 where Elm.bytes(try await own("01" + Elm.hex(from)), pid: from, count: 4) != nil { return true }; return false }
    private func setUp() async throws {
        note("adapter " + (try await own("ATZ"))); for q in ["ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"] { _ = try await own(q) }
        _ = try await own("ATRV"); can = []; let first = try await own("0100", 20)
        guard Elm.bytes(first, pid: 0, count: 4) != nil else { car = .silent; forget(); note("no car: " + first); try await Task.sleep(for: .seconds(4)); return }
        // Only the engine is asked, else the gearbox answers too, and maybe first. If the engine does not answer to its own address, everybody is asked, and everything they can counts
        let p = try await own("ATDPN"), everybody = can; note("protocol \(p): " + first.replacingOccurrences(of: "\r", with: " | ")); can = []
        if let (engine, all) = p.hasSuffix("6") ? ("7E0", "7DF") : p.hasSuffix("7") ? ("DA10F1", "DB33F1") : nil { _ = try await own("ATSH" + engine); if try await !tells(0) { note("the engine does not answer to \(engine)"); _ = try await own("ATSH" + all); can = everybody } }
        for from in stride(from: 0, to: 0xE0, by: 0x20) { guard try await tells(from), can.contains(from + 0x20) else { break } }
        dash = false; if !can.contains(Reading.oil.pid!) && p.hasSuffix("6") { dash = try await instruments(); note(dash ? "oil from the instruments" : "no oil from the instruments"); if dash { can.insert(Reading.oil.pid!) } }
        note("car can " + can.sorted().map(Elm.hex).joined(separator: " ")); ready = !can.isEmpty
    }
    /// Few engines tell the oil by the standard value, but Audi's instruments know it (seen with other programs in an A4 and an S3): one question that only reads, to their own address, and back to the engine
    @ObservationIgnored private var dash = false
    @ObservationIgnored private var asked = Date.distantPast
    private func instruments() async throws -> Bool {
        asked = Date(); _ = try await own("ATSH714"); _ = try await own("ATCRA77E"); let a = try await own("22202F"); _ = try await own("ATAR"); _ = try await own("ATSH7E0")
        guard let l = a.split(separator: "\r").first(where: { $0.hasPrefix("62202F") && $0.count >= 8 }), let b = Int(l.dropFirst(6).prefix(2), radix: 16) else { return false }
        if b > 18 && b < 255 { raw[.oil] = Elm.hex(b - 18); set(.oil, Double(b) - 58) }   // 0: not known yet. raw is what the standard value would be: °C + 40
        return true
    }
    @ObservationIgnored private var round = 0
    @ObservationIgnored private var quiet = 0
    private func ask() async throws {
        // the ignition moves the quickest: every other question is for it. Manifold pressure and engine speed the MMI knows by itself
        let all = Reading.allCases.filter { $0 != .timing && ($0.pid.map(can.contains) ?? true) && !(mmi && ($0 == .boost || $0 == .rpm)) }; round += 1
        let r = can.contains(0x0E) && round % 2 == 0 ? .timing : all[round / (can.contains(0x0E) ? 2 : 1) % all.count]
        if r == .oil && dash { if Date().timeIntervalSince(asked) > 3 { _ = try await instruments() }; return }
        let a = try await own(r.question)
        if let p = r.pid { if Elm.bytes(a, pid: p, count: r.length) != nil { quiet = 0 } else { quiet += 1; if quiet >= 12 { quiet = 0; ready = false; car = .silent; forget(); note("car silent: " + a) } } }
        try await Task.sleep(for: .milliseconds(30))
    }
    /// what an answer says
    private func read(_ q: String, _ a: String) {
        if q == "ATRV" { if let v = Double(a.hasSuffix("V") ? String(a.dropLast()) : a) { set(.voltage, v) }; return }
        guard q.hasPrefix("01"), let p = Int(q.dropFirst(2), radix: 16) else { return }
        if p % 0x20 == 0 { for b in Elm.every(a, pid: p, count: 4) { car = .answers; for i in 0..<32 where b[i / 8] & 0x80 >> (i % 8) != 0 { can.insert(p + i + 1) } } }
        if let r = Reading.allCases.first(where: { $0.pid == p }), let b = Elm.bytes(a, pid: p, count: r.length) { car = .answers; raw[r] = b.map(Elm.hex).joined(); set(r, r.number(b)) }
    }
    private func set(_ r: Reading, _ v: Double) { values[r] = v; heard[r] = Date(); most[r] = max(most[r] ?? v, v) }
    /// nothing old stays on the screen
    private func old() { for (r, t) in heard where Date().timeIntervalSince(t) > 6 { heard[r] = nil; values[r] = nil; raw[r] = nil } }

    public var report: String { "MMI OBD\ncan: " + can.sorted().map(Elm.hex).joined(separator: " ") + "\n" + Reading.allCases.map { "\($0): \(values[$0].map { String(format: "%.2f", $0) } ?? "-"), max \(most[$0].map { String(format: "%.2f", $0) } ?? "-")" }.joined(separator: "\n") + "\n\n" + log.joined(separator: "\n") + "\n" }
}
