import CoreBluetooth
import ObdCore
import Observation

/// The OBD adapter over Bluetooth LE. Tried order: the one of last time, then the first that is called like one, else the person chooses
@MainActor @Observable final class Adapter: NSObject, ElmLink {
    enum State { case off, denied, searching, connecting, connected }
    struct Found: Identifiable { let id: UUID, name: String }
    private(set) var state = State.off
    private(set) var name = ""
    private(set) var found: [Found] = []
    @ObservationIgnored private var central: CBCentralManager!
    @ObservationIgnored private var peripheral: CBPeripheral?
    @ObservationIgnored private var write: CBCharacteristic?
    @ObservationIgnored private var notify: CBCharacteristic?
    @ObservationIgnored private var seen: [UUID: CBPeripheral] = [:]
    @ObservationIgnored private let asker = Asker()
    @ObservationIgnored private let engine: Engine
    /// true: it can be asked from now on
    @ObservationIgnored var changed: (Bool) -> Void = { _ in }
    private static let kept = "adapter", names = ["vlink", "obd", "icar", "elm", "veepeak", "vgate"]
    /// services of adapters: Vgate iCar Pro and vLinker, then the usual ones of others
    private static let services = ["E7810A71-73AE-499D-8C15-FAA9AEF0C3F2", "18F0", "FFF0", "FFE0"].map(CBUUID.init(string:))

    init(engine: Engine) { self.engine = engine; super.init() }
    /// asks for the permission, so not before the person has said what for
    func start() { if central == nil { central = CBCentralManager(delegate: self, queue: .main, options: [CBCentralManagerOptionRestoreIdentifierKey: "adapter"]) } else { look() } }
    func forget() { UserDefaults.standard.removeObject(forKey: Self.kept); if let p = peripheral { central.cancelPeripheralConnection(p) }; lost(); look() }
    func choose(_ f: Found) { if let p = seen[f.id] { connect(p) } }

    private func look() {
        guard central.state == .poweredOn, state != .connected, state != .connecting else { return }
        if let s = UserDefaults.standard.string(forKey: Self.kept), let id = UUID(uuidString: s), let p = central.retrievePeripherals(withIdentifiers: [id]).first { connect(p); return }
        state = .searching; found = []; seen = [:]; central.scanForPeripherals(withServices: nil)
    }
    /// has no end: it comes about as soon as the adapter is near, also while the app is in the background
    private func connect(_ p: CBPeripheral) { central.stopScan(); peripheral = p; p.delegate = self; name = p.name ?? "OBD"; state = .connecting; central.connect(p) }
    private func lost() { let was = state == .connected; asker.fail(); write = nil; notify = nil; peripheral = nil; state = .off; if was { changed(false) } }

    func ask(_ line: String, timeout: TimeInterval) async throws -> String {
        try await asker.ask(line, timeout: timeout) { data in
            guard let p = peripheral, let w = write, p.state == .connected else { throw LinkError.gone }
            let type: CBCharacteristicWriteType = w.properties.contains(.write) ? .withResponse : .withoutResponse, most = max(20, p.maximumWriteValueLength(for: type)); var rest = data
            while !rest.isEmpty { p.writeValue(Data(rest.prefix(most)), for: w, type: type); rest = rest.dropFirst(most) }
        }
    }
}

extension Adapter: @preconcurrency CBCentralManagerDelegate, @preconcurrency CBPeripheralDelegate {
    func centralManagerDidUpdateState(_ c: CBCentralManager) {
        switch c.state {
        case .poweredOn: if let p = peripheral, p.state == .connected { state = .connecting; p.discoverServices(nil) } else { state = .off; look() }
        case .unauthorized: lost(); state = .denied
        default: lost()
        }
    }
    func centralManager(_ c: CBCentralManager, willRestoreState d: [String: Any]) { if let p = (d[CBCentralManagerRestoredStatePeripheralsKey] as? [CBPeripheral])?.first { peripheral = p; p.delegate = self; name = p.name ?? "OBD" } }
    func centralManager(_ c: CBCentralManager, didDiscover p: CBPeripheral, advertisementData a: [String: Any], rssi: NSNumber) {
        guard state == .searching, let n = p.name ?? a[CBAdvertisementDataLocalNameKey] as? String, seen[p.identifier] == nil else { return }
        seen[p.identifier] = p; if Self.names.contains(where: n.lowercased().contains) { connect(p); return }
        found.append(Found(id: p.identifier, name: n))
    }
    func centralManager(_ c: CBCentralManager, didConnect p: CBPeripheral) { engine.note("bluetooth: \(p.name ?? "?")"); p.discoverServices(nil) }
    func centralManager(_ c: CBCentralManager, didFailToConnect p: CBPeripheral, error: Error?) { engine.note("bluetooth: \(error?.localizedDescription ?? "not connected")"); again() }
    func centralManager(_ c: CBCentralManager, didDisconnectPeripheral p: CBPeripheral, error: Error?) { guard p === peripheral else { return }; engine.note("bluetooth: \(error?.localizedDescription ?? "disconnected")"); again() }
    private func again() { lost(); look() }

    func peripheral(_ p: CBPeripheral, didDiscoverServices e: Error?) {
        let s = p.services ?? []; engine.note("services " + s.map(\.uuid.uuidString).joined(separator: " ")); if s.isEmpty { central.cancelPeripheralConnection(p) }
        for x in s.sorted(by: { rank($0) < rank($1) }) { p.discoverCharacteristics(nil, for: x) }
    }
    private func rank(_ s: CBService) -> Int { Self.services.firstIndex(of: s.uuid) ?? 99 }
    func peripheral(_ p: CBPeripheral, didDiscoverCharacteristicsFor s: CBService, error: Error?) {
        guard notify == nil, let c = s.characteristics, let n = c.first(where: { $0.properties.contains(.notify) || $0.properties.contains(.indicate) }), let w = c.first(where: { $0.properties.contains(.write) || $0.properties.contains(.writeWithoutResponse) }) else {
            if notify == nil, p.services?.allSatisfy({ $0.characteristics != nil }) == true { engine.note("bluetooth: not an OBD adapter"); UserDefaults.standard.removeObject(forKey: Self.kept); central.cancelPeripheralConnection(p) }; return
        }
        // the known services come first; an unknown one is only taken if there is none of them
        if rank(s) == 99, p.services?.contains(where: { rank($0) < 99 }) == true { return }
        notify = n; write = w; engine.note("talks over \(s.uuid.uuidString): \(n.uuid.uuidString) / \(w.uuid.uuidString)"); p.setNotifyValue(true, for: n)
    }
    func peripheral(_ p: CBPeripheral, didUpdateNotificationStateFor c: CBCharacteristic, error: Error?) {
        guard c === notify else { return }; if let error { engine.note("bluetooth: \(error.localizedDescription)"); central.cancelPeripheralConnection(p); return }
        guard c.isNotifying, state != .connected else { return }; state = .connected; UserDefaults.standard.set(p.identifier.uuidString, forKey: Self.kept); changed(true)
    }
    func peripheral(_ p: CBPeripheral, didUpdateValueFor c: CBCharacteristic, error: Error?) { if c === notify, let d = c.value { asker.received(d) } }
}
