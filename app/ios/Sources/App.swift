import SwiftUI

@main struct MMICustomizer: App {
    var body: some Scene { WindowGroup { Start().preferredColorScheme(.dark).tint(.white) } }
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
            Page(inCar: place == .car) { trouble = "The script on the MMI was started again: enter the new PIN."; self.place = nil }
                .ignoresSafeArea(edges: .bottom).background(Color.ground.ignoresSafeArea())
                .safeAreaInset(edge: .top, spacing: 0) {
                    HStack { Button { self.place = nil } label: { Label(place == .car ? "Connected to the car" : "Without the car", systemImage: "chevron.left") }.font(.subheadline); Spacer() }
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
            VStack(alignment: .leading, spacing: 20) {
                Text("MMI car customizer").font(.largeTitle.bold()).padding(.top, 40)
                Newer()
                VStack(alignment: .leading, spacing: 14) {
                    Text("In the car").font(.title2.bold())
                    Text("Start the script on the MMI, connect the phone to the car's Wi-Fi, and enter the PIN that the MMI shows.").foregroundStyle(.secondary)
                    TextField("PIN", text: $pin).keyboardType(.numberPad).font(.title2.monospacedDigit()).focused($typing).box()
                    DisclosureGroup("Another address") {
                        TextField(Car.usual, text: $address).keyboardType(.numbersAndPunctuation).autocorrectionDisabled().textInputAutocapitalization(.never).box().padding(.top, 8)
                    }.foregroundStyle(.secondary)
                    if let trouble { Text(trouble).foregroundStyle(.orange).accessibilityIdentifier("trouble") }
                    Button(action: connect) { HStack { if asking { ProgressView().tint(.black) }; Text("Connect").bold() }.frame(maxWidth: .infinity).padding(.vertical, 6) }
                        .buttonStyle(.borderedProminent).foregroundStyle(.black).disabled(pin.count != 4 || asking || busy)
                }.card()
                VStack(alignment: .leading, spacing: 14) {
                    Text("Without the car").font(.title2.bold())
                    Text("Build a look at home with the files from your own backup. In the car, send it from the Tools page.").foregroundStyle(.secondary)
                    Button { place = .home } label: { Text("Open the customizer").bold().frame(maxWidth: .infinity).padding(.vertical, 6) }.buttonStyle(.bordered).disabled(busy)
                }.card()
                Current().card()
            }.padding(20).frame(maxWidth: 560).frame(maxWidth: .infinity)
        }.background(Color.ground.ignoresSafeArea()).scrollDismissesKeyboard(.interactively)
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
    func card() -> some View { padding(18).background(Color.panel, in: RoundedRectangle(cornerRadius: 18)) }
    func box() -> some View { padding(13).background(Color.ground, in: RoundedRectangle(cornerRadius: 10)) }
}

extension Color {                                            // as on the page
    static let ground = Color(red: 23 / 255, green: 25 / 255, blue: 29 / 255), panel = Color(red: 32 / 255, green: 35 / 255, blue: 40 / 255)
}
