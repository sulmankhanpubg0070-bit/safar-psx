package pk.safarpsx.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import org.jsoup.HttpStatusException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int BACKGROUND = Color.rgb(7, 17, 31);
    private static final int PANEL = Color.rgb(16, 29, 45);
    private static final int PANEL_LIGHT = Color.rgb(20, 36, 58);
    private static final int BORDER = Color.rgb(32, 54, 80);
    private static final int TEXT = Color.rgb(237, 246, 255);
    private static final int MUTED = Color.rgb(145, 163, 184);
    private static final int GREEN = Color.rgb(53, 212, 155);
    private static final int RED = Color.rgb(255, 107, 122);
    private static final String PREFERENCES = "safar_psx";
    private static final String SUMMARY_URL = "https://dps.psx.com.pk/market-watch";
    private static final String HOME_URL = "https://dps.psx.com.pk/";
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final long REFRESH_MS = 5 * 60 * 1000L;
    private static final long UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Stock> stocks = new ArrayList<>();
    private final Set<String> watchlist = new HashSet<>();
    private JSONObject history = new JSONObject();
    private Market market = new Market();
    private LinearLayout stockList;
    private EditText searchInput;
    private Spinner sortSpinner;
    private TextView indexValue;
    private TextView indexChange;
    private TextView marketStatus;
    private TextView volumeValue;
    private TextView rangeValue;
    private TextView updatedAt;
    private TextView refreshButton;
    private TextView resultCount;
    private String direction = "all";
    private boolean loading;
    private boolean updateDialogShown;
    private ProgressDialog updateProgressDialog;
    private File pendingUpdateFile;

    private final Runnable periodicRefresh = new Runnable() {
        @Override
        public void run() {
            refreshMarket(false);
            checkForUpdates();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(0);
        loadPreferences();
        buildScreen();
        render();
        refreshMarket(false);
        checkForUpdates();
        handler.postDelayed(periodicRefresh, REFRESH_MS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingUpdateFile != null
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && getPackageManager().canRequestPackageInstalls()) {
            File apk = pendingUpdateFile;
            pendingUpdateFile = null;
            installDownloadedUpdate(apk);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        if (updateProgressDialog != null && updateProgressDialog.isShowing()) {
            updateProgressDialog.dismiss();
        }
        super.onDestroy();
    }

    private void loadPreferences() {
        String saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("watchlist", "[]");
        try {
            JSONArray items = new JSONArray(saved);
            for (int i = 0; i < items.length(); i++) watchlist.add(items.getString(i));
        } catch (JSONException error) {
            Toast.makeText(this, "Saved watchlist could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            String savedHistory = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("history", "{}");
            history = new JSONObject(savedHistory);
        } catch (JSONException error) {
            history = new JSONObject();
        }

        try {
            String savedMarket = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("market", "");
            if (!savedMarket.isEmpty()) {
                market = Market.fromJson(new JSONObject(savedMarket));
                stocks.clear();
                stocks.addAll(market.stocks);
            }
        } catch (JSONException error) {
            Toast.makeText(this, "Saved market data could not be read.", Toast.LENGTH_SHORT).show();
        }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(18), dp(18), dp(30));
        scroll.addView(page);
        setContentView(scroll);

        LinearLayout header = horizontal();
        LinearLayout heading = vertical();
        heading.addView(label("PAKISTAN STOCK EXCHANGE", 11, GREEN, true));
        heading.addView(label("Safar PSX", 29, TEXT, true));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        refreshButton = buttonText("↻  Refresh", PANEL_LIGHT, TEXT);
        refreshButton.setOnClickListener(v -> refreshMarket(true));
        header.addView(refreshButton);
        page.addView(header, margins(-1, -2, 0, 0, 0, 18));

        LinearLayout indexCard = vertical();
        indexCard.setPadding(dp(18), dp(17), dp(18), dp(17));
        indexCard.setBackground(rounded(PANEL_LIGHT, 18, BORDER));
        indexCard.addView(label("KSE-100 INDEX", 12, MUTED, true));
        LinearLayout indexLine = horizontal();
        indexValue = label("--", 35, TEXT, true);
        indexLine.addView(indexValue, new LinearLayout.LayoutParams(0, -2, 1));
        indexChange = label("--", 14, GREEN, true);
        indexLine.addView(indexChange);
        indexCard.addView(indexLine, margins(-1, -2, 0, 5, 0, 0));
        updatedAt = label("Loading PSX market data...", 11, MUTED, false);
        indexCard.addView(updatedAt);
        page.addView(indexCard, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout metrics = horizontal();
        marketStatus = metricCard(metrics, "MARKET STATUS", "Loading");
        volumeValue = metricCard(metrics, "VOLUME", "--");
        rangeValue = metricCard(metrics, "DAY RANGE", "--");
        page.addView(metrics, margins(-1, -2, 0, 0, 0, 20));

        page.addView(label("Stocks", 21, TEXT, true), margins(-1, -2, 0, 0, 0, 10));
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(TEXT);
        searchInput.setHintTextColor(MUTED);
        searchInput.setHint("Search a stock");
        searchInput.setTextSize(14);
        searchInput.setPadding(dp(14), 0, dp(14), 0);
        searchInput.setBackground(rounded(PANEL, 12, BORDER));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        page.addView(searchInput, margins(-1, dp(48), 0, 0, 0, 10));

        LinearLayout filters = horizontal();
        addFilter(filters, "All", "all");
        addFilter(filters, "Gainers", "gainers");
        addFilter(filters, "Losers", "losers");
        addFilter(filters, "Saved", "watchlist");
        page.addView(filters, margins(-1, -2, 0, 0, 0, 10));

        LinearLayout sorting = horizontal();
        sorting.addView(label("Sort:", 12, MUTED, false), centeredParams());
        sortSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"Most active", "Price", "Change", "Name"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sortSpinner.setAdapter(adapter);
        sortSpinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BORDER));
        sortSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { render(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        sorting.addView(sortSpinner, new LinearLayout.LayoutParams(dp(160), dp(42)));
        resultCount = label("", 12, MUTED, false);
        sorting.addView(resultCount, new LinearLayout.LayoutParams(0, -1, 1));
        resultCount.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        page.addView(sorting, margins(-1, -2, 0, 0, 0, 8));

        stockList = vertical();
        page.addView(stockList);
        updateFilterStyles();
        TextView disclaimer = label("PSX public data may be delayed. For information only, not investment advice.", 10, MUTED, false);
        page.addView(disclaimer, margins(-1, -2, 0, dp(22), 0, 0));
    }

    private TextView metricCard(LinearLayout row, String title, String value) {
        LinearLayout card = vertical();
        card.setPadding(dp(11), dp(13), dp(8), dp(13));
        card.setBackground(rounded(PANEL, 13, BORDER));
        card.addView(label(title, 9, MUTED, true));
        TextView valueView = label(value, 13, TEXT, true);
        card.addView(valueView, margins(-1, -2, 0, 7, 0, 0));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(0, 0, dp(7), 0);
        row.addView(card, params);
        return valueView;
    }

    private void addFilter(LinearLayout row, String title, String value) {
        TextView chip = buttonText(title, PANEL, MUTED);
        chip.setPadding(dp(11), dp(8), dp(11), dp(8));
        chip.setOnClickListener(v -> {
            direction = value;
            updateFilterStyles();
            render();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(38));
        params.setMargins(0, 0, dp(7), 0);
        row.addView(chip, params);
        chip.setTag(value);
        updateFilterStyles();
    }

    private void updateFilterStyles() {
        if (stockList == null || searchInput == null) return;
        // Filter controls are stored in the horizontal row immediately above the list.
        View parent = (View) stockList.getParent();
        if (!(parent instanceof LinearLayout)) return;
        LinearLayout page = (LinearLayout) parent;
        for (int i = 0; i < page.getChildCount(); i++) {
            View child = page.getChildAt(i);
            if (!(child instanceof LinearLayout) || child == stockList) continue;
            LinearLayout candidate = (LinearLayout) child;
            if (candidate.getChildCount() != 4) continue;
            for (int j = 0; j < candidate.getChildCount(); j++) {
                View chip = candidate.getChildAt(j);
                Object tag = chip.getTag();
                if (tag != null) {
                    boolean selected = direction.equals(tag.toString());
                    chip.setBackground(rounded(selected ? PANEL_LIGHT : PANEL, 18, selected ? GREEN : BORDER));
                    ((TextView) chip).setTextColor(selected ? GREEN : MUTED);
                }
            }
        }
    }

    private void checkForUpdates() {
        long now = System.currentTimeMillis();
        android.content.SharedPreferences preferences =
                getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        if (now - preferences.getLong("lastUpdateCheck", 0) < UPDATE_CHECK_INTERVAL_MS) return;
        preferences.edit().putLong("lastUpdateCheck", now).apply();

        executor.execute(() -> {
            try {
                AppUpdateManager.UpdateInfo update = AppUpdateManager.checkForUpdate(BuildConfig.VERSION_NAME);
                if (update != null) runOnUiThread(() -> showUpdateDialog(update));
            } catch (IOException | JSONException | RuntimeException error) {
                Log.w("SafarPSX", "Automatic update check failed.", error);
            }
        });
    }

    private void showUpdateDialog(AppUpdateManager.UpdateInfo update) {
        if (isFinishing() || isDestroyed() || updateDialogShown) return;
        updateDialogShown = true;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Update available")
                .setMessage("Safar PSX " + update.version + " is available. Download and install it now?")
                .setNegativeButton("Later", (dialogInterface, which) -> updateDialogShown = false)
                .setPositiveButton("Download", (dialogInterface, which) -> {
                    updateDialogShown = false;
                    downloadUpdate(update);
                })
                .setOnCancelListener(dialogInterface -> updateDialogShown = false)
                .create();
        dialog.show();
    }

    private void downloadUpdate(AppUpdateManager.UpdateInfo update) {
        updateProgressDialog = new ProgressDialog(this);
        updateProgressDialog.setMessage("Downloading update...");
        updateProgressDialog.setCancelable(false);
        updateProgressDialog.show();

        executor.execute(() -> {
            try {
                File apk = AppUpdateManager.downloadAndVerify(this, update);
                runOnUiThread(() -> {
                    dismissUpdateProgress();
                    if (!isFinishing()) installDownloadedUpdate(apk);
                });
            } catch (IOException | RuntimeException error) {
                Log.e("SafarPSX", "Update download failed.", error);
                runOnUiThread(() -> {
                    dismissUpdateProgress();
                    if (!isFinishing()) {
                        Toast.makeText(this, "Could not download the update. Please try again.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void dismissUpdateProgress() {
        if (updateProgressDialog != null && updateProgressDialog.isShowing()) {
            updateProgressDialog.dismiss();
        }
        updateProgressDialog = null;
    }

    private void installDownloadedUpdate(File apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            pendingUpdateFile = apk;
            new AlertDialog.Builder(this)
                    .setTitle("Allow Safar PSX updates")
                    .setMessage("Android needs permission to install updates downloaded by Safar PSX.")
                    .setNegativeButton("Cancel", (dialog, which) -> pendingUpdateFile = null)
                    .setPositiveButton("Open settings", (dialog, which) -> {
                        Intent settings = new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())
                        );
                        try {
                            startActivity(settings);
                        } catch (ActivityNotFoundException error) {
                            pendingUpdateFile = null;
                            Toast.makeText(this, "Open Android settings and allow Safar PSX to install apps.", Toast.LENGTH_LONG).show();
                        }
                    })
                    .show();
            return;
        }

        executor.execute(() -> {
            try {
                AppUpdateManager.install(this, apk);
            } catch (IOException | RuntimeException error) {
                Log.e("SafarPSX", "Could not start the APK installer.", error);
                runOnUiThread(() -> {
                    if (!isFinishing()) {
                        Toast.makeText(this, "Could not start the update installer. Please try again.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void refreshMarket(boolean showMessage) {
        if (loading) return;
        loading = true;
        if (refreshButton != null) refreshButton.setText("Loading...");
        executor.execute(() -> {
            try {
                Connection.Response homeResponse = Jsoup.connect(HOME_URL)
                        .userAgent(USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "en-PK,en;q=0.9")
                        .timeout(20000)
                        .execute();
                Document home = homeResponse.parse();
                String requestId = match(home.html(), "\"_k\"\\s*:\\s*\"([^\"]+)\"", "");
                if (requestId.isEmpty()) throw new IllegalStateException("PSX request token was missing.");

                Document summary = Jsoup.connect(SUMMARY_URL)
                        .userAgent(USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Language", "en-PK,en;q=0.9")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("X-Req-Id", requestId)
                        .referrer(HOME_URL)
                        .cookies(homeResponse.cookies())
                        .timeout(20000)
                        .get();
                Market next = parseMarket(summary, home);
                if (next.stocks.isEmpty()) throw new IllegalStateException("PSX stock summary was empty.");
                runOnUiThread(() -> {
                    market = next;
                    stocks.clear();
                    stocks.addAll(next.stocks);
                    saveMarket();
                    saveDailyHistory();
                    loading = false;
                    updateHeader();
                    render();
                    if (refreshButton != null) refreshButton.setText("↻  Refresh");
                    if (showMessage) Toast.makeText(this, "PSX data updated", Toast.LENGTH_SHORT).show();
                });
            } catch (IOException | RuntimeException error) {
                Log.e("SafarPSX", "Failed to fetch PSX market data.", error);
                String message;
                if (error instanceof HttpStatusException) {
                    message = "PSX Data Portal is temporarily unavailable. Try again later.";
                } else if (error instanceof IOException) {
                    message = "Couldn't reach PSX Data Portal. Check your connection and try again.";
                } else {
                    message = "PSX Data Portal response could not be read. Try again later.";
                }
                runOnUiThread(() -> {
                    loading = false;
                    if (refreshButton != null) refreshButton.setText("↻  Refresh");
                    if (stocks.isEmpty()) {
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "PSX is unavailable; showing saved data.", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private Market parseMarket(Document summary, Document home) {
        Market result = new Market();
        String homeText = home.body().text().replaceAll("\\s+", " ");
        Element index = home.selectFirst(".marketIndices__details[data-name=KSE100]");
        if (index == null) throw new IllegalStateException("PSX KSE-100 summary was missing.");

        result.status = match(homeText, "Regular\\s+State\\s+([A-Za-z-]+)", "Unknown");
        result.index = number(index.attr("data-close"));
        Element indexChange = index.selectFirst(".marketIndices__change");
        if (indexChange != null) {
            result.change = number(match(indexChange.text(), "\\((-?[\\d,.]+)%\\)", "0"));
        }
        for (Element stat : index.select(".stats_item")) {
            String label = stat.select(".stats_label").text().trim().toLowerCase(Locale.US);
            String value = stat.select(".stats_value").text().trim();
            if ("high".equals(label)) result.high = value;
            else if ("low".equals(label)) result.low = value;
            else if ("volume".equals(label)) result.volume = value;
        }

        Element table = summary.selectFirst("table");
        if (table == null) throw new IllegalStateException("PSX market watch table was missing.");
        Map<String, Integer> columns = new HashMap<>();
        Elements headers = table.select("thead th[data-name]");
        for (int i = 0; i < headers.size(); i++) {
            columns.put(headers.get(i).attr("data-name"), i);
        }
        String[] requiredColumns = {"symbol", "ldcp", "open", "high", "low", "close", "change", "volume"};
        for (String column : requiredColumns) {
            if (!columns.containsKey(column)) {
                throw new IllegalStateException("PSX market watch is missing the " + column + " column.");
            }
        }

        for (Element row : table.select("tbody tr")) {
            Elements cells = row.select("td");
            if (cells.size() < headers.size()) continue;
            Element symbolCell = cells.get(columns.get("symbol"));
            String name = symbolCell.text().trim();
            String symbol = symbolCell.attr("data-search");
            if (symbol.isEmpty()) symbol = tickerFrom(symbolCell, name);
            if (symbol.isEmpty()) continue;

            Stock stock = new Stock();
            stock.symbol = symbol;
            stock.name = name;
            stock.ldcp = number(cells.get(columns.get("ldcp")).text());
            stock.open = number(cells.get(columns.get("open")).text());
            stock.high = number(cells.get(columns.get("high")).text());
            stock.low = number(cells.get(columns.get("low")).text());
            stock.current = number(cells.get(columns.get("close")).text());
            stock.change = number(cells.get(columns.get("change")).text());
            stock.volume = number(cells.get(columns.get("volume")).text());
            result.stocks.add(stock);
        }
        result.updatedAt = System.currentTimeMillis();
        return result;
    }

    private String tickerFrom(Element cell, String fallback) {
        String value = cell.attr("data-symbol");
        if (value.isEmpty()) value = cell.select("[data-symbol]").attr("data-symbol");
        Element link = cell.selectFirst("a[href]");
        if (value.isEmpty() && link != null) {
            value = link.attr("data-symbol");
            if (value.isEmpty()) {
                String href = link.attr("href");
                Matcher matcher = Pattern.compile("(?:symbol|company|companies)/([A-Za-z0-9.-]+)", Pattern.CASE_INSENSITIVE).matcher(href);
                if (matcher.find()) value = matcher.group(1);
            }
        }
        return value.isEmpty() ? fallback : value.toUpperCase(Locale.US);
    }

    private void updateHeader() {
        indexValue.setText(market.index > 0 ? format(market.index) : "--");
        indexChange.setText((market.change >= 0 ? "+" : "") + format(market.change) + "%");
        indexChange.setTextColor(market.change >= 0 ? GREEN : RED);
        marketStatus.setText(market.status);
        volumeValue.setText(market.volume);
        rangeValue.setText(market.low + "–" + market.high);
        updatedAt.setText("Updated " + new SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(new Date(market.updatedAt)));
    }

    private void render() {
        if (stockList == null) return;
        updateHeader();
        stockList.removeAllViews();
        List<Stock> visible = new ArrayList<>();
        String query = searchInput == null ? "" : searchInput.getText().toString().trim().toLowerCase(Locale.US);
        for (Stock stock : stocks) {
            boolean matches = query.isEmpty() || stock.symbol.toLowerCase(Locale.US).contains(query)
                    || stock.name.toLowerCase(Locale.US).contains(query);
            boolean directionMatches = direction.equals("all")
                    || (direction.equals("gainers") && stock.change > 0)
                    || (direction.equals("losers") && stock.change < 0)
                    || (direction.equals("watchlist") && watchlist.contains(stock.symbol));
            if (matches && directionMatches) visible.add(stock);
        }

        int sort = sortSpinner == null ? 0 : sortSpinner.getSelectedItemPosition();
        Collections.sort(visible, new Comparator<Stock>() {
            @Override
            public int compare(Stock left, Stock right) {
                if (sort == 1) return Double.compare(right.current, left.current);
                if (sort == 2) return Double.compare(right.change, left.change);
                if (sort == 3) return left.symbol.compareToIgnoreCase(right.symbol);
                return Double.compare(right.volume, left.volume);
            }
        });

        if (resultCount != null) resultCount.setText(visible.size() + " stocks");
        if (visible.isEmpty()) {
            TextView empty = label(stocks.isEmpty() ? "Loading PSX market..." : "No matching stocks.", 14, MUTED, false);
            stockList.addView(empty, margins(-1, dp(64), 0, dp(12), 0, 0));
            return;
        }

        for (Stock stock : visible) stockList.addView(stockCard(stock), margins(-1, -2, 0, 0, 0, 9));
    }

    private View stockCard(Stock stock) {
        LinearLayout card = horizontal();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(12), dp(11), dp(12));
        card.setBackground(rounded(PANEL, 13, BORDER));

        LinearLayout details = vertical();
        details.addView(label(stock.symbol, 14, TEXT, true));
        details.addView(label(stock.name.equals(stock.symbol) ? "Volume " + volume(stock.volume) : stock.name,
                11, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout price = vertical();
        price.setGravity(Gravity.RIGHT);
        price.addView(label(format(stock.current), 15, TEXT, true));
        TextView movement = label((stock.change >= 0 ? "+" : "") + format(stock.change), 11,
                stock.change >= 0 ? GREEN : RED, true);
        price.addView(movement);
        card.addView(price, margins(-2, -2, 0, 0, 8, 0));

        TextView star = buttonText(watchlist.contains(stock.symbol) ? "★" : "☆", PANEL, GREEN);
        star.setTextSize(20);
        star.setPadding(dp(5), 0, dp(5), 0);
        star.setOnClickListener(v -> {
            if (watchlist.contains(stock.symbol)) watchlist.remove(stock.symbol);
            else watchlist.add(stock.symbol);
            saveWatchlist();
            render();
        });
        card.addView(star, new LinearLayout.LayoutParams(dp(33), dp(40)));
        card.setOnClickListener(v -> showHistory(stock));
        return card;
    }

    private void showHistory(Stock stock) {
        StringBuilder text = new StringBuilder();
        text.append("Current: ").append(format(stock.current)).append("\n")
                .append("Change: ").append(stock.change >= 0 ? "+" : "").append(format(stock.change)).append("\n")
                .append("High / Low: ").append(format(stock.high)).append(" / ").append(format(stock.low)).append("\n")
                .append("Volume: ").append(volume(stock.volume)).append("\n\n")
                .append("Daily snapshots are saved on this device.");
        JSONArray points = history.optJSONArray(stock.symbol);
        if (points != null) {
            for (int i = Math.max(0, points.length() - 7); i < points.length(); i++) {
                JSONObject point = points.optJSONObject(i);
                if (point != null) text.append("\n").append(point.optString("date")).append("   ").append(format(point.optDouble("current")));
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(stock.symbol + " · " + stock.name)
                .setMessage(text.toString())
                .setPositiveButton("Close", null)
                .show();
    }

    private void saveMarket() {
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putString("market", market.toJson().toString()).apply();
    }

    private void saveWatchlist() {
        JSONArray items = new JSONArray();
        for (String symbol : watchlist) items.put(symbol);
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putString("watchlist", items.toString()).apply();
    }

    private void saveDailyHistory() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(market.updatedAt));
        try {
            for (Stock stock : stocks) {
                JSONArray points = history.optJSONArray(stock.symbol);
                if (points == null) points = new JSONArray();
                JSONObject latest = points.length() == 0 ? null : points.optJSONObject(points.length() - 1);
                JSONObject point = new JSONObject();
                point.put("date", date);
                point.put("current", stock.current);
                if (latest != null && date.equals(latest.optString("date"))) {
                    points.put(points.length() - 1, point);
                } else {
                    points.put(point);
                    while (points.length() > 365) points.remove(0);
                }
                history.put(stock.symbol, points);
            }
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putString("history", history.toString()).apply();
        } catch (JSONException error) {
            Toast.makeText(this, "Could not save local stock history.", Toast.LENGTH_SHORT).show();
        }
    }

    private String match(String text, String regex, String fallback) {
        Matcher matcher = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text);
        return matcher.find() ? matcher.group(1).trim() : fallback;
    }

    private double number(String value) {
        if (value == null) return 0;
        Matcher matcher = Pattern.compile("-?[\\d,]+(?:\\.\\d+)?").matcher(value.replace(",", ""));
        if (!matcher.find()) return 0;
        try {
            return Double.parseDouble(matcher.group());
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    private String format(double value) {
        return new DecimalFormat("#,##0.00").format(value);
    }

    private String volume(double value) {
        return new DecimalFormat("#,##0").format(value);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout horizontal() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private LinearLayout vertical() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView buttonText(String value, int background, int color) {
        TextView view = label(value, 12, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        view.setBackground(rounded(background, 10, BORDER));
        return view;
    }

    private GradientDrawable rounded(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private LinearLayout.LayoutParams margins(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private LinearLayout.LayoutParams centeredParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(42));
        params.gravity = Gravity.CENTER_VERTICAL;
        return params;
    }

    private static class Stock {
        String symbol = "";
        String name = "";
        double ldcp;
        double open;
        double high;
        double low;
        double current;
        double change;
        double volume;

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("symbol", symbol);
            item.put("name", name);
            item.put("ldcp", ldcp);
            item.put("open", open);
            item.put("high", high);
            item.put("low", low);
            item.put("current", current);
            item.put("change", change);
            item.put("volume", volume);
            return item;
        }

        static Stock fromJson(JSONObject item) {
            Stock stock = new Stock();
            stock.symbol = item.optString("symbol");
            stock.name = item.optString("name");
            stock.ldcp = item.optDouble("ldcp");
            stock.open = item.optDouble("open");
            stock.high = item.optDouble("high");
            stock.low = item.optDouble("low");
            stock.current = item.optDouble("current");
            stock.change = item.optDouble("change");
            stock.volume = item.optDouble("volume");
            return stock;
        }
    }

    private static class Market {
        String status = "Unknown";
        String volume = "--";
        String high = "--";
        String low = "--";
        double index;
        double change;
        long updatedAt = System.currentTimeMillis();
        final List<Stock> stocks = new ArrayList<>();

        JSONObject toJson() {
            JSONObject result = new JSONObject();
            JSONArray items = new JSONArray();
            try {
                result.put("status", status);
                result.put("volume", volume);
                result.put("high", high);
                result.put("low", low);
                result.put("index", index);
                result.put("change", change);
                result.put("updatedAt", updatedAt);
                for (Stock stock : stocks) items.put(stock.toJson());
                result.put("stocks", items);
            } catch (JSONException error) {
                return result;
            }
            return result;
        }

        static Market fromJson(JSONObject value) {
            Market market = new Market();
            market.status = value.optString("status", "Unknown");
            market.volume = value.optString("volume", "--");
            market.high = value.optString("high", "--");
            market.low = value.optString("low", "--");
            market.index = value.optDouble("index");
            market.change = value.optDouble("change");
            market.updatedAt = value.optLong("updatedAt", System.currentTimeMillis());
            JSONArray items = value.optJSONArray("stocks");
            if (items != null) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item != null) market.stocks.add(Stock.fromJson(item));
                }
            }
            return market;
        }
    }
}
