# Huawei WiFi Optimizer

Android app project for managing an authorized Huawei HG8145V5 router on the same local Wi-Fi network.

## Current status

- Initial Kotlin + Jetpack Compose Android project.
- Dashboard for Huawei HG8145V5.
- Checks whether the router admin page at `http://192.168.100.1/` is reachable.
- Opens the router's local admin page in an in-app WebView. Sign in directly to the router; credentials are not requested by this app or sent to a third-party service.
- GitHub Actions workflow builds a debug APK and uploads it as an artifact.

Wi-Fi channel scanning, evidence-based recommendations, applying settings, rollback, and change history are not implemented yet.

## Build

Open this project in Android Studio (JDK 17, Android SDK 35), or run:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Safety

Use only with a router you own or are authorized to administer. The first version does not automate configuration changes. Future changes should be reviewed and explicitly confirmed before applying, with a recovery path.
