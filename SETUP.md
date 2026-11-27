# Calix — Setup & Build Instructions

## Requirements

- **Android Studio** (with Android SDK Platform 35)
- **JDK 17**
- **minSdk:** `31` | **targetSdk:** `35` | **compileSdk:** `35`
- **Gradle:** `9.3.0` (included via Gradle wrapper)

## Opening the Project

1. Extract `calix.zip`.
2. Open the extracted `calix/` folder in **Android Studio**.
3. Allow Gradle sync to finish.
4. Ensure **Android SDK Platform 35** and **JDK 17** are configured.

## Building (Debug)

From the `calix/` directory:

- **Windows:**
  ```powershell
  .\gradlew.bat assembleDebug
  ```
- **Unix / macOS:**
  ```bash
  ./gradlew assembleDebug
  ```

To run the unit test suite:

```powershell
.\gradlew.bat testDebugUnitTest
```

> **Note on Release Signing:** Release signing credentials are intentionally excluded from this source archive. Use the Debug build configuration to inspect, build, and run the project.

## Device Setup After Installing

1. **Accessibility Service:** Enable **Calix** in **Android Settings → Accessibility** to use Interaction Monitoring.
2. **Calix Keyboard:** Enable and select **Calix** in **Android Settings → System → Keyboard / On-screen keyboard**.
3. **Optional Permissions:** Grant Microphone permission only if using voice typing; network access is used only if remote HTTPS backup is configured.
