// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WorkoutLogCore",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(
            name: "WorkoutLogCore",
            targets: ["WorkoutLogCore"]
        )
    ],
    targets: [
        .target(
            name: "WorkoutLogCore",
            path: "WorkoutLog/Core"
        ),
        .testTarget(
            name: "WorkoutLogCoreTests",
            dependencies: ["WorkoutLogCore"],
            path: "WorkoutLogTests"
        )
    ]
)
