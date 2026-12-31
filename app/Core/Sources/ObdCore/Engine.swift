import Foundation
import Observation

/// Between the adapter and the MMI. As long as the MMI asks, its questions go through and the answers are read along; else the app asks by itself.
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
    private func forget() { values = [:]; heard = [:] }

    /// the MMI is there or has gone
    public func mmi(_ there: Bool) { guard there != mmi else { return }; mmi = there; ready = false; note(there ? "MMI connected" : "MMI gone") }
    /// a question of the MMI's: the answer as the adapter gave it
    public func pass(_ q: String) async throws -> String {
        guard Elm.allowed(q) else { refused += 1; note("refused: " + q.prefix(20)); return "?\r" }
        guard let link else { throw LinkError.gone }
        let a = try await link.ask(q, timeout: q == "0100" ? 16 : 5); read(q, Elm.clean(a, question: q)); return a
    }

    private func turn() async {
        old()
        if mmi { try? await Task.sleep(for: .milliseconds(500)); return }
        do { if ready { silentSince = nil; try await ask() } else if try await rest() { return } else { try await setUp() } }
        catch LinkError.gone { try? await Task.sleep(for: .seconds(1)) }
        catch { ready = false; note("no answer"); try? await Task.sleep(for: .seconds(2)) }
    }
    /// The car does not answer and nobody looks: then only the adapter is asked for the voltage, nothing goes to the car, so that it can sleep. Over 13 V its engine runs. After ten minutes not even that:
    /// iOS then lays the app to rest until the adapter comes back or the app is opened
    private func rest() async throws -> Bool {
        guard car == .silent, !front else { silentSince = nil; return false }
        let since = silentSince ?? Date(); if silentSince == nil { silentSince = since; note("resting") }
        if Date().timeIntervalSince(since) > 600 { try? await Task.sleep(for: .seconds(30)); return true }
        _ = try await own("ATRV"); if let v = values[.voltage], v > 13 { return false }; try? await Task.sleep(for: .seconds(4)); return true
    }
    private func own(_ q: String, _ timeout: TimeInterval = 5) async throws -> String {
        guard let link, !Task.isCancelled, !mmi else { throw LinkError.gone }; let a = Elm.clean(try await link.ask(q, timeout: timeout), question: q); read(q, a); return a
    }
    /// the car's list of what it can, from this number on; a broken answer is asked for again
    private func tells(_ from: Int) async throws -> Bool { for _ in 0..<3 where Elm.bytes(try await own("01" + Elm.hex(from)), pid: from, count: 4) != nil { return true }; return false }
    private func setUp() async throws {
        note("adapter " + (try await own("ATZ"))); for q in ["ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"] { _ = try await own(q) }
        let first = try await own("0100", 16); guard !mmi else { return }
        guard Elm.bytes(first, pid: 0, count: 4) != nil else { car = .silent; forget(); note("no car: " + first); _ = try await own("ATRV"); try await Task.sleep(for: .seconds(4)); return }
        let p = try await own("ATDPN"); if p.hasSuffix("6") { _ = try await own("ATSH7E0"); if try await !tells(0) { _ = try await own("ATSH7DF") } }
        can = []; for from in stride(from: 0, to: 0xE0, by: 0x20) { guard !mmi, try await tells(from), can.contains(from + 0x20) else { break } }
        note("protocol \(p), car can " + can.sorted().map(Elm.hex).joined(separator: " ")); if !mmi { ready = !can.isEmpty }
    }
    @ObservationIgnored private var round = 0
    @ObservationIgnored private var quiet = 0
    private func ask() async throws {
        let all = Reading.allCases.filter { $0.pid.map(can.contains) ?? true }; round += 1; let r = all[round % all.count], a = try await own(r.question)
        if let p = r.pid { if Elm.bytes(a, pid: p, count: r.length) != nil { quiet = 0 } else { quiet += 1; if quiet >= 12 { quiet = 0; ready = false; car = .silent; forget(); note("car silent: " + a) } } }
        try await Task.sleep(for: .milliseconds(30))
    }
    /// what an answer says, whoever asked
    private func read(_ q: String, _ a: String) {
        if q == "ATRV" { if let v = Double(a.hasSuffix("V") ? String(a.dropLast()) : a) { set(.voltage, v) }; return }
        guard q.hasPrefix("01"), let p = Int(q.dropFirst(2), radix: 16) else { return }
        if p % 0x20 == 0, let b = Elm.bytes(a, pid: p, count: 4) { car = .answers; for i in 0..<32 where b[i / 8] & 0x80 >> (i % 8) != 0 { can.insert(p + i + 1) } }
        if let r = Reading.allCases.first(where: { $0.pid == p }), let b = Elm.bytes(a, pid: p, count: r.length) { car = .answers; set(r, r.number(b)) }
        else if mmi, a.contains("UNABLE") { car = .silent }
    }
    private func set(_ r: Reading, _ v: Double) { values[r] = v; heard[r] = Date(); most[r] = max(most[r] ?? v, v) }
    /// nothing old stays on the screen
    private func old() { for (r, t) in heard where Date().timeIntervalSince(t) > 6 { heard[r] = nil; values[r] = nil } }

    public var report: String { "MMI OBD\ncan: " + can.sorted().map(Elm.hex).joined(separator: " ") + "\n" + Reading.allCases.map { "\($0): \(values[$0].map { String(format: "%.2f", $0) } ?? "-"), max \(most[$0].map { String(format: "%.2f", $0) } ?? "-")" }.joined(separator: "\n") + "\n\n" + log.joined(separator: "\n") + "\n" }
}
