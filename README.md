# Safar PSX

Safar PSX is a native Android app that fetches public PSX market pages directly from the phone. It does not need a paid API or a hosted website to show market data.

## Android app

The Android project is under `android/`. Its native screen includes the KSE-100 overview, market summary, search, gainers/losers filters, sorting, local watchlist, and locally saved daily snapshots.

GitHub Actions builds an installable APK when a `v*` tag is pushed. APK changes are released as new downloads in [GitHub Releases](https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/latest). Android does not allow sideloaded APKs to install updates silently; users need to download and install each new APK.

The first native release replaces the older WebView APK. If you installed v1.0.0, uninstall it before installing the native APK. Debug APKs are signed by CI, so later builds may also require uninstalling the previous build before installing the new one.

The APK reads the public PSX website directly and needs an internet connection to refresh prices. Market pages can change, and PSX data may be delayed or incomplete.

## Optional landing page

The root folder also contains a separate landing page and Node scraper for Vercel. These are not loaded by the native Android APK. The app itself does not depend on Vercel.

Run the optional site locally:

```powershell
npm install
npm start
```

## Build locally

Install Android Studio and its Android SDK, then build the debug APK:

```powershell
cd android
.\gradlew.bat assembleDebug
```

The resulting APK is `android/app/build/outputs/apk/debug/app-debug.apk`.
