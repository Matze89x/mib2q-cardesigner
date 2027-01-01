import XCTest

/// The customizer's own controls, by touch, with the car's original files out of files/ (FILES). Every step looks at what the page answers.
/// Usage: xcodebuild test -project MMICustomizer.xcodeproj -scheme MMICustomizer -destination ... TEST_RUNNER_FILES=... : see README.md
final class Touch: XCTestCase {
    private let app = XCUIApplication()
    private func picture(_ name: String) { let a = XCTAttachment(screenshot: app.screenshot()); a.name = name; a.lifetime = .keepAlways; add(a) }
    private func text(_ s: String, _ seconds: Double = 8) -> Bool { app.staticTexts[s].waitForExistence(timeout: seconds) }

    func testAtHome() throws {
        guard let files = ProcessInfo.processInfo.environment["FILES"] else { throw XCTSkip("no original files: FILES") }
        continueAfterFailure = false
        app.launchEnvironment = ["AT_HOME": "1", "FILES": files, "SET": "model=AU492"]; app.launchArguments = ["-AppleLanguages", "(de)", "-AppleLocale", "de_DE"]; app.launch()
        let red = app.buttons["swatches.#8a0f12"]; XCTAssert(text("A4 Avant", 40), "the car of the files, whichever was there last"); XCTAssert(red.waitForExistence(timeout: 40), "the car is there")
        red.tap(); XCTAssert(text("Rot"), "red paint"); XCTAssert(red.isSelected)
        let gloss = app.sliders["gloss"]; gloss.adjust(toNormalizedSliderPosition: 0); XCTAssert(text("20 %"), "gloss at its lower end")
        picture("paint")

        app.buttons["Felgen"].tap()
        let fork = app.buttons["rims.fork"], row = app.scrollViews.containing(NSPredicate(format: "identifier BEGINSWITH %@", "rims.")).firstMatch
        for _ in 0..<6 where !(fork.exists && fork.isHittable) { row.swipeLeft(velocity: .slow) }; fork.tap(); XCTAssert(text("10-Y-Speichen")); XCTAssert(fork.isSelected, "the rim is chosen")
        app.sliders["rimSize"].adjust(toNormalizedSliderPosition: 1); XCTAssert(app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "2[1-3]″")).firstMatch.waitForExistence(timeout: 5), "larger rims")
        app.swipeUp(); let yellow = app.buttons["calipers.yellow"]; XCTAssert(yellow.waitForExistence(timeout: 5)); yellow.tap(); XCTAssert(text("Gelb"), "yellow calipers"); picture("wheels")

        app.buttons["Karosserie"].tap(); app.buttons["bumpers"].firstMatch.tap(); app.buttons["S line"].tap(); XCTAssert(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "Modelljahr 2019")).firstMatch.waitForExistence(timeout: 8), "S line bumpers"); picture("body")

        app.buttons["MMI"].tap(); let menus = app.switches["menus"].firstMatch; XCTAssert(menus.waitForExistence(timeout: 5))
        if menus.value as? String == "0" { menus.switches.firstMatch.exists ? menus.switches.firstMatch.tap() : menus.tap() }
        XCTAssert(app.buttons["shift"].firstMatch.waitForExistence(timeout: 8), "own menus bring their settings"); picture("menu")

        app.buttons["views"].firstMatch.tap(); app.buttons["Andere Anzeigen"].tap(); sleep(1); picture("screens")
        app.buttons["boot"].firstMatch.tap(); app.buttons["A4 quattro"].tap(); sleep(3); picture("boot")
        app.buttons["views"].firstMatch.tap(); app.buttons["Rundum drehen"].tap()
        let a = app.webViews.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.5)); a.press(forDuration: 0.05, thenDragTo: app.webViews.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))); picture("turned")

        app.buttons["send"].firstMatch.tap(); let build = app.buttons["build"]; XCTAssert(build.waitForExistence(timeout: 5)); build.tap()
        XCTAssert(app.buttons["Paket sichern"].waitForExistence(timeout: 150), "the package is built"); picture("package")
        app.buttons["Paket sichern"].tap(); sleep(3); picture("share")
    }

    /// the recording of the engine's values, in the made-up car: start, stop, share
    func testRecording() {
        continueAfterFailure = false
        app.launchArguments = ["-demo", "-values", "-AppleLanguages", "(de)", "-AppleLocale", "de_DE"]; app.launch()
        let b = app.buttons["record"]; XCTAssert(b.waitForExistence(timeout: 20)); let on = XCTNSPredicateExpectation(predicate: NSPredicate(format: "enabled == true"), object: b); XCTAssertEqual(XCTWaiter.wait(for: [on], timeout: 20), .completed, "the car answers"); picture("record-before")
        b.tap(); XCTAssert(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Aufnahme beenden")).firstMatch.waitForExistence(timeout: 5)); sleep(7); picture("record-runs")
        b.tap(); let share = app.buttons["Letzte Aufnahme teilen"]; XCTAssert(share.waitForExistence(timeout: 5)); picture("record-done")
        share.tap(); sleep(4); picture("record-share")
    }

    /// a slider ends where the finger left it, and so does its number, also while the page is busy with new rims
    func testSlider() throws {
        guard let files = ProcessInfo.processInfo.environment["FILES"] else { throw XCTSkip("no original files: FILES") }
        app.launchEnvironment = ["AT_HOME": "1", "FILES": files, "GROUP": "wheels"]; app.launchArguments = ["-AppleLanguages", "(de)", "-AppleLocale", "de_DE"]; app.launch()
        let size = app.sliders["rimSize"]; XCTAssert(size.waitForExistence(timeout: 40)); var seen: [String] = []
        for i in 0..<8 { size.adjust(toNormalizedSliderPosition: i % 2 == 0 ? 0 : 1); usleep(1_200_000); let n = app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "[0-9]+″")).firstMatch; seen.append((n.exists ? n.label : "-") + " " + "\(size.value ?? "")") }
        let low = Set(seen.enumerated().filter { $0.offset % 2 == 0 }.map(\.element)), high = Set(seen.enumerated().filter { $0.offset % 2 == 1 }.map(\.element))
        XCTAssert(low.count == 1 && high.count == 1 && low != high, seen.joined(separator: ", "))
    }

    /// against wifi_card/server.py on this computer: PIN and ADDRESS
    func testInCar() throws {
        let e = ProcessInfo.processInfo.environment; guard let pin = e["PIN"], let address = e["ADDRESS"] else { throw XCTSkip("no server: PIN, ADDRESS") }
        continueAfterFailure = false
        app.launchEnvironment = ["PIN": pin, "ADDRESS": address, "SET": "model=AU426"]; app.launchArguments = ["-AppleLanguages", "(de)", "-AppleLocale", "de_DE"]; app.launch()
        XCTAssert(app.buttons["swatches.#8a0f12"].waitForExistence(timeout: 60)); XCTAssert(app.staticTexts["Q5"].waitForExistence(timeout: 40), "the car was changed")
        XCTAssert(app.buttons["swatches.#8a0f12"].waitForExistence(timeout: 40)); sleep(2); picture("q5")
        app.buttons["Zurück"].firstMatch.tap()
    }

    /// the same server, with pictures 0001 to 0004 on its card, an A3 that wears a look, and LOOKZIP: a finished look for that A3
    func testTools() throws {
        let e = ProcessInfo.processInfo.environment; guard let pin = e["PIN"], let address = e["ADDRESS"], let zip = e["LOOKZIP"] else { throw XCTSkip("no server: PIN, ADDRESS, LOOKZIP") }
        continueAfterFailure = false
        app.launchEnvironment = ["PIN": pin, "ADDRESS": address, "LOOKZIP": zip]; app.launchArguments = ["-AppleLanguages", "(de)", "-AppleLocale", "de_DE"]; app.launch()
        XCTAssert(app.buttons["Mehr"].firstMatch.waitForExistence(timeout: 20)); app.buttons["Mehr"].firstMatch.tap(); app.buttons["Tools"].tap()
        XCTAssert(text("Dein Look ist installiert: A3 Sportback.", 40), "what is installed"); let last = app.buttons["shot.0004.png"]; XCTAssert(last.waitForExistence(timeout: 10)); sleep(2); picture("tools1")
        last.tap(); XCTAssert(text("Bild 4")); app.swipeLeft(); XCTAssert(text("Bild 3"), "the one before"); picture("shot")
        app.buttons["Löschen"].firstMatch.tap(); sleep(1); app.sheets.buttons["Löschen"].exists ? app.sheets.buttons["Löschen"].tap() : app.buttons.matching(identifier: "Löschen").allElementsBoundByIndex.last!.tap()
        XCTAssert(text("Bild 2"), "gone, the next one is there"); app.buttons["Fertig"].firstMatch.tap(); XCTAssert(last.waitForExistence(timeout: 5)); XCTAssertFalse(app.buttons["shot.0003.png"].waitForExistence(timeout: 2))
        app.buttons["Ein Bild aufnehmen"].tap(); sleep(2)
        app.swipeUp(); picture("tools2"); let log = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Installation")).firstMatch; for _ in 0..<3 where !log.isHittable { app.swipeUp() }; log.tap()
        XCTAssert(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "[60] checked")).firstMatch.waitForExistence(timeout: 8), "the log"); picture("log"); app.navigationBars.buttons.firstMatch.tap()
        let report = app.buttons["Bericht teilen"]; for _ in 0..<3 where !(report.exists && report.isHittable) { app.swipeUp() }; report.tap(); sleep(4); picture("report")
        XCTAssert(app.otherElements["ActivityListView"].waitForExistence(timeout: 8) || app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "a4mmi-report")).firstMatch.exists, "the report can be shared")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.12)).tap(); sleep(1); app.swipeUp(); picture("tools3")
        let put = app.buttons["put.look"]; for _ in 0..<5 where !(put.exists && put.isHittable) { app.swipeDown(velocity: .slow) }; app.swipeDown(velocity: .slow); picture("look"); put.tap()
        XCTAssert(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Dein Look ist unterwegs")).firstMatch.waitForExistence(timeout: 20), "the look is sent"); picture("sent")
    }
}
