// swift-tools-version:5.9
import PackageDescription
// The app's part without a screen: so it can be tried on a Mac against an adapter that is made up (obdtry)
let package = Package(name: "ObdCore", platforms: [.iOS(.v17), .macOS(.v14)], products: [.library(name: "ObdCore", targets: ["ObdCore"])],
    targets: [.target(name: "ObdCore"), .executableTarget(name: "obdtry", dependencies: ["ObdCore"])])
