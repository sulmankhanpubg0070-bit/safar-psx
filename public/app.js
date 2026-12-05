let marketData = null;
let refreshTimer = null;
const watchlist = new Set(JSON.parse(localStorage.getItem("psxWatchlist") || "[]"));
const historyStore = JSON.parse(localStorage.getItem("safarPsxHistory") || "{}");

const formatNumber = (value, decimals = 2) =>
  Number(value || 0).toLocaleString("en-PK", {
    maximumFractionDigits: decimals,
    minimumFractionDigits: decimals
  });

const formatVolume = (value) =>
  Number(value || 0).toLocaleString("en-PK", { maximumFractionDigits: 0 });

function showToast(message) {
  const toast = document.getElementById("toast");
  toast.textContent = message;
  toast.classList.add("show");
  setTimeout(() => toast.classList.remove("show"), 3500);
}

function saveWatchlist() {
  localStorage.setItem("psxWatchlist", JSON.stringify([...watchlist]));
}

function saveLocalHistory(data) {
  const date = new Date(data.scrapedAt).toISOString().slice(0, 10);
  (data.stocks || []).forEach((stock) => {
    if (!stock.symbol) return;
    historyStore[stock.symbol] ||= [];
    const existing = historyStore[stock.symbol].findIndex((item) => item.date === date);
    const point = {
      date,
      current: stock.current,
      volume: stock.volume,
      change: stock.change
    };
    if (existing >= 0) historyStore[stock.symbol][existing] = point;
    else historyStore[stock.symbol].push(point);
    historyStore[stock.symbol] = historyStore[stock.symbol].slice(-365);
  });
  localStorage.setItem("safarPsxHistory", JSON.stringify(historyStore));
}

function toggleWatchlist(symbol) {
  if (watchlist.has(symbol)) watchlist.delete(symbol);
  else watchlist.add(symbol);
  saveWatchlist();
  renderRows();
}

function render(data) {
  marketData = data;
  saveLocalHistory(data);
  document.getElementById("index").textContent = formatNumber(data.currentIndex);

  const indexChange = document.getElementById("indexChange");
  const changeText = `${data.change >= 0 ? "+" : ""}${formatNumber(data.change)} (${data.percentChange >= 0 ? "+" : ""}${formatNumber(data.percentChange)}%)`;
  indexChange.textContent = changeText;
  indexChange.classList.toggle("negative", data.change < 0);

  document.getElementById("status").textContent = data.marketStatus || "Unknown";
  document.getElementById("volume").textContent = formatVolume(data.volume);
  document.getElementById("range").textContent =
    `${formatNumber(data.low)} – ${formatNumber(data.high)}`;

  const updated = new Date(data.scrapedAt);
  document.getElementById("updated").textContent =
    `Updated ${updated.toLocaleString("en-PK")}`;
  renderMovers();
  renderRows();
}

function renderMovers() {
  const stocks = marketData?.stocks || [];
  const gainers = [...stocks].sort((a, b) => b.change - a.change).slice(0, 3);
  const losers = [...stocks].sort((a, b) => a.change - b.change).slice(0, 3);

  document.getElementById("gainers").innerHTML = gainers.map((stock) =>
    `<div class="mover"><strong>${escapeHtml(stock.symbol)}</strong><small class="positive">+${formatNumber(stock.change)}</small></div>`
  ).join("");
  document.getElementById("losers").innerHTML = losers.map((stock) =>
    `<div class="mover"><strong>${escapeHtml(stock.symbol)}</strong><small class="negative">${formatNumber(stock.change)}</small></div>`
  ).join("");
}

function percentChange(stock) {
  if (!stock.ldcp) return 0;
  return ((stock.current - stock.ldcp) / stock.ldcp) * 100;
}

function renderRows() {
  if (!marketData) return;
  const query = document.getElementById("search").value.trim().toLowerCase();
  const direction = document.getElementById("direction").value;
  const sort = document.getElementById("sort").value;

  let rows = (marketData.stocks || []).filter((stock) =>
    (!query || stock.symbol.toLowerCase().includes(query)) &&
    (direction === "all" ||
      (direction === "gainers" && stock.change > 0) ||
      (direction === "losers" && stock.change < 0) ||
      (direction === "watchlist" && watchlist.has(stock.symbol)))
  );

  rows = [...rows].sort((a, b) => {
    if (sort === "symbol") return a.symbol.localeCompare(b.symbol);
    if (sort === "changePercent") return percentChange(b) - percentChange(a);
    return (b[sort] || 0) - (a[sort] || 0);
  });

  document.getElementById("count").textContent =
    `${rows.length} ${rows.length === 1 ? "stock" : "stocks"}`;

  document.getElementById("stockRows").innerHTML = rows.map((stock) => {
    const className = stock.change >= 0 ? "positive" : "negative";
    const starred = watchlist.has(stock.symbol);
    return `<tr>
      <td><button class="star-button ${starred ? "active" : ""}" data-watch="${escapeHtml(stock.symbol)}" title="Toggle watchlist">${starred ? "★" : "☆"}</button></td>
      <td><button class="symbol-button" data-history="${escapeHtml(stock.symbol)}">${escapeHtml(stock.symbol)}</button></td>
      <td>${formatNumber(stock.ldcp)}</td>
      <td>${formatNumber(stock.open)}</td>
      <td>${formatNumber(stock.high)}</td>
      <td>${formatNumber(stock.low)}</td>
      <td>${formatNumber(stock.current)}</td>
      <td class="${className}">${stock.change >= 0 ? "+" : ""}${formatNumber(stock.change)} <small>(${formatNumber(percentChange(stock))}%)</small></td>
      <td>${formatVolume(stock.volume)}</td>
    </tr>`;
  }).join("");

  if (!rows.length) {
    document.getElementById("stockRows").innerHTML =
      '<tr><td colspan="9" style="text-align:center;color:#91a3b8;padding:30px">No matching stocks</td></tr>';
  }
}

function escapeHtml(value) {
  const div = document.createElement("div");
  div.textContent = value;
  return div.innerHTML;
}

async function loadMarket(force = false) {
  const refresh = document.getElementById("refresh");
  refresh.disabled = true;
  refresh.textContent = "Refreshing...";
  try {
    const response = await fetch(`/api/market${force ? "?refresh=1" : ""}`);
    const data = await response.json();
    if (!response.ok) throw new Error(data.details || data.error);
    render(data);
    if (force) showToast("PSX market data refreshed");
  } catch (error) {
    showToast(error.message);
  } finally {
    refresh.disabled = false;
    refresh.textContent = "Refresh";
  }
}

async function openHistory(symbol) {
  const card = document.getElementById("historyCard");
  card.hidden = false;
  document.getElementById("historyTitle").textContent = `${symbol} daily history`;
  drawHistory(historyStore[symbol] || []);
  card.scrollIntoView({ behavior: "smooth", block: "start" });
}

function drawHistory(points) {
  const canvas = document.getElementById("historyChart");
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, canvas.width, canvas.height);

  if (points.length < 1) {
    ctx.fillStyle = "#91a3b8";
    ctx.font = "20px Segoe UI";
    ctx.fillText("History will appear after this app collects another market refresh.", 40, 160);
    return;
  }

  const padding = 50;
  const values = points.map((point) => point.current);
  const min = Math.min(...values);
  const max = Math.max(...values);
  const range = max - min || 1;
  const width = canvas.width - padding * 2;
  const height = canvas.height - padding * 2;

  ctx.strokeStyle = "#203650";
  ctx.fillStyle = "#91a3b8";
  ctx.font = "13px Segoe UI";
  ctx.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const y = padding + (height / 4) * i;
    ctx.beginPath();
    ctx.moveTo(padding, y);
    ctx.lineTo(canvas.width - padding, y);
    ctx.stroke();
    const value = max - (range / 4) * i;
    ctx.fillText(formatNumber(value), 7, y + 4);
  }

  ctx.strokeStyle = "#67a7ff";
  ctx.lineWidth = 3;
  ctx.beginPath();
  points.forEach((point, index) => {
    const x = points.length === 1 ? padding : padding + (width * index) / (points.length - 1);
    const y = padding + ((max - point.current) / range) * height;
    if (index === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();
}

function setupRefreshTimer() {
  clearInterval(refreshTimer);
  const interval = Number(document.getElementById("refreshInterval").value);
  if (interval > 0) refreshTimer = setInterval(() => loadMarket(false), interval);
}

document.getElementById("refresh").addEventListener("click", () => loadMarket(true));
document.getElementById("search").addEventListener("input", renderRows);
document.getElementById("direction").addEventListener("change", renderRows);
document.getElementById("sort").addEventListener("change", renderRows);
document.getElementById("refreshInterval").addEventListener("change", () => {
  setupRefreshTimer();
  showToast("Auto-refresh setting updated");
});
document.getElementById("closeHistory").addEventListener("click", () => {
  document.getElementById("historyCard").hidden = true;
});
document.getElementById("stockRows").addEventListener("click", (event) => {
  const watchButton = event.target.closest("[data-watch]");
  if (watchButton) toggleWatchlist(watchButton.dataset.watch);
  const historyButton = event.target.closest("[data-history]");
  if (historyButton) openHistory(historyButton.dataset.history);
});

loadMarket();
setupRefreshTimer();
