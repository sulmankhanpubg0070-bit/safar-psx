# Safar PSX

Safar PSX is a free PSX market dashboard. It scrapes the public PSX website and does not require a paid market-data API.

## Run locally

```powershell
npm install
npm start
```

Open `http://localhost:3000`.

## Deploy the live website to Vercel

1. Import [this GitHub repository into Vercel](https://vercel.com/new/clone?repository-url=https%3A%2F%2Fgithub.com%2Fsulmankhanpubg0070-bit%2Fsafar-psx) and deploy it. The root URL is the public Safar PSX landing page, `/app.html` is the dashboard loaded by the APK, and `/api/market` serves scraped PSX data.
3. Optionally add an Actions repository variable named `APP_URL` with the deployed HTTPS Vercel URL. Or enter that URL when manually running the APK workflow.
4. Keep PSX scraping in line with PSX website terms and request limits. The app caches successful results briefly and retries failed requests.

The free Vercel function cache is temporary, so it is not historical storage. Daily price history for the app is saved locally in each user's browser.

## Android APK

Capacitor packages the hosted dashboard in an Android WebView. Set `APP_URL` to the Vercel root URL; the APK opens its `/app.html` route. Web fixes and market-screen changes go live for installed users after the hosted site updates; users do not need a new APK for web-only changes.

Run **Actions → Build Android APK → Run workflow** and enter the deployed Vercel URL to create an APK, or save it as the `APP_URL` variable and push a `v*` tag to create a GitHub Release with the APK attached. Users can download and install the APK from that release.

Android and Java build tools are provided by GitHub Actions. A signed Android release for Play Store distribution requires a private signing key and is not included in this free sideload APK workflow.
