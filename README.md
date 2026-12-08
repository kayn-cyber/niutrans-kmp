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

## Usage

### Get your api-key
1. Register and log in to the [NiuTrans Open Platform](https://niutrans.com/) (new accounts receive a free daily translation quota).
2. Go to **Console → Personal Center** to view and copy your **API-KEY** (only the `API-KEY` is required by this app; `APPID` is not needed).
3. Launch the app, click **⚙ Key** in the top-right corner, paste your `API-KEY`, and click **Save**.

### Free Translation API Reference

> Currently, this app integrates **NiuTrans** out of the box. The tables below list other free or free-tier translation APIs that can be integrated as additional providers.

#### Keyless / Free Public Endpoints
| Provider | Free Tier | Network (Mainland China) | Notes & Limitations |
| :--- | :--- | :--- | :--- |
| **Edge Translate** (Microsoft Edge built-in) | Free | Direct access | High quality and broad language support; requires fetching a temporary JWT token first; unofficial endpoint subject to change or rate limits |
| **Google Translate** (`translate.googleapis.com`) | Free | Usually requires proxy | Simple single GET request; direct access may time out in Mainland China; high request rates may trigger HTTP 429 |
| **MyMemory API** | ~5,000 chars/day anonymous; ~50,000 chars/day with email param | Direct access | Standard REST JSON without auth; lower translation quality on long sentences and Chinese |
| **LibreTranslate / Lingva** | Free (some public instances require a key) | Depends on instance | Open-source ecosystem with simple APIs; public instances vary in stability (self-hosting via Docker is recommended) |

#### Official Free-Tier APIs (API Key Required)
| Provider | Official Free Quota | Authentication | Notes |
| :--- | :--- | :--- | :--- |
| **NiuTrans** | Daily free quota (points/characters upon registration) | `apikey` | Supported natively by this app; stable with up to 5,000 chars per request |
| **Baidu Translate** | 1,000,000 chars/month (personal verification) | `appid` + `secret` (MD5 sign) | Stable direct access in Mainland China; good Chinese translation quality |
| **Tencent Machine Translation (TMT)** | 5,000,000 chars/month | `SecretId` + `SecretKey` (TC3 sign) | Generous monthly quota; requires TC3-HMAC-SHA256 request signing |
| **DeepL API Free** | 500,000 chars/month | `Auth-Key` header | Top-tier quality for European languages and documents; registration may require card/region verification |
| **Azure Translator (F0)** | 2,000,000 chars/month | `Ocp-Apim-Subscription-Key` | Official Microsoft API; more stable than Edge's internal endpoint; requires Azure account verification |

**Resources**
Generate address: https://addresslab.net/zh/singapore-address-generator/

**DeepL API Free:** 
- Home: https://www.deepl.com/en/home
- API Plan: https://support.deepl.com/hc/en-us/articles/360021200939-DeepL-API-plans


