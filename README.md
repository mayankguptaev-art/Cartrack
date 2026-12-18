# CarTrack Android app (v1.0)

Personal-use Android app project. Open this folder in Android Studio (Koala or newer) and allow Gradle sync. JDK 17 and Android SDK Platform 35 are required. Build using **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## Included in this first build
- Local SQLite storage for trips and expenses.
- GPS foreground service with trip distance accumulation and basic GPS-jump filtering.
- Manual trip start/stop.
- Bluetooth ACL connect/disconnect trigger, optionally filtered by a configured car stereo name.
- Incoming SMS parsing for fuel, toll and other transaction messages.
- Optional import of existing SMS inbox records (requires READ_SMS permission).
- Manual expense entry and dashboard totals.

## Install / run
1. Install Android Studio and JDK 17.
2. Open the `CarTrack` folder (the folder containing `settings.gradle.kts`).
3. Wait for Gradle sync; install Android SDK Platform 35 if prompted.
4. Connect the phone with USB debugging enabled and press Run, or build an APK from the Build menu.
5. Grant location, SMS, Bluetooth and notification permissions when prompted.
6. In Settings, enter part of the car stereo Bluetooth name and save.
7. For tracking while the app is not visible, open Android Settings > Apps > CarTrack > Permissions > Location and choose **Allow all the time** (if offered). Disable battery optimization for reliable background tracking.

## Important limitations of v1.0
- This is a source project, not a prebuilt APK. It has not been compiled or tested on a physical device in this environment.
- Android background location and Bluetooth-triggered foreground-service starts are restricted by Android and OEM battery management. Use the manual Start tracking control if automatic start is blocked.
- GPS trip tracking begins when the service starts. It does not yet infer ignition state or guarantee automatic trip segmentation in every car stereo/phone combination.
- SMS parsing is heuristic. Bank/payment SMS formats vary; review imported records and correct false positives. SMS access is sensitive and is intended here for private sideloaded use; Google Play distribution has additional policy restrictions.
- Actual mileage (km/litre) is not yet calculated. Reliable mileage requires full-tank entries or confirmed litre quantities and a defined tank-fill method. GPS and payment amount alone cannot reveal litres consumed.
- Daily and approximately monthly summary notifications are scheduled through WorkManager. The monthly schedule is a 30-day interval, not a calendar-month boundary. CSV export, service reminders, and map route display are not included yet.
- Data is stored only in the app's private local database. Clearing app data or uninstalling removes it. There is no cloud backup or export in this build.

## Privacy
All trip and expense records remain in the app's local SQLite database. No analytics SDK, advertising SDK, or network permission is included. SMS contents are parsed on-device and selected transaction text is stored locally for audit/review.

The included `gradlew` / `gradlew.bat` bootstrap scripts download Gradle 8.9 on first use (internet required for that first download). Android Studio may also use its own configured Gradle installation.
