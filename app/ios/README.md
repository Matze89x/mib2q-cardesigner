# The customizer as an iPhone app (test)

The same customizer as on the web, inside an app. Safari runs a page that comes from the car (plain http) without its JavaScript compiler, so building
a look with own menus takes minutes there. The app brings the page along, and the compiler stays on.

- **In the car:** start the Wi-Fi card's script, connect the phone to the car's Wi-Fi, enter the PIN in the app. From there it is as in the browser.
- **Without the car:** build a look with the files from your backup, save the zip, and send it in the car from the Tools page.

**Updates:** when it starts, the app asks GitHub for a newer version, shows it, and gets it with one tap (every file is compared with its checksum; if one does
not arrive, everything stays as it is). That is the page with the designs, cars and the building, so nearly everything. iOS does not let an app replace
itself: the few changes in the app's own code need it installed again, and the app says so then (`needs.txt` and `Web.app` in `Sources/Web.swift`: raise both
when a page needs new Swift code).

**The Wi-Fi card** no longer has to be updated by itself: the app brings the card's files of its own version along (`web/data/card.json`), and when it is newer than
the card, they go to the MMI together with the next look, without the internet. A card from before v1.9-beta23 has to be updated once with the button on the page.

There are no Audi files in the app. It is not in the App Store: build it yourself with a Mac, Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```sh
cd app/ios && xcodegen && open MMICustomizer.xcodeproj
```

Choose your team under *Signing & Capabilities* and press Run with the iPhone connected. With a free Apple account the app works for seven days, then it has to be
built again.
