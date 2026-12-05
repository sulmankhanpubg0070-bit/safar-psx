$ks = Join-Path $HOME "safar-psx-release.jks"
keytool -genkeypair -v -keystore $ks -storetype JKS -alias safarpsx -keyalg RSA -keysize 2048 -validity 10000# Safar PSX

Safar PSX is an Android app with a native Java interface. It scrapes public market information directly from the official PSX Data Portal (`dps.psx.com.pk`); there is no WebView, website, PWA, backend, or Vercel dependency.

The app includes the KSE-100 overview, market summary, search, gainers/losers filters, sorting, a local watchlist, locally saved daily snapshots, an offline portfolio tracker, and a stock-analysis checklist. Portfolio positions and checklist selections are stored only on the device; portfolio values use matching prices from the public PSX market scrape and are not broker-synced. An internet connection is needed to refresh market data. PSX page changes or delays may affect the information shown.

The app checks GitHub Releases for a newer APK at startup and periodically while open. You can also open Settings and tap **Check for updates** at any time. When an update is available, it offers to download and install it. Android still requires the user to confirm installation; silent sideloaded updates are not allowed.

Release APKs are signed with a permanent key supplied through GitHub Actions secrets. Create a key outside the repository and keep a secure backup:

```powershell
keytool -genkeypair -v -keystore safar-psx-release.jks -alias safarpsx -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes(".\safar-psx-release.jks"))
```

In the repository's **Settings → Secrets and variables → Actions**, add `SAFAR_KEYSTORE_BASE64` (the command output), `SAFAR_KEYSTORE_PASSWORD`, `SAFAR_KEY_ALIAS` (`safarpsx`), and `SAFAR_KEY_PASSWORD`. Never commit the keystore or share these secret values. Losing the key prevents in-place updates. The first stable-signed APK must replace the old debug-signed APK, so uninstall the old app once; this removes its local watchlist and history.

Pushing a `v*` tag builds a signed release APK and publishes it on [GitHub Releases](https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/latest). Tags require those signing secrets to be configured first.

## Build locally

Install Android Studio and its Android SDK, then run:

```powershell
cd android
.\gradlew.bat assembleDebug
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk`.
