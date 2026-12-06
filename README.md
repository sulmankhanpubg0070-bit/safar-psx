# Safar PSX

Safar PSX is an Android app with a native Java interface. It scrapes public market information directly from the official PSX Data Portal (`dps.psx.com.pk`); there is no WebView, website, PWA, backend, or Vercel dependency.

The app includes the KSE-100 overview, market summary, search, gainers/losers and most-active views, sector filtering for sectors loaded from company pages, cached 52-week range filters, sorting, and a local watchlist. Watchlist price alerts are evaluated when PSX prices refresh; they are not real-time. Tapping a stock opens its quote and embedded PSX price chart, available fundamentals, company announcements, official PSX notices, payouts, and profile. Unpublished figures are shown as unavailable rather than estimated; PSX notice/news content is exchange-sourced and may not be company-specific.

The Home dashboard summarizes the KSE-100 and locally saved portfolio, with separate Watchlist, Portfolio, Dividends, and Notices screens. The Notices screen aggregates cached official corporate announcements and PSX notices, with filters for book closures, board meetings, financial results and payouts. Selecting a holding opens its details before any edit or removal action. The offline portfolio tracker keeps positions on the device. It uses matching prices from the public PSX scrape, shows unrealized profit/loss, cost basis, priced-holdings allocation and local snapshot-based volatility/drawdown, and can export CSV or a restorable local-data backup. Beta and tax estimates are not shown because the app does not have the required benchmark history or tax-specific inputs. The Dividends screen tracks payouts entered manually from official notices; it calculates totals from eligible shares and per-share amounts and is included in backups. An internet connection is needed to refresh PSX data; if PSX is unavailable, the app keeps showing the saved snapshot and its last-updated time. PSX page changes or delays may affect the information shown; the app is for information only and does not provide investment advice.

The Tools area adds a premium market-breadth view, stock screener shortcuts, stock-to-stock comparison, corporate payout/calendar access, official market-holiday navigation, cached payout records and annual EPS charts for available company financials. Notice refreshes can also send a local Android notification when watchlist or portfolio companies receive newly cached announcements; notification delivery is not guaranteed when the app is closed or Android background limits are active.

The Advanced area includes cached native views of the public PSX index table, exchange and market-segment activity, IPO/FPO eligibility, and futures-eligible scrips. Index cards open constituent lists, top movers and decliners, and available historical index prices. Futures eligibility is not contract-level expiry or open-interest data. Sector performance is a local equal-weight average of cached stocks, not an official PSX sector index. Broker-wise or top-buyer/seller positions are not exposed by the scraped public trading-panel tables and are labeled unavailable rather than inferred. The market screener filters by price, sector, volume, daily change, cached P/E and dividend yield. Stock comparisons include available cached fundamentals and locally saved 1-month, 3-month and 1-year returns. Stock details include source-derived 1-minute, 5-minute, 15-minute and 1-hour candle views alongside 1D and longer price charts; unavailable intraday points are not substituted with daily data.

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
