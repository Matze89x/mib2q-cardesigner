import ObdCore
import SwiftUI

/// the second tab: the engine's values
struct Values: View {
    @Environment(Model.self) private var model
    var body: some View { Group { if model.begun { MainView() } else { WelcomeView() } }.background(Color.black.ignoresSafeArea()) }
}

extension Reading {
    var name: String { switch self { case .intake: word("Ansaugluft", "Intake air"); case .coolant: word("Kühlmittel", "Coolant"); case .oil: word("Motoröl", "Engine oil"); case .timing: word("Zündwinkel", "Ignition timing"); case .boost: word("Saugrohrdruck", "Manifold pressure"); case .rpm: word("Drehzahl", "Engine speed"); case .voltage: word("Bordspannung", "Voltage"); case .torque: word("Drehmoment", "Torque"); case .chargeAir: word("Ladeluft", "Charge air"); case .speed: word("Geschwindigkeit", "Speed"); case .air: word("Luftmasse", "Air mass"); case .fill: word("Zylinderfüllung", "Cylinder filling") } }
    var unit: String { switch self { case .intake, .coolant, .oil, .chargeAir: "°C"; case .torque: "Nm"; case .speed: "km/h"; case .air: "g/s"; case .fill: "%"; case .timing: "°"; case .boost: word("bar abs.", "bar abs."); case .rpm: word("/min", "rpm"); case .voltage: "V" } }
    func text(_ v: Double) -> String { v.formatted(.number.precision(.fractionLength(digits)).grouping(.never).locale(Locale(identifier: word("de", "en")))) }
}

struct WelcomeView: View {
    @Environment(Model.self) private var model
    var body: some View {
        GeometryReader { g in ScrollView { VStack(alignment: .leading, spacing: 28) {
            Spacer(minLength: 0)
            Text(word("Motorwerte\nauf dem MMI", "Engine values\non the MMI")).font(.system(size: 40, weight: .semibold)).fontWidth(.expanded).minimumScaleFactor(0.6)
            step("1", word("OBD-Adapter in die Buchse im Fußraum stecken, Zündung an.", "Plug the OBD adapter into the socket in the footwell, ignition on."))
            step("2", word("iPhone mit dem WLAN des MMI verbinden.", "Connect the iPhone to the MMI's Wi-Fi."))
            step("3", word("Auf dem MMI „Performance“ öffnen.", "Open “Performance” on the MMI."))
            Text(word("Die App liest nur. Fehler löschen oder etwas umstellen kann sie nicht.", "The app only reads. It cannot clear faults or change anything.")).font(.subheadline).foregroundStyle(Color.faint)
            Spacer(minLength: 0)
            Button { model.begin() } label: { Text(word("Adapter suchen", "Look for the adapter")).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 8) }.buttonStyle(.borderedProminent)
        }.padding(28).frame(maxWidth: 560, minHeight: g.size.height).frame(maxWidth: .infinity) } }
    }
    private func step(_ n: String, _ s: String) -> some View { HStack(alignment: .firstTextBaseline, spacing: 16) { Text(n).font(.title2.weight(.semibold)).monospacedDigit().foregroundStyle(Color.accent); Text(s).fixedSize(horizontal: false, vertical: true) } }
}

struct MainView: View {
    @Environment(Model.self) private var model
    @State private var more = false
    var body: some View {
        let e = model.engine
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    status
                    Dial(value: e.values[.intake], most: e.most[.intake]).frame(maxWidth: 290)
                    Tape()
                    Grid(horizontalSpacing: 24, verticalSpacing: 22) {
                        GridRow { ValueView(.coolant, to: 130); ValueView(.oil, to: 150) }
                        GridRow { ValueView(e.can.contains(0x77) && !e.can.contains(0x0E) ? .chargeAir : .timing); ValueView(.voltage) }
                        if !e.mmi { GridRow { ValueView(.boost, to: 3); ValueView(.rpm, to: 8000) }; if e.can.contains(0x62) { GridRow { ValueView(.torque, to: 500); Color.clear.frame(height: 1) } } }      // the MMI hears of these two by itself and does not ask
                    }
                }.padding(.horizontal, 24).padding(.bottom, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
            }.background(Color.black.ignoresSafeArea())
            .toolbar { ToolbarItem(placement: .topBarTrailing) { Menu {
                Button(word("Höchstwerte zurücksetzen", "Reset highest values"), systemImage: "arrow.counterclockwise") { e.forgetMost() }
                Toggle(word("Beispielwerte ohne Adapter", "Example values, no adapter"), systemImage: "waveform.path.ecg", isOn: Bindable(model).demo)
                Button(word("Anderen Adapter suchen", "Look for another adapter"), systemImage: "dot.radiowaves.left.and.right") { model.demo = false; model.adapter.forget() }
                ShareLink(item: e.report) { Label(word("Protokoll teilen", "Share the log"), systemImage: "square.and.arrow.up") }
            } label: { Image(systemName: "ellipsis") }.accessibilityLabel(word("Mehr", "More")) } }
        }
    }
    /// the way of the values, one after the other, and what the first that is missing waits for
    private var status: some View {
        let all = [adapterRow, carRow, mmiRow], open = all.first { $0.state != .yes }
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) { ForEach(all, id: \.what) { r in r; if r.what != "MMI" { Rectangle().fill(Color.line).frame(height: 1) } } }.dynamicTypeSize(...DynamicTypeSize.xxLarge)
            Text(open?.how ?? word("Das MMI zeigt die Werte an", "The MMI shows the values")).font(.subheadline).foregroundStyle(Color.faint)
            if model.adapter.state == .searching, !model.demo, !model.adapter.found.isEmpty { nearby }
        }.frame(maxWidth: .infinity, alignment: .leading)
    }
    private var adapterRow: Row {
        let a = model.adapter
        if model.demo { return Row("Adapter", word("Beispielwerte", "Example values"), .waiting) }
        switch a.state {
        case .off: return Row("Adapter", word("Bluetooth ist aus", "Bluetooth is off"), .no)
        case .denied: return Row("Adapter", word("Bluetooth in den Einstellungen erlauben", "Allow Bluetooth in the settings"), .no)
        case .searching: return Row("Adapter", word("Wird gesucht", "Looking for it"), .waiting)
        case .connecting: return Row("Adapter", word("Wartet auf \(a.name)", "Waiting for \(a.name)"), .waiting)
        case .connected: return Row("Adapter", a.name, .yes)
        }
    }
    private var carRow: Row {
        switch model.engine.car { case .unknown: return Row(word("Auto", "Car"), "–", .waiting); case .silent: return Row(word("Auto", "Car"), word("Antwortet nicht. Zündung an?", "No answer. Ignition on?"), .no); case .answers: return Row(word("Auto", "Car"), word("Liefert \(model.engine.can.count) Werte", "Tells \(model.engine.can.count) values"), .yes) }
    }
    private var mmiRow: Row { return model.engine.mmi ? Row("MMI", word("Zeigt die Werte an", "Shows the values"), .yes) : Row("MMI", word("Jetzt auf dem MMI „Performance“ öffnen", "Now open “Performance” on the MMI"), .waiting) }
    private var nearby: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(word("Nicht dabei? In der Nähe sind:", "Not found? Nearby are:")).font(.subheadline).foregroundStyle(Color.faint)
            ForEach(model.adapter.found.prefix(12)) { f in Button { model.adapter.choose(f) } label: { Text(f.name).frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 6) } }
        }.frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// starts and stops a recording; the last one can be shared
struct Tape: View {
    @Environment(Model.self) private var model
    var body: some View {
        let since = model.engine.records
        VStack(spacing: 12) {
            Button { if since == nil { model.record() } else { model.keep() } } label: {
                HStack(spacing: 10) {
                    Image(systemName: since == nil ? "circle.fill" : "stop.fill").foregroundStyle(since == nil ? Color.accent : .white).accessibilityHidden(true)
                    Text(since == nil ? word("Aufnahme starten", "Start recording") : word("Aufnahme beenden", "Stop recording"))
                    if let since { Text(timerInterval: since...(since + Recording.most), countsDown: false).monospacedDigit().fixedSize() }
                }.font(.headline).padding(.horizontal, 10).padding(.vertical, 7)
            }.buttonStyle(.borderedProminent).buttonBorderShape(.capsule).tint(since == nil ? Color(white: 0.18) : .accent).disabled(since == nil && model.engine.car != .answers).accessibilityIdentifier("record")
            if since == nil {
                if !model.trouble.isEmpty { Text(model.trouble).font(.subheadline).foregroundStyle(.orange) }
                else if let f = model.last { ShareLink(item: f) { Text(word("Letzte Aufnahme teilen", "Share the last recording")).font(.subheadline).padding(.vertical, 6) }.tint(Color(red: 1, green: 0.42, blue: 0.47)) }
            }
        }
    }
}

struct Row: View {
    enum Is { case yes, no, waiting }
    let what: String, how: String, state: Is
    init(_ what: String, _ how: String, _ state: Is) { self.what = what; self.how = how; self.state = state }
    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: state == .yes ? "checkmark.circle.fill" : state == .no ? "exclamationmark.circle.fill" : "circle.dotted").foregroundStyle(state == .yes ? Color.green : state == .no ? Color.orange : Color.faint).accessibilityHidden(true)
            Text(what).fixedSize()
        }.font(.subheadline.weight(.medium)).accessibilityElement(children: .ignore).accessibilityLabel(what).accessibilityValue(how)
    }
}

/// as on the MMI: the name, the number, a bar and the highest so far
struct ValueView: View {
    @Environment(Model.self) private var model
    let what: Reading, to: Double?
    init(_ what: Reading, to: Double? = nil) { self.what = what; self.to = to }
    var body: some View {
        let v = model.engine.values[what], m = model.engine.most[what]
        VStack(alignment: .leading, spacing: 5) {
            Text(what.name).font(.subheadline).foregroundStyle(Color.faint).lineLimit(1).minimumScaleFactor(0.7)
            HStack(alignment: .firstTextBaseline, spacing: 5) { Text(v.map(what.text) ?? "–").font(.system(size: 34, weight: .medium)).fontWidth(.expanded).monospacedDigit().lineLimit(1).minimumScaleFactor(0.6); Text(what.unit).font(.footnote).foregroundStyle(Color.faint) }
            GeometryReader { g in ZStack(alignment: .leading) { Rectangle().fill(Color.line); if let to, let v { Rectangle().fill(Color.accent).frame(width: g.size.width * min(1, max(0, v / to))) } } }.frame(height: 3).opacity(to == nil ? 0 : 1)
            Text(m.map { "max. " + what.text($0) } ?? " ").font(.caption).foregroundStyle(Color.faint).opacity(to == nil ? 0 : 1)
        }.frame(maxWidth: .infinity, alignment: .leading).accessibilityElement(children: .ignore).accessibilityLabel(what.name).accessibilityValue(v.map { what.text($0) + " " + what.unit } ?? word("unbekannt", "unknown"))
    }
}

/// the intake air, large
struct Dial: View {
    let value: Double?, most: Double?
    private var end: Double { (most ?? 0) > 60 ? 100 : 60 }
    private func part(_ v: Double) -> Double { min(1, max(0, v / end)) }
    var body: some View {
        let sweep = 260.0 / 360
        ZStack {
            RadialGradient(colors: [Color.accent.opacity(0.24), .clear], center: .center, startRadius: 0, endRadius: 170)
            Group {
                Circle().trim(from: 0, to: sweep).stroke(Color(white: 0.2), style: StrokeStyle(lineWidth: 7, lineCap: .round))
                if let value { Circle().trim(from: 0, to: max(0.001, sweep * part(value))).stroke(Color.accent, style: StrokeStyle(lineWidth: 7, lineCap: .round)).shadow(color: .accent.opacity(0.7), radius: 9).animation(.easeOut(duration: 0.3), value: value) }
            }.rotationEffect(.degrees(140)).padding(10)
            if let most { Capsule().fill(.white).frame(width: 4, height: 17).frame(maxHeight: .infinity, alignment: .top).padding(.top, 2).rotationEffect(.degrees(-130 + 260 * part(most))) }
            VStack(spacing: 0) { Text(value.map { Reading.intake.text($0) } ?? "–").font(.system(size: 88, weight: .medium)).fontWidth(.expanded).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5); Text("°C").font(.title3).foregroundStyle(Color.faint) }.padding(.horizontal, 40)
            Text(Reading.intake.name).font(.title3).frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 16)
        }.aspectRatio(1, contentMode: .fit).accessibilityElement(children: .ignore).accessibilityLabel(Reading.intake.name).accessibilityValue(value.map { Reading.intake.text($0) + " °C" } ?? word("unbekannt", "unknown"))
    }
}
