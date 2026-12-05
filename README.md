# Safar PSX

Safar PSX is an Android app with a native Java interface. It scrapes public market information directly from the official PSX Data Portal (`dps.psx.com.pk`); there is no WebView, website, PWA, backend, or Vercel dependency.

The app includes the KSE-100 overview, market summary, search, gainers/losers filters, sorting, a local watchlist, and locally saved daily snapshots. An internet connection is needed to refresh market data. PSX page changes or delays may affect the information shown.

GitHub Actions builds an installable APK when a `v*` tag is pushed. Releases are published on [GitHub Releases](https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/latest). Android does not silently install sideloaded APK updates; download and install each new APK. The first native APK replaces the old v1.0.0 WebView APK, so uninstall v1.0.0 before installing the native app. CI debug signing may also require uninstalling an older build before installing a newer one.

## Build locally

Install Android Studio and its Android SDK, then run:

```powershell
cd android
.\gradlew.bat assembleDebug
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk`.
