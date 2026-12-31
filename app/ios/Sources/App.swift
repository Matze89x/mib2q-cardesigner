import SwiftUI

@main struct MMICustomizer: App {
    @State private var model = Model()
    @State private var tab = CommandLine.arguments.contains("-values") ? 1 : 0
    @Environment(\.scenePhase) private var phase
    var body: some Scene {
        WindowGroup {
            TabView(selection: $tab) {
                Start().tabItem { Label(word("Aussehen", "Look"), systemImage: "paintbrush.fill") }.tag(0)
                Values().tabItem { Label(word("Motorwerte", "Engine values"), systemImage: "gauge.with.needle.fill") }.tag(1)
            }.environment(model).preferredColorScheme(.dark).tint(.accent).onChange(of: phase, initial: true) { model.engine.front = phase != .background }
        }
    }
}

/// In the car: the PIN that the MMI shows. Anywhere else: the customizer with the files from one's own backup
struct Start: View {
    enum Place: Identifiable { case car, home; var id: Self { self } }
    @State private var place: Place?
    @State private var pin = ""
    @State private var address = Car.shared.address
    @State private var asking = false
    @State private var trouble: String?
    @FocusState private var typing: Bool
    @ObservedObject private var web = Web.shared
    private var busy: Bool { if case .loading = web.state { true } else { false } }          // the page is just being replaced

    var body: some View {
        if let place {
            Page(inCar: place == .car) { trouble = word("Das Skript auf dem MMI wurde neu gestartet: Bitte die neue PIN eingeben.", "The script on the MMI was started again: enter the new PIN."); self.place = nil }
                .ignoresSafeArea(edges: .bottom).background(Color.ground.ignoresSafeArea())
                .safeAreaInset(edge: .top, spacing: 0) {
                    HStack { Button { self.place = nil } label: { Label(place == .car ? word("Mit dem Auto verbunden", "Connected to the car") : word("Ohne Auto", "Without the car"), systemImage: "chevron.left") }.font(.subheadline).tint(.white); Spacer() }
                        .padding(.horizontal, 16).padding(.vertical, 8).background(Color.ground)
                }
                // a phone that goes to sleep while it builds or sends would break it off
                .onAppear { UIApplication.shared.isIdleTimerDisabled = true }.onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
        } else {
            start
            #if DEBUG
                .onAppear { if ProcessInfo.processInfo.environment["AT_HOME"] != nil { place = .home } }
                .onAppear { if let p = ProcessInfo.processInfo.environment["PIN"], pin.isEmpty { address = ProcessInfo.processInfo.environment["ADDRESS"] ?? address; pin = p; connect() } }      // for tests in the simulator
            #endif
        }
    }

    private var start: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 30) {
                Text(word("Dein Look\nauf dem MMI", "Your look\non the MMI")).font(.system(size: 40, weight: .semibold)).fontWidth(.expanded).minimumScaleFactor(0.6).padding(.top, 36)
                Newer()
                VStack(alignment: .leading, spacing: 14) {
                    Text(word("Im Auto", "In the car")).font(.title2.weight(.semibold))
                    Text(word("Das Skript auf dem MMI starten, das iPhone mit dem WLAN des Autos verbinden und die PIN eingeben, die das MMI zeigt.", "Start the script on the MMI, connect the phone to the car's Wi-Fi, and enter the PIN that the MMI shows.")).foregroundStyle(Color.faint)
                    TextField("PIN", text: $pin).keyboardType(.numberPad).font(.title2.monospacedDigit()).focused($typing).box()
                    DisclosureGroup(word("Andere Adresse", "Another address")) {
                        TextField(Car.usual, text: $address).keyboardType(.numbersAndPunctuation).autocorrectionDisabled().textInputAutocapitalization(.never).box().padding(.top, 8)
                    }.foregroundStyle(Color.faint).tint(.faint)
                    if let trouble { Text(trouble).foregroundStyle(.orange).accessibilityIdentifier("trouble") }
                    Button(action: connect) { HStack { if asking { ProgressView().tint(.white) }; Text(word("Verbinden", "Connect")) }.font(.headline).frame(maxWidth: .infinity).padding(.vertical, 8) }
                        .buttonStyle(.borderedProminent).disabled(pin.count != 4 || asking || busy)
                }
                Rectangle().fill(Color.line).frame(height: 1)
                VStack(alignment: .leading, spacing: 14) {
                    Text(word("Ohne Auto", "Without the car")).font(.title2.weight(.semibold))
                    Text(word("Zu Hause einen Look mit den Dateien aus dem eigenen Backup bauen. Im Auto dann über die Seite „Tools“ senden.", "Build a look at home with the files from your own backup. In the car, send it from the Tools page.")).foregroundStyle(Color.faint)
                    Button { place = .home } label: { Text(word("Customizer öffnen", "Open the customizer")).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 8) }.buttonStyle(.bordered).tint(.white).disabled(busy)
                }
                Rectangle().fill(Color.line).frame(height: 1)
                Current()
            }.padding(28).frame(maxWidth: 560).frame(maxWidth: .infinity)
        }.background(Color.black.ignoresSafeArea()).scrollDismissesKeyboard(.interactively)
    }

    private func connect() {
        let a = address.replacingOccurrences(of: "http://", with: "").trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        Car.shared.address = a.isEmpty ? Car.usual : a.contains(":") ? a : a + ":49152"; address = Car.shared.address
        asking = true; trouble = nil; typing = false
        Task { @MainActor in
            do { try await Car.shared.enter(pin: pin); pin = ""; place = .car } catch { trouble = error.localizedDescription }
            asking = false
        }
    }
}

extension View {
    func card() -> some View { padding(18).background(Color(white: 0.11), in: RoundedRectangle(cornerRadius: 18)) }
    func box() -> some View { padding(13).background(Color(white: 0.11), in: RoundedRectangle(cornerRadius: 10)) }
}

/// the page's own background
extension Color { static let ground = Color(red: 23 / 255, green: 25 / 255, blue: 29 / 255) }
