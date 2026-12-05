const express = require("express");
const cheerio = require("cheerio");
const fs = require("fs");
const path = require("path");

const app = express();
const PORT = process.env.PORT || 3000;
const PSX_URL = "https://www.psx.com.pk/";
const SUMMARY_URL = "https://www.psx.com.pk/market-summary";
const DATA_FILE = path.join(__dirname, "data", "latest.json");
const CACHE_MS = 60 * 1000;
const HISTORY_FILE = path.join(__dirname, "data", "history.json");
const HISTORY_LIMIT = 365;

let cache = null;
let cacheTime = 0;

function numberValue(value) {
  if (typeof value !== "string") return 0;
  const parsed = Number(value.replace(/[^0-9.-]/g, ""));
  return Number.isFinite(parsed) ? parsed : 0;
}

function cleanText(value) {
  return (value || "").replace(/\s+/g, " ").replace(/^-\s*/, "").trim();
}

function parseSummary(html) {
  const $ = cheerio.load(html);
  const stocks = [];

  $("table").each((_, table) => {
    $(table).find("tr").each((_, row) => {
      const cells = $(row).find("th, td");
      if (cells.length < 8) return;

      const values = cells.map((__, cell) => cleanText($(cell).text())).get();
      if (!/^[A-Za-z0-9\-.]+$/.test(values[0]) ||
          /^scrip$/i.test(values[0]) ||
          /^symbol$/i.test(values[0])) return;

      stocks.push({
        symbol: values[0].replace(/XD$/i, "").trim(),
        ldcp: numberValue(values[1]),
        open: numberValue(values[2]),
        high: numberValue(values[3]),
        low: numberValue(values[4]),
        current: numberValue(values[5]),
        change: numberValue(values[6]),
        volume: numberValue(values[7]),
        name: values[0]
      });
    });
  });

  const unique = new Map();
  stocks.forEach((stock) => unique.set(stock.symbol, stock));
  return [...unique.values()];
}

function parseHomepage(html) {
  const $ = cheerio.load(html);
  const pageText = $("body").text().replace(/\s+/g, " ");

  const marketStatus = /Market Status\s+([A-Za-z]+)/i.exec(pageText)?.[1] || "Unknown";
  const currentIndex = numberValue(/Current Index\s+([\d,.]+)/i.exec(pageText)?.[1]);
  const change = numberValue(/Change\s+(-?[\d,.]+)/i.exec(pageText)?.[1]);
  const percentChange = numberValue(/Percent Change\s+(-?[\d,.]+)/i.exec(pageText)?.[1]);
  const high = numberValue(/High\s+([\d,.]+)/i.exec(pageText)?.[1]);
  const low = numberValue(/Low\s+([\d,.]+)/i.exec(pageText)?.[1]);
  const volume = numberValue(/Volume\s+([\d,.]+)/i.exec(pageText)?.[1]);

  const $mainRows = $("table").first().find("tr");
  const movers = [];
  $mainRows.each((_, row) => {
    const values = $(row).find("td").map((__, cell) => cleanText($(cell).text())).get();
    if (values.length >= 6 && /^[A-Za-z0-9.-]+$/.test(values[0])) {
      movers.push({
        symbol: values[0],
        current: numberValue(values[1]),
        high: numberValue(values[2]),
        low: numberValue(values[3]),
        change: numberValue(values[4]),
        volume: numberValue(values[5])
      });
    }
  });

  return {
    marketStatus,
    currentIndex,
    change,
    percentChange,
    high,
    low,
    volume,
    movers
  };
}

async function fetchPage(url) {
  let lastError;
  for (let attempt = 1; attempt <= 3; attempt++) {
    try {
      const response = await fetch(url, {
        headers: {
          "User-Agent": "Mozilla/5.0 (compatible; PSX-Market-Dashboard/1.0)",
          Accept: "text/html,application/xhtml+xml",
          "Accept-Language": "en-PK,en;q=0.9"
        },
        signal: AbortSignal.timeout(20_000)
      });
      if (!response.ok) throw new Error(`PSX returned HTTP ${response.status}`);
      return await response.text();
    } catch (error) {
      lastError = error;
      if (attempt < 3) await new Promise((resolve) => setTimeout(resolve, attempt * 1500));
    }
  }
  throw lastError;
}

function updateHistory(market) {
  if (process.env.VERCEL) return;

  let history = {};
  try {
    history = JSON.parse(fs.readFileSync(HISTORY_FILE, "utf8"));
  } catch {}

  const date = market.scrapedAt.slice(0, 10);
  const stockEntries = new Map();
  market.stocks.forEach((stock) => stockEntries.set(stock.symbol, stock));
  (market.movers || []).forEach((stock) => {
    if (!stockEntries.has(stock.symbol)) stockEntries.set(stock.symbol, stock);
  });

  stockEntries.forEach((stock) => {
    if (!stock.symbol || !Number.isFinite(stock.current)) return;
    history[stock.symbol] ||= [];
    const existing = history[stock.symbol].findIndex((item) => item.date === date);
    const point = { date, current: stock.current, volume: stock.volume, change: stock.change };
    if (existing >= 0) history[stock.symbol][existing] = point;
    else history[stock.symbol].push(point);
    history[stock.symbol] = history[stock.symbol].slice(-HISTORY_LIMIT);
  });

  fs.mkdirSync(path.dirname(HISTORY_FILE), { recursive: true });
  fs.writeFileSync(HISTORY_FILE, JSON.stringify(history, null, 2));
}

async function scrapeMarket() {
  const [homeHtml, summaryHtml] = await Promise.all([
    fetchPage(PSX_URL),
    fetchPage(SUMMARY_URL)
  ]);

  const market = parseHomepage(homeHtml);
  market.stocks = parseSummary(summaryHtml);
  market.scrapedAt = new Date().toISOString();
  market.source = PSX_URL;
  updateHistory(market);

  if (!process.env.VERCEL) {
    fs.mkdirSync(path.dirname(DATA_FILE), { recursive: true });
    fs.writeFileSync(DATA_FILE, JSON.stringify(market, null, 2));
  }
  return market;
}

function loadSavedMarket() {
  try {
    return JSON.parse(fs.readFileSync(DATA_FILE, "utf8"));
  } catch {
    return null;
  }
}

async function getMarket(force = false) {
  if (!force && cache && Date.now() - cacheTime < CACHE_MS) return cache;

  try {
    cache = await scrapeMarket();
    cacheTime = Date.now();
  } catch (error) {
    cache = loadSavedMarket();
    if (!cache) throw error;
  }
  return cache;
}

app.use(express.static(path.join(__dirname, "public")));

app.get("/api/market", async (req, res) => {
  try {
    const data = await getMarket(req.query.refresh === "1");
    res.set("Cache-Control", "no-store");
    res.json(data);
  } catch (error) {
    res.status(502).json({
      error: "Unable to reach PSX or read its public market page.",
      details: error.message
    });
  }
});

app.get("/api/health", (_, res) => {
  res.json({ ok: true, cached: Boolean(cache), updatedAt: cache?.scrapedAt || null });
});

app.get("/api/history/:symbol", (req, res) => {
  const symbol = String(req.params.symbol).toUpperCase();
  try {
    const history = JSON.parse(fs.readFileSync(HISTORY_FILE, "utf8"));
    res.set("Cache-Control", "no-store");
    res.json({ symbol, points: history[symbol] || [] });
  } catch {
    res.json({ symbol, points: [] });
  }
});

if (require.main === module) {
  app.listen(PORT, async () => {
    console.log(`Safar PSX running at http://localhost:${PORT}`);
    try {
      await getMarket(true);
      console.log("Initial PSX scrape completed.");
    } catch (error) {
      console.log(`Initial scrape failed: ${error.message}`);
    }
  });
}

module.exports = app;
module.exports.getMarket = getMarket;
