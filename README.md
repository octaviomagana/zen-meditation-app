# Zazen Bell Test APK Builds

This orphan branch hosts signed debug APK builds for easy phone download, keeping `main` free of binary artifacts.

## Latest Build: `ZazenBell-v1.0-debug.apk`
- **Source commit:** `e12dafd` (`fix/timer-service-and-sanctuary-fixes`, PR #1)
- **Package ID:** `com.aistudio.zazenbell.kzmwqr`
- **Version:** `1.0` (`versionCode = 1`)
- **Min / Target SDK:** Android 7.0 (API 24) / Android 16 (API 36)
- **SHA-256:** `4774ea3daa2977fe816c8221befdbf36671a9887b79b76f107e2a334769ff170`

### Direct Download
- [Download ZazenBell-v1.0-debug.apk](https://github.com/octaviomagana/zen-meditation-app/raw/apk-builds/ZazenBell-v1.0-debug.apk)

### Included Fixes
1. Synchronous `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK` on `ACTION_START` before async preset lookup (`MeditationTimerService.onStartCommand`).
2. Exposed `ZazenBellApp.appScope` and used `app.appScope.launch` in `completeSession()` and `stopSessionEarly()` so Room session logging survives service destruction.
3. Computed `activeCueMinuteMark` once in `SanctuaryScreen` so only the current interval chip is active and strictly earlier chips are marked passed.
4. Replaced `R.drawable.ic_launcher_foreground` with transparent monochrome vector `R.drawable.ic_notification_bell` in `MeditationTimerService.buildNotification`.

### Install on Android
1. Open the download link above on your Android phone.
2. Tap the downloaded `ZazenBell-v1.0-debug.apk` file.
3. If prompted, allow **Install unknown apps** for your browser or Files app.
