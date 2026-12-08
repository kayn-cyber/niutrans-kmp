# NiuTrans KMP (Kotlin Multiplatform + Compose Multiplatform)

A NiuTrans translation app built with a single Kotlin codebase targeting **Windows / macOS (always-on-top transparent floating window) + Android + iOS**.

## Project Structure
- `composeApp/src/commonMain`: Shared core (NiuTrans Ktor client, data models, settings interface, Compose Multiplatform UI, and light/dark themes)
- `composeApp/src/desktopMain`: Windows / macOS desktop entry point (frameless, transparent, always-on-top floating window + mini collapsed mode)
- `composeApp/src/androidMain`: Android entry point (Edge-to-Edge + `SharedPreferences` storage)
- `composeApp/src/iosMain`: iOS Compose view controller + `NSUserDefaults` storage
- `iosApp/`: Xcode SwiftUI wrapper project

## Build & Run

### 1. Prerequisites
- Install **JDK 17+** (required for Desktop and Android builds).
- **Android Studio** or **IntelliJ IDEA** (with the Kotlin Multiplatform plugin) is recommended—open the project root directly to download the Gradle Wrapper and sync dependencies.
- To build for **iOS**, open `iosApp` on **macOS + Xcode** and link `ComposeApp.framework`.

### 2. Common Commands (once JDK + Gradle are configured)
- **Run Desktop app (Windows / macOS)**:
  ```bash
  ./gradlew :composeApp:run
  ```
- **Package Desktop installer (`.exe` / `.msi` / `.dmg`)**:
  ```bash
  ./gradlew :composeApp:packageDistributionForCurrentOS
  ```
- **Run shared unit tests**:
  ```bash
  ./gradlew :composeApp:desktopTest
  ```
- **Build Android Debug APK**:
  ```bash
  ./gradlew :composeApp:assembleDebug
  ```
