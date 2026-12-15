# Scrap Sorting Helper — AI-Based Waste Sorting & Worker Safety App

An **offline-capable, hybrid-AI Android application** built with **Kotlin + Jetpack Compose** to help scrap-sorting workers quickly identify recyclable materials, receive immediate **red danger warnings** and **local-language voice alerts** for hazardous waste, and maintain a digital sorting register.

> **Safety-First Principle (SDG 12 — Responsible Consumption & Production):**  
> This app **never** labels any item as *"safe"*. It identifies likely material categories or possible hazards, while the worker always makes the final decision by eye.

---

## Key Features

- **Hybrid Online / Offline AI Architecture**
  - **1st Preference (Online — `☁ Cloud AI`):** Uses the **Gemini Vision API** (`gemini-3.5-flash` with automatic fallback across `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`, and `gemini-3.8-flash`) with Structured JSON output covering 16 granular scrap & hazard classes plus 1-sentence sorting/safety tips.
  - **2nd Preference (Offline — `Offline Model`):** Automatically routes to a bundled **10 MB LiteRT (TensorFlow Lite) YOLO11n** model (`42` waste classes) with YOLO letterbox preprocessing, 2-pass horizontal-flip WBF TTA, and hazard-precedence NMS whenever the device is offline or the cloud API is unavailable.
- **9 Sorting & Safety Categories**
  - **Recyclables:** Metal *(Grey Bin)*, Cardboard *(Blue Bin)*, Paper *(Blue Bin)*, Plastic *(Yellow Bin)*, Glass *(Green Bin)*.
  - **Hazards (Red Warning Banner + Voice Alert):** Battery / E-Waste, Broken Glass, Chemical / Aerosol Bottle, Medical Waste / Syringes.
- **Multilingual UI & Voice Alerts (`EN` / `ಕನ್ನಡ` / `हिन्दी`)**
  - Instant one-tap switching across all 7 screens, persisted across app restarts, paired with Android `TextToSpeech` voice alerts.
- **Full-Resolution Camera + Gallery EXIF Auto-Rotation**
  - Captures crisp full-resolution photos via `FileProvider` and auto-orients portrait gallery picks before inference.
- **Offline Digital Register & Active Learning Feedback**
  - Persistent local SQLite database (`scrap_sorting_helper.db`) stores daily records offline (with optional Firebase Firestore cloud sync).
  - Workers can tap **Fix** on any wrong detection to log corrections locally for future model fine-tuning.
- **Polished Mobile Experience**
  - Custom adaptive launcher icon and animated radar/laser-scan splash screen.

---

## Architecture

```mermaid
flowchart TD
    User["Sorting Worker"] --> Splash["ScrapSplashScreen"]
    Splash --> Auth["ScrapAuthScreen (Firebase / Demo Worker)"]
    Auth --> Home["ScrapHomeScreen (Dashboard + EN/KN/HI)"]
    Home --> Cam["ScrapCameraScreen (Full-Res Capture + Gallery)"]
    Cam --> Router["HybridScrapAnalyzer (ConnectivityManager)"]

    Router -->|"Online"| Cloud["GeminiScrapDetector (Gemini Flash Vision API)"]
    Cloud -->|"Error / 429 / 503 / Timeout"| Local
    Router -->|"Offline"| Local["ScrapTfliteDetector (LiteRT YOLO11n + WBF TTA)"]

    Cloud --> Result["ScrapResultScreen (Boxes + Danger Banner + TTS + Fix)"]
    Local --> Result
    Result --> DB["ScrapLocalDatabase (SQLite) + Optional Firestore"]
```

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin `2.4.21`, Jetpack Compose (Material 3), Navigation Compose |
| **Cloud AI** | Gemini Developer Vision API (`gemini-3.5-flash` fallback chain, Structured JSON) |
| **Offline AI** | Google LiteRT `2.4.2` (`litert` + `litert-gpu`) running bundled `scrap_detector.tflite` |
| **Local Storage** | Android SQLite (`ScrapLocalDatabase`) + `SharedPreferences` |
| **Voice Alerts** | Android `TextToSpeech` (`en-IN`, `kn-IN`, `hi-IN`) |
| **Cloud Sync (Optional)** | Firebase Auth & Cloud Firestore |
| **Android SDK** | `minSdk 24`, `compileSdk 35`, `targetSdk 35`, JVM 17 |

---

## Project Structure

```text
app/src/main/
├── assets/
│   ├── scrap_detector.tflite          # 10 MB offline YOLO11n fallback model
│   └── labels.txt                     # 42 waste & scrap class labels
├── java/com/scrapsorting/helper/
│   ├── WasteManagementActivity.kt     # Single edge-to-edge Activity
│   ├── WasteManagementApp.kt          # Root NavHost, state, Hybrid AI & DB wiring
│   ├── ScrapSplashScreen.kt           # Animated radar & laser-scan splash screen
│   ├── ScrapAuthScreen.kt             # Sign In / Sign Up / Demo Worker mode
│   ├── ScrapHomeScreen.kt             # Dashboard, stats, quick actions
│   ├── ScrapCameraAndResultScreens.kt # Full-res camera, bounding boxes, TTS, Fix dialog
│   ├── ScrapRecordsAndGuideScreens.kt # Searchable digital register & bin/safety guide
│   ├── HybridScrapAnalyzer.kt         # Online/Offline network router with auto-fallback
│   ├── GeminiScrapDetector.kt         # Online Gemini Vision API structured JSON client
│   ├── ScrapTfliteDetector.kt         # Offline LiteRT YOLO detector + WBF TTA + NMS
│   ├── ScrapLocalDatabase.kt          # Offline SQLite records & active-learning queue
│   ├── ScrapStrings.kt                # Full English, Kannada & Hindi UI strings
│   ├── ScrapModels.kt                 # Domain models, voice alerts & demo presets
│   └── ScrapTheme.kt                  # Material 3 color palette & typography
└── res/                               # Adaptive launcher icons, splash logo, XML configs
```

---

## Getting Started

### 1. Clone the Repository
```bash
git clone https://github.com/sinch2008/Waste_Management.git
cd Waste_Management
```

### 2. Configure Gemini API Key (for Online Cloud AI)
Get a free API key from [Google AI Studio](https://aistudio.google.com/apikey) and add it to `local.properties` in the project root *(already gitignored)*:
```properties
sdk.dir=/path/to/your/Android/sdk
GEMINI_API_KEY=your_gemini_api_key_here
```
*(If omitted, the app automatically runs 100% offline using the bundled TFLite model.)*

### 3. *(Optional)* Enable Firebase Auth & Firestore Sync
Place your `google-services.json` inside `app/` — Gradle automatically activates the Google Services plugin when the file is present.

### 4. Build & Run
Open in **Android Studio** and click **Run ▶**, or build a debug APK from the terminal:
```bash
./gradlew assembleDebug
```
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
