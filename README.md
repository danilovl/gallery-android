# Gallery App

Modern Android gallery application for viewing local photos, built with Jetpack Compose and Material 3.

## Features

| Feature | Description |
| :--- | :--- |
| **On This Day** | Memories from today in previous years. |
| **Day View** | Group photos by day of the week. |
| **Month View** | Group photos by month of the year. |
| **Timeline** | Continuous scrollable list of all photos. |
| **View Mode** | Shows only the photos you selected, so you can hand the phone to someone else. Leaving the mode requires the fingerprint or screen lock. |
| **Photo Selection** | Choose the photos for view mode: tap photos or whole days, drag to select a range, review the selection, jump to the previous/next selected photo, clear all. Protected by the fingerprint or screen lock. |
| **Localization** | Multi-language support — English, Russian, German, French, Spanish, Italian, Portuguese, Polish, Dutch, Czech, and Chinese. |
| **Portrait Only** | The application is locked to portrait orientation for a consistent experience. |

## View Mode

View mode is meant for showing photos to other people: while it is on, every screen shows only the selected photos.

- Turn it on in **Settings**. It stays on after the app is restarted.
- Turning it off or changing the selection requires the fingerprint, or the device PIN, pattern or password if no fingerprint is enrolled.
- The device must have a screen lock set up.
- In the photo picker you can select whole days, drag across photos to select a range, review only the selected photos and jump between them with the ↑ / ↓ buttons.

## Technical Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose + Material 3
- **Image Loading**: Coil
- **Architecture**: MVVM (ViewModel + StateFlow)

## Prerequisites

- **JDK 17+**: Required for modern Gradle and Android build tools.
- **Android Studio**: latest stable version with support for Android Gradle Plugin 9.2 (the project uses AGP 9.2.1, Gradle 9.4.1, Kotlin 2.4.21).
- **Android SDK**:
    - Min SDK: 26
    - Target SDK: 36
    - Compile SDK: 37 (install *Android SDK Platform 37* in the SDK Manager)
- **SDK location** (command line builds only): set `ANDROID_HOME`, or create `local.properties` in the project root with `sdk.dir=<path to Android SDK>`. Android Studio creates this file automatically.

## Build and Run

1. Clone the repository: `git clone <repository-url>`
2. Open the project in Android Studio.
3. Sync Gradle and build the project.
4. Run on an emulator or a physical device (API 26+).

### Command Line Build

To build the debug APK:
```bash
# On Unix-like systems (Linux, macOS)
./gradlew assembleDebug

# On Windows
.\gradlew.bat assembleDebug
```
The output APK will be located at `app/build/outputs/apk/debug/app-debug.apk`.

To build the release APK:
```bash
# On Unix-like systems (Linux, macOS)
./gradlew assembleRelease

# On Windows
.\gradlew.bat assembleRelease
```
The output APK will be located at `app/build/outputs/apk/release/app-release.apk`.

> **Note:** the release build is currently signed with the debug key. Configure a real release keystore before publishing.

To run unit tests:
```bash
./gradlew test
```

To run static analysis (Lint):
```bash
./gradlew lint
```

## Localization

The app supports multiple languages. Strings are located in `app/src/main/res/values-*/strings.xml`.

## License

The Gallery is open-sourced software licensed under the [MIT license](https://opensource.org/licenses/MIT).
