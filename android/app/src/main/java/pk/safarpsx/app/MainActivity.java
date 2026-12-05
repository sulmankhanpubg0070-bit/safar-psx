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
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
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
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int NAVY_DARK = Color.rgb(7, 25, 48);
    private static final int NAVY = Color.rgb(11, 37, 69);
    private static final int TEAL = Color.rgb(13, 148, 136);
    private static final int TEAL_SOFT = Color.rgb(230, 247, 245);
    private static final int GOLD = Color.rgb(217, 119, 6);
    private static final int GOLD_SOFT = Color.rgb(254, 243, 199);
    private static final int BACKGROUND = Color.rgb(244, 247, 250);
    private static final int PANEL = Color.WHITE;
    private static final int PANEL_LIGHT = Color.rgb(248, 250, 252);
    private static final int BORDER = Color.rgb(226, 232, 240);
    private static final int TEXT = Color.rgb(15, 23, 42);
    private static final int MUTED = Color.rgb(100, 116, 139);
    private static final int GREEN = Color.rgb(21, 128, 61);
    private static final int GREEN_BG = Color.rgb(220, 252, 231);
    private static final int RED = Color.rgb(185, 28, 28);
    private static final int RED_BG = Color.rgb(254, 226, 226);
    private static final String PREFERENCES = "safar_psx";
    private static final String SUMMARY_URL = "https://dps.psx.com.pk/market-watch";
    private static final String HOME_URL = "https://dps.psx.com.pk/";
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final long REFRESH_MS = 5 * 60 * 1000L;
    private static final long UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L;
    private static final String[] CHECKLIST_ITEMS = {
            "Strong core cash flows and ROE",
            "Manageable debt and interest cover",
            "Review insider/promoter share pledging",
            "Read the latest auditor opinion and footnotes"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Stock> stocks = new ArrayList<>();
    private final Set<String> watchlist = new HashSet<>();
    private final Map<String, LinearLayout> navItems = new LinkedHashMap<>();
    private final List<Holding> holdings = new ArrayList<>();
    private final boolean[] checklistState = new boolean[CHECKLIST_ITEMS.length];
    private JSONObject history = new JSONObject();
    private Market market = new Market();
    private FrameLayout contentFrame;
    private ScrollView marketScroll;
    private ScrollView portfolioScroll;
    private ScrollView checklistScroll;
    private LinearLayout filterRow;
    private LinearLayout stockList;
    private LinearLayout portfolioContent;
    private EditText searchInput;
    private Spinner sortSpinner;
    private TextView indexValue;
    private TextView indexChange;
    private TextView marketStatus;
    private TextView volumeValue;
    private TextView rangeValue;
    private TextView updatedAt;
    private TextView refreshButton;
    private TextView portfolioRefreshButton;
    private TextView resultCount;
    private TextView stocksTitle;
    private String direction = "all";
    private String activeTab = "portfolio";
    private boolean loading;
    private boolean updateDialogShown;
    private boolean updateCheckInProgress;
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
        disableForceDark(getWindow().getDecorView());
        getWindow().setStatusBarColor(NAVY_DARK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getWindow().setNavigationBarColor(PANEL);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            getWindow().setNavigationBarColor(NAVY_DARK);
        }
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
            JSONArray savedHoldings = new JSONArray(
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("portfolio", "[]")
            );
            for (int i = 0; i < savedHoldings.length(); i++) {
                JSONObject item = savedHoldings.optJSONObject(i);
                if (item == null) continue;
                Holding holding = Holding.fromJson(item);
                if (!holding.symbol.isEmpty() && holding.shares > 0 && holding.averageCost > 0) {
                    holdings.add(holding);
                }
            }
        } catch (JSONException error) {
            Toast.makeText(this, "Saved portfolio could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            JSONArray savedChecklist = new JSONArray(
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("analysisChecklist", "[]")
            );
            for (int i = 0; i < checklistState.length && i < savedChecklist.length(); i++) {
                checklistState[i] = savedChecklist.optBoolean(i, false);
            }
        } catch (JSONException error) {
            Toast.makeText(this, "Saved checklist could not be read.", Toast.LENGTH_SHORT).show();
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
        LinearLayout root = vertical();
        root.setBackgroundColor(BACKGROUND);
        setContentView(root);

        LinearLayout headerContainer = vertical();
        GradientDrawable headerBackground = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY_DARK, NAVY}
        );
        headerBackground.setCornerRadii(new float[]{0, 0, 0, 0, dp(22), dp(22), dp(22), dp(22)});
        headerContainer.setPadding(0, 0, 0, dp(14));
        headerContainer.setBackground(headerBackground);

        LinearLayout header = horizontal();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(10), dp(14), dp(4));

        TextView brandMark = label("SP", 12, Color.rgb(94, 234, 212), true);
        brandMark.setGravity(Gravity.CENTER);
        brandMark.setBackground(rounded(Color.argb(35, 255, 255, 255), 10, Color.argb(70, 255, 255, 255)));
        header.addView(brandMark, margins(dp(30), dp(30), 0, 0, 8, 0));

        LinearLayout brand = vertical();
        LinearLayout brandName = horizontal();
        brandName.addView(label("Safar", 17, Color.WHITE, true));
        brandName.addView(label("PSX", 17, Color.rgb(251, 191, 36), true));
        brand.addView(brandName);
        brand.addView(label("Your Wealth Journey", 10, Color.rgb(203, 213, 225), false));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        TextView settingsButton = buttonText("⚙", Color.argb(30, 255, 255, 255), Color.WHITE);
        settingsButton.setTextSize(18);
        settingsButton.setContentDescription("Settings");
        settingsButton.setOnClickListener(v -> showSettings());
        settingsButton.setPadding(dp(6), dp(6), dp(6), dp(6));
        header.addView(settingsButton, new LinearLayout.LayoutParams(dp(34), dp(34)));
        headerContainer.addView(header);

        LinearLayout headerMeta = horizontal();
        headerMeta.setGravity(Gravity.CENTER_VERTICAL);
        headerMeta.setPadding(dp(16), dp(8), dp(16), 0);
        headerMeta.addView(label("Welcome, Investor", 10, Color.rgb(226, 232, 240), true),
                new LinearLayout.LayoutParams(0, -2, 1));
        headerMeta.addView(label("Free PSX market data", 9, Color.rgb(203, 213, 225), false));
        headerContainer.addView(headerMeta);
        root.addView(headerContainer, margins(-1, -2, 0, 0, 0, 0));

        contentFrame = new FrameLayout(this);
        disableForceDark(contentFrame);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, 0, 1);
        contentParams.topMargin = -dp(22);
        root.addView(contentFrame, contentParams);

        marketScroll = buildMarketPage();
        portfolioScroll = buildPortfolioPage();
        checklistScroll = buildChecklistPage();
        contentFrame.addView(marketScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(portfolioScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(checklistScroll, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bottomNav = horizontal();
        bottomNav.setGravity(Gravity.CENTER);
        bottomNav.setPadding(dp(6), dp(6), dp(6), dp(8));
        bottomNav.setBackgroundColor(PANEL);
        bottomNav.setElevation(dp(8));
        addNavItem(bottomNav, "portfolio", "💼", "Portfolio");
        addNavItem(bottomNav, "market", "📈", "Market");
        addNavItem(bottomNav, "watchlist", "★", "Saved");
        addNavItem(bottomNav, "checklist", "✅", "Checklist");
        root.addView(bottomNav, margins(-1, dp(54), 0, 0, 0, 0));

        selectTab("portfolio");
    }

    private ScrollView buildMarketPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        LinearLayout page = vertical();
        page.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(page);

        LinearLayout indexCard = cardContainer();
        LinearLayout indexTitleRow = horizontal();
        indexTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        indexTitleRow.addView(label("KSE-100 INDEX", 10, MUTED, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        refreshButton = buttonText("↻", TEAL_SOFT, TEAL);
        refreshButton.setTextSize(16);
        refreshButton.setContentDescription("Refresh market data");
        refreshButton.setOnClickListener(v -> refreshMarket(true));
        indexTitleRow.addView(refreshButton, new LinearLayout.LayoutParams(dp(36), dp(32)));
        refreshButton.setPadding(dp(4), 0, dp(4), 0);
        indexCard.addView(indexTitleRow);
        LinearLayout indexLine = horizontal();
        indexLine.setGravity(Gravity.CENTER_VERTICAL);
        indexValue = label("--", 25, TEXT, true);
        indexLine.addView(indexValue, new LinearLayout.LayoutParams(0, -2, 1));
        indexChange = label("--", 11, GREEN, true);
        indexChange.setGravity(Gravity.CENTER);
        indexChange.setPadding(dp(9), dp(5), dp(9), dp(5));
        indexChange.setBackground(rounded(GREEN_BG, 16, GREEN_BG));
        indexLine.addView(indexChange);
        indexCard.addView(indexLine, margins(-1, -2, 0, 3, 0, 5));
        updatedAt = label("Loading PSX market data...", 10, MUTED, false);
        indexCard.addView(updatedAt);
        page.addView(indexCard, margins(-1, -2, 0, 0, 0, 10));

        LinearLayout metrics = horizontal();
        marketStatus = metricCard(metrics, "MARKET STATUS", "Loading");
        volumeValue = metricCard(metrics, "VOLUME", "--");
        rangeValue = metricCard(metrics, "DAY RANGE", "--");
        page.addView(metrics, margins(-1, -2, 0, 0, 0, 16));

        stocksTitle = label("PSX Market Watch", 17, TEXT, true);
        page.addView(stocksTitle, margins(-1, -2, 0, 0, 0, 8));

        searchInput = new EditText(this);
        disableForceDark(searchInput);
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
        page.addView(searchInput, margins(-1, dp(46), 0, 0, 0, 9));

        filterRow = horizontal();
        addFilter(filterRow, "All", "all");
        addFilter(filterRow, "Gainers", "gainers");
        addFilter(filterRow, "Losers", "losers");
        addFilter(filterRow, "Saved", "watchlist");
        page.addView(filterRow, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout sorting = horizontal();
        sorting.addView(label("Sort:", 11, MUTED, false), centeredParams());
        sortSpinner = new Spinner(this);
        disableForceDark(sortSpinner);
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
        sorting.addView(sortSpinner, new LinearLayout.LayoutParams(dp(150), dp(40)));
        resultCount = label("", 11, MUTED, false);
        sorting.addView(resultCount, new LinearLayout.LayoutParams(0, -1, 1));
        resultCount.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        page.addView(sorting, margins(-1, -2, 0, 0, 0, 8));

        stockList = vertical();
        page.addView(stockList);
        TextView disclaimer = label(
                "PSX public data may be delayed. For information only, not investment advice.",
                10, MUTED, false
        );
        page.addView(disclaimer, margins(-1, -2, 0, dp(18), 0, 0));
        return scroll;
    }

    private ScrollView buildPortfolioPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        portfolioContent = vertical();
        portfolioContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(portfolioContent);
        return scroll;
    }

    private ScrollView buildChecklistPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        LinearLayout page = vertical();
        page.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(page);

        LinearLayout intro = cardContainer();
        intro.addView(label("Stock Analysis Checklist", 19, TEXT, true));
        intro.addView(label("Use these prompts for your own research.", 12, MUTED, false),
                margins(-1, -2, 0, 4, 0, 0));
        page.addView(intro, margins(-1, -2, 0, 0, 0, 10));
        LinearLayout checklistCard = cardContainer();
        for (int i = 0; i < CHECKLIST_ITEMS.length; i++) {
            final int itemIndex = i;
            CheckBox item = new CheckBox(this);
            disableForceDark(item);
            item.setText(CHECKLIST_ITEMS[i]);
            item.setTextSize(13);
            item.setTextColor(TEXT);
            item.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
            item.setChecked(checklistState[i]);
            checklistCard.addView(item, margins(-1, -2, 0, 0, 0, 4));
            item.setOnCheckedChangeListener((buttonView, checked) -> {
                checklistState[itemIndex] = checked;
                saveChecklist();
            });
        }

        page.addView(checklistCard);
        return scroll;
    }

    private void addNavItem(LinearLayout nav, String tab, String icon, String title) {
        LinearLayout item = vertical();
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(5), dp(5), dp(5), dp(5));
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(v -> selectTab(tab));
        TextView glyph = label(icon, 17, MUTED, true);
        glyph.setGravity(Gravity.CENTER);
        item.addView(glyph);
        TextView text = label(title, 10, MUTED, true);
        text.setGravity(Gravity.CENTER);
        item.addView(text);
        nav.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
        navItems.put(tab, item);
    }

    private void selectTab(String tab) {
        activeTab = tab;
        boolean showMarket = "market".equals(tab) || "watchlist".equals(tab);
        portfolioScroll.setVisibility("portfolio".equals(tab) ? View.VISIBLE : View.GONE);
        marketScroll.setVisibility(showMarket ? View.VISIBLE : View.GONE);
        checklistScroll.setVisibility("checklist".equals(tab) ? View.VISIBLE : View.GONE);

        if ("watchlist".equals(tab)) {
            direction = "watchlist";
        } else if ("market".equals(tab) && "watchlist".equals(direction)) {
            direction = "all";
        }
        for (Map.Entry<String, LinearLayout> entry : navItems.entrySet()) {
            boolean selected = entry.getKey().equals(tab);
            LinearLayout item = entry.getValue();
            item.setBackground(rounded(selected ? TEAL_SOFT : Color.TRANSPARENT, 12,
                    selected ? TEAL_SOFT : Color.TRANSPARENT));
            for (int i = 0; i < item.getChildCount(); i++) {
                ((TextView) item.getChildAt(i)).setTextColor(selected ? TEAL : MUTED);
            }
        }
        updateFilterStyles();
        render();
    }

    private LinearLayout cardContainer() {
        LinearLayout card = vertical();
        card.setPadding(dp(12), dp(11), dp(12), dp(11));
        card.setBackground(rounded(PANEL, 16, BORDER));
        card.setElevation(dp(2));
        return card;
    }

    private TextView metricCard(LinearLayout row, String title, String value) {
        LinearLayout card = vertical();
        card.setPadding(dp(10), dp(11), dp(8), dp(11));
        card.setBackground(rounded(PANEL, 13, BORDER));
        card.setElevation(dp(1));
        card.addView(label(title, 8, MUTED, true));
        TextView valueView = label(value, 11, TEXT, true);
        card.addView(valueView, margins(-1, -2, 0, 5, 0, 0));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(0, 0, dp(7), 0);
        row.addView(card, params);
        return valueView;
    }

    private void addFilter(LinearLayout row, String title, String value) {
        TextView chip = buttonText(title, PANEL, MUTED);
        chip.setTextSize(11);
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip.setOnClickListener(v -> {
            if ("watchlist".equals(value)) {
                selectTab("watchlist");
            } else {
                direction = value;
                if ("watchlist".equals(activeTab)) selectTab("market");
            }
            updateFilterStyles();
            render();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(34));
        params.setMargins(0, 0, dp(7), 0);
        row.addView(chip, params);
        chip.setTag(value);
        updateFilterStyles();
    }

    private void updateFilterStyles() {
        if (filterRow == null) return;
        for (int i = 0; i < filterRow.getChildCount(); i++) {
            View chip = filterRow.getChildAt(i);
            Object tag = chip.getTag();
            if (tag != null) {
                boolean selected = direction.equals(tag.toString());
                chip.setBackground(rounded(selected ? TEAL_SOFT : PANEL, 18,
                        selected ? TEAL_SOFT : BORDER));
                ((TextView) chip).setTextColor(selected ? TEAL : MUTED);
            }
        }
    }

    private void renderPortfolio() {
        if (portfolioContent == null) return;
        portfolioContent.removeAllViews();

        double totalCost = 0;
        double pricedValue = 0;
        double pricedCost = 0;
        int pricedHoldings = 0;
        for (Holding holding : holdings) {
            totalCost += holding.shares * holding.averageCost;
            Stock stock = findStock(holding.symbol);
            if (stock != null && stock.current > 0) {
                pricedValue += holding.shares * stock.current;
                pricedCost += holding.shares * holding.averageCost;
                pricedHoldings++;
            }
        }

        LinearLayout summary = cardContainer();
        summary.addView(label("TOTAL PORTFOLIO VALUE", 9, MUTED, true));
        String valueText;
        if (holdings.isEmpty()) {
            valueText = "PKR 0.00";
        } else if (stocks.isEmpty()) {
            valueText = "Waiting for PSX prices";
        } else if (pricedHoldings == 0) {
            valueText = "Price unavailable";
        } else {
            valueText = "PKR " + format(pricedValue);
        }
        summary.addView(label(valueText, 24, TEXT, true), margins(-1, -2, 0, 3, 0, 6));

        LinearLayout badges = horizontal();
        String performanceText;
        if (holdings.isEmpty()) {
            performanceText = "Add a position to track performance";
        } else if (pricedHoldings == 0) {
            performanceText = "Waiting for PSX prices";
        } else {
            performanceText = (pricedValue - pricedCost >= 0 ? "+" : "-")
                    + "PKR " + format(Math.abs(pricedValue - pricedCost))
                    + "  (" + formatPercent((pricedValue - pricedCost) / pricedCost * 100) + "%)";
        }
        TextView performance = label(
                performanceText,
                10,
                pricedHoldings == 0 ? MUTED : (pricedValue >= pricedCost ? GREEN : RED),
                true
        );
        performance.setPadding(dp(8), dp(4), dp(8), dp(4));
        performance.setMaxLines(2);
        performance.setEllipsize(android.text.TextUtils.TruncateAt.END);
        performance.setBackground(rounded(
                pricedHoldings == 0 ? PANEL_LIGHT : (pricedValue >= pricedCost ? GREEN_BG : RED_BG),
                14,
                pricedHoldings == 0 ? BORDER : (pricedValue >= pricedCost ? GREEN_BG : RED_BG)
        ));
        badges.addView(performance, new LinearLayout.LayoutParams(0, -2, 1));
        TextView localBadge = label("Local portfolio", 10, GOLD, true);
        localBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        localBadge.setBackground(rounded(GOLD_SOFT, 14, GOLD_SOFT));
        badges.addView(localBadge, margins(-2, -2, 6, 0, 0, 0));
        summary.addView(badges, margins(-1, -2, 0, 0, 0, 10));

        LinearLayout miniMetrics = horizontal();
        LinearLayout.LayoutParams investedParams = new LinearLayout.LayoutParams(0, -2, 1);
        miniMetrics.addView(miniMetric("INVESTED", "PKR " + format(totalCost)),
                investedParams);
        LinearLayout.LayoutParams positionsParams = new LinearLayout.LayoutParams(0, -2, 1);
        positionsParams.setMargins(dp(8), 0, 0, 0);
        miniMetrics.addView(miniMetric("POSITIONS", String.valueOf(holdings.size())),
                positionsParams);
        summary.addView(miniMetrics);
        portfolioContent.addView(summary, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout marketBanner = horizontal();
        marketBanner.setGravity(Gravity.CENTER_VERTICAL);
        marketBanner.setPadding(dp(12), dp(9), dp(10), dp(9));
        marketBanner.setBackground(rounded(GOLD_SOFT, 13, Color.rgb(245, 210, 145)));
        LinearLayout marketBannerCopy = vertical();
        marketBannerCopy.addView(label("Free PSX market data", 11, GOLD, true));
        String marketBannerDetail = stocks.isEmpty() ? "Waiting for public prices"
                : "Updated " + new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(market.updatedAt))
                + " · may be delayed";
        marketBannerCopy.addView(label(marketBannerDetail, 9, MUTED, false));
        marketBanner.addView(marketBannerCopy, new LinearLayout.LayoutParams(0, -2, 1));
        portfolioRefreshButton = buttonText("Refresh", Color.rgb(245, 158, 11), Color.WHITE);
        portfolioRefreshButton.setTextSize(10);
        portfolioRefreshButton.setOnClickListener(v -> refreshMarket(true));
        marketBanner.addView(portfolioRefreshButton);
        portfolioContent.addView(marketBanner, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout sectionHeader = horizontal();
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        sectionHeader.addView(label("Holdings", 15, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView addButton = buttonText("+ Add", TEAL, Color.WHITE);
        addButton.setTextSize(10);
        addButton.setPadding(dp(9), dp(5), dp(9), dp(5));
        addButton.setOnClickListener(v -> showHoldingEditor(null));
        sectionHeader.addView(addButton);
        portfolioContent.addView(sectionHeader, margins(-1, -2, 0, 0, 0, 8));

        if (holdings.isEmpty()) {
            LinearLayout empty = cardContainer();
            empty.setGravity(Gravity.CENTER);
            TextView emptyTitle = label("No holdings yet", 15, TEXT, true);
            emptyTitle.setGravity(Gravity.CENTER);
            empty.addView(emptyTitle);
            TextView emptyBody = label("Add a PSX symbol, share quantity and average buy price. Current value will use scraped PSX market prices.",
                    11, MUTED, false);
            emptyBody.setGravity(Gravity.CENTER);
            emptyBody.setLineSpacing(dp(2), 1f);
            empty.addView(emptyBody, margins(-1, -2, 0, 5, 0, 10));
            TextView emptyAction = buttonText("Add your first holding", TEAL, Color.WHITE);
            emptyAction.setOnClickListener(v -> showHoldingEditor(null));
            empty.addView(emptyAction, new LinearLayout.LayoutParams(-1, dp(42)));
            portfolioContent.addView(empty);
            return;
        }

        for (Holding holding : holdings) {
            portfolioContent.addView(holdingCard(holding), margins(-1, -2, 0, 0, 0, 9));
        }
    }

    private LinearLayout miniMetric(String title, String value) {
        LinearLayout box = vertical();
        box.setPadding(dp(8), dp(6), dp(7), dp(6));
        box.setBackground(rounded(PANEL_LIGHT, 11, BORDER));
        box.addView(label(title, 8, MUTED, true));
        box.addView(label(value, 11, TEXT, true), margins(-1, -2, 0, 3, 0, 0));
        return box;
    }

    private View holdingCard(Holding holding) {
        LinearLayout card = cardContainer();
        LinearLayout topRow = horizontal();
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView symbol = label(holding.symbol, 11, TEAL, true);
        symbol.setPadding(dp(8), dp(4), dp(8), dp(4));
        symbol.setBackground(rounded(TEAL_SOFT, 7, TEAL_SOFT));
        topRow.addView(symbol);

        Stock stock = findStock(holding.symbol);
        String companyName = stock == null ? holding.symbol : stock.name;
        TextView name = label(companyName, 11, TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
        nameParams.setMargins(dp(7), 0, dp(7), 0);
        topRow.addView(name, nameParams);

        if (stock != null && stock.current > 0) {
            double change = (stock.current - holding.averageCost) * holding.shares;
            double changePct = holding.averageCost == 0 ? 0
                    : (stock.current - holding.averageCost) / holding.averageCost * 100;
            TextView pnl = label((change >= 0 ? "+" : "") + formatPercent(changePct) + "%", 10,
                    change >= 0 ? GREEN : RED, true);
            pnl.setGravity(Gravity.CENTER);
            pnl.setPadding(dp(7), dp(4), dp(7), dp(4));
            pnl.setBackground(rounded(change >= 0 ? GREEN_BG : RED_BG, 14,
                    change >= 0 ? GREEN_BG : RED_BG));
            topRow.addView(pnl);
        }
        card.addView(topRow);

        LinearLayout metrics = horizontal();
        metrics.setPadding(0, 0, 0, 0);
        metrics.setBackgroundColor(Color.TRANSPARENT);
        addHoldingMetric(metrics, "SHARES", formatQuantity(holding.shares));
        addHoldingMetric(metrics, "AVG BUY", format(holding.averageCost));
        String liveValue = stock == null || stock.current <= 0
                ? "Unavailable" : "PKR " + format(holding.shares * stock.current);
        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        card.addView(divider, margins(-1, dp(1), 0, dp(6), 0, 6));
        addHoldingMetric(metrics, "VALUE", liveValue);
        card.addView(metrics);

        card.setOnClickListener(v -> showHoldingEditor(holding));
        return card;
    }

    private void addHoldingMetric(LinearLayout row, String title, String value) {
        LinearLayout metric = vertical();
        metric.addView(label(title, 8, MUTED, true));
        metric.addView(label(value, 10, TEXT, true), margins(-1, -2, 0, 2, 0, 0));
        row.addView(metric, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void showHoldingEditor(Holding existing) {
        LinearLayout form = vertical();
        form.setPadding(dp(20), dp(4), dp(20), 0);

        EditText symbolInput = new EditText(this);
        disableForceDark(symbolInput);
        symbolInput.setSingleLine(true);
        symbolInput.setHint("PSX symbol, e.g. OGDC");
        symbolInput.setTextSize(14);
        symbolInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        symbolInput.setTextColor(TEXT);
        symbolInput.setHintTextColor(MUTED);
        symbolInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        symbolInput.setPadding(dp(12), 0, dp(12), 0);
        if (existing != null) symbolInput.setText(existing.symbol);
        form.addView(symbolInput, margins(-1, dp(48), 0, 0, 0, 8));

        EditText sharesInput = new EditText(this);
        disableForceDark(sharesInput);
        sharesInput.setSingleLine(true);
        sharesInput.setHint("Number of shares");
        sharesInput.setTextSize(14);
        sharesInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        sharesInput.setTextColor(TEXT);
        sharesInput.setHintTextColor(MUTED);
        sharesInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        sharesInput.setPadding(dp(12), 0, dp(12), 0);
        if (existing != null) sharesInput.setText(formatQuantity(existing.shares));
        form.addView(sharesInput, margins(-1, dp(48), 0, 0, 0, 8));

        EditText costInput = new EditText(this);
        disableForceDark(costInput);
        costInput.setSingleLine(true);
        costInput.setHint("Average buy price (PKR)");
        costInput.setTextSize(14);
        costInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        costInput.setTextColor(TEXT);
        costInput.setHintTextColor(MUTED);
        costInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        costInput.setPadding(dp(12), 0, dp(12), 0);
        if (existing != null) costInput.setText(format(existing.averageCost));
        form.addView(costInput, new LinearLayout.LayoutParams(-1, dp(48)));

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add portfolio holding" : "Edit " + existing.symbol)
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null);
        if (existing != null) {
            builder.setNeutralButton("Remove", (dialog, which) -> {
                holdings.remove(existing);
                saveHoldings();
                renderPortfolio();
            });
        }

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String symbolValue = symbolInput.getText().toString().trim().toUpperCase(Locale.US);
            String sharesValue = sharesInput.getText().toString().trim();
            String costValue = costInput.getText().toString().trim();
            if (!symbolValue.matches("[A-Z0-9][A-Z0-9._&-]{0,15}")) {
                symbolInput.setError("Enter a valid PSX symbol");
                return;
            }

            double shares;
            double averageCost;
            try {
                shares = Double.parseDouble(sharesValue.replace(",", ""));
            } catch (NumberFormatException error) {
                sharesInput.setError("Enter a valid number");
                return;
            }
            try {
                averageCost = Double.parseDouble(costValue.replace(",", ""));
            } catch (NumberFormatException error) {
                costInput.setError("Enter a valid number");
                return;
            }
            if (Double.isNaN(shares) || Double.isInfinite(shares) || shares <= 0) {
                sharesInput.setError("Shares must be greater than zero");
                return;
            }
            if (Double.isNaN(averageCost) || Double.isInfinite(averageCost) || averageCost <= 0) {
                costInput.setError("Buy price must be greater than zero");
                return;
            }
            for (Holding holding : holdings) {
                if (holding != existing && holding.symbol.equalsIgnoreCase(symbolValue)) {
                    symbolInput.setError("This symbol is already in your portfolio");
                    return;
                }
            }

            Holding updated = new Holding();
            updated.symbol = symbolValue;
            updated.shares = shares;
            updated.averageCost = averageCost;
            int position = existing == null ? holdings.size() : holdings.indexOf(existing);
            if (existing != null) holdings.remove(existing);
            holdings.add(Math.max(0, Math.min(position, holdings.size())), updated);
            saveHoldings();
            renderPortfolio();
            dialog.dismiss();
        });
    }

    private Stock findStock(String symbol) {
        for (Stock stock : stocks) {
            if (stock.symbol.equalsIgnoreCase(symbol)) return stock;
        }
        return null;
    }

    private String formatQuantity(double value) {
        return new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private String formatPercent(double value) {
        return new DecimalFormat("+#,##0.0;-#,##0.0", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private void saveHoldings() {
        JSONArray items = new JSONArray();
        try {
            for (Holding holding : holdings) items.put(holding.toJson());
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("portfolio", items.toString())
                    .apply();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not save portfolio holdings.", error);
            Toast.makeText(this, "Portfolio could not be saved.", Toast.LENGTH_LONG).show();
        }
    }

    private void saveChecklist() {
        JSONArray items = new JSONArray();
        for (boolean checked : checklistState) items.put(checked);
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                .putString("analysisChecklist", items.toString())
                .apply();
    }

    private void showSettings() {
        new AlertDialog.Builder(this)
                .setTitle("Safar PSX Settings")
                .setMessage("Version " + BuildConfig.VERSION_NAME
                        + "\nMarket data refreshes automatically while the app is open."
                        + "\nYour watchlist, portfolio and checklist stay on this device."
                        + "\nCheck for a newer app version whenever you like.")
                .setNeutralButton("Check for updates", (dialog, which) -> checkForUpdates(true))
                .setPositiveButton("Done", null)
                .show();
    }

    private void checkForUpdates() {
        checkForUpdates(false);
    }

    private void checkForUpdates(boolean userRequested) {
        long now = System.currentTimeMillis();
        android.content.SharedPreferences preferences =
                getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        if (!userRequested && now - preferences.getLong("lastUpdateCheck", 0) < UPDATE_CHECK_INTERVAL_MS) return;
        if (updateCheckInProgress) {
            if (userRequested) Toast.makeText(this, "Update check is already running.", Toast.LENGTH_SHORT).show();
            return;
        }
        updateCheckInProgress = true;
        if (userRequested) {
            updateProgressDialog = new ProgressDialog(this);
            updateProgressDialog.setMessage("Checking for updates...");
            updateProgressDialog.setCancelable(false);
            updateProgressDialog.show();
        }

        executor.execute(() -> {
            try {
                AppUpdateManager.UpdateInfo update = AppUpdateManager.checkForUpdate(BuildConfig.VERSION_NAME);
                runOnUiThread(() -> {
                    updateCheckInProgress = false;
                    if (userRequested) dismissUpdateProgress();
                    if (isFinishing() || isDestroyed()) return;
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                            .putLong("lastUpdateCheck", System.currentTimeMillis())
                            .apply();
                    if (update != null) {
                        showUpdateDialog(update);
                    } else if (userRequested) {
                        Toast.makeText(this, "Safar PSX is up to date.", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (IOException | RuntimeException error) {
                Log.w("SafarPSX", "Automatic update check failed.", error);
                String detail = error.getMessage();
                String message = detail == null || detail.trim().isEmpty()
                        ? "Update check failed. Try again."
                        : "Update check failed: " + detail;
                runOnUiThread(() -> {
                    updateCheckInProgress = false;
                    if (userRequested) dismissUpdateProgress();
                    if (userRequested && !isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    }
                });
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
        setRefreshControls(true);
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
                    setRefreshControls(false);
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
                    setRefreshControls(false);
                    if (stocks.isEmpty()) {
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "PSX is unavailable; showing saved data.", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void setRefreshControls(boolean refreshing) {
        if (refreshButton != null) {
            refreshButton.setText(refreshing ? "…" : "↻");
            refreshButton.setEnabled(!refreshing);
        }
        if (portfolioRefreshButton != null) {
            portfolioRefreshButton.setText(refreshing ? "…" : "Refresh");
            portfolioRefreshButton.setEnabled(!refreshing);
        }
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
        indexChange.setBackground(rounded(market.change >= 0 ? GREEN_BG : RED_BG, 16,
                market.change >= 0 ? GREEN_BG : RED_BG));
        marketStatus.setText(market.status);
        volumeValue.setText(market.volume);
        rangeValue.setText(market.low + "–" + market.high);
        updatedAt.setText("Updated " + new SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(new Date(market.updatedAt)));
    }

    private void render() {
        if (stockList == null) return;
        updateHeader();
        renderPortfolio();
        if (stocksTitle != null) {
            stocksTitle.setText("watchlist".equals(activeTab) ? "Your saved stocks" : "PSX Market Watch");
        }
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
            String emptyText;
            if (stocks.isEmpty()) {
                emptyText = "Loading PSX market...";
            } else if ("watchlist".equals(direction) && watchlist.isEmpty()) {
                emptyText = "No saved stocks yet. Tap the star on a stock to save it.";
            } else {
                emptyText = "No matching stocks.";
            }
            LinearLayout empty = cardContainer();
            TextView message = label(emptyText, 12, MUTED, false);
            message.setGravity(Gravity.CENTER);
            empty.addView(message);
            stockList.addView(empty, margins(-1, -2, 0, 8, 0, 0));
            return;
        }

        for (Stock stock : visible) stockList.addView(stockCard(stock), margins(-1, -2, 0, 0, 0, 9));
    }

    private View stockCard(Stock stock) {
        LinearLayout card = horizontal();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(11), dp(11), dp(9), dp(11));
        card.setBackground(rounded(PANEL, 13, BORDER));
        card.setElevation(dp(1));

        LinearLayout details = vertical();
        LinearLayout tickerRow = horizontal();
        tickerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView ticker = label(stock.symbol, 10, TEAL, true);
        ticker.setPadding(dp(7), dp(3), dp(7), dp(3));
        ticker.setBackground(rounded(TEAL_SOFT, 6, TEAL_SOFT));
        tickerRow.addView(ticker);
        TextView name = label(stock.name.equals(stock.symbol) ? "Volume " + volume(stock.volume) : stock.name,
                10, MUTED, false);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
        nameParams.setMargins(dp(6), 0, 0, 0);
        tickerRow.addView(name, nameParams);
        details.addView(tickerRow);
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout price = vertical();
        price.setGravity(Gravity.RIGHT);
        price.addView(label(format(stock.current), 13, TEXT, true));
        TextView movement = label((stock.change >= 0 ? "+" : "") + format(stock.change), 10,
                stock.change >= 0 ? GREEN : RED, true);
        movement.setGravity(Gravity.CENTER);
        movement.setPadding(dp(5), dp(2), dp(5), dp(2));
        movement.setBackground(rounded(stock.change >= 0 ? GREEN_BG : RED_BG, 10,
                stock.change >= 0 ? GREEN_BG : RED_BG));
        price.addView(movement);
        card.addView(price, margins(-2, -2, 0, 0, 6, 0));

        TextView star = buttonText(watchlist.contains(stock.symbol) ? "★" : "☆",
                watchlist.contains(stock.symbol) ? GOLD_SOFT : PANEL_LIGHT,
                watchlist.contains(stock.symbol) ? GOLD : MUTED);
        star.setTextSize(18);
        star.setPadding(dp(4), 0, dp(4), 0);
        star.setOnClickListener(v -> {
            if (watchlist.contains(stock.symbol)) watchlist.remove(stock.symbol);
            else watchlist.add(stock.symbol);
            saveWatchlist();
            render();
        });
        card.addView(star, new LinearLayout.LayoutParams(dp(34), dp(38)));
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
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private String volume(double value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout horizontal() {
        LinearLayout row = new LinearLayout(this);
        disableForceDark(row);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private LinearLayout vertical() {
        LinearLayout column = new LinearLayout(this);
        disableForceDark(column);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        disableForceDark(view);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void disableForceDark(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) view.setForceDarkAllowed(false);
    }

    private TextView buttonText(String value, int background, int color) {
        TextView view = label(value, 12, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        int stroke = background == TEAL || background == GOLD_SOFT
                ? background : background == PANEL ? BORDER : background;
        view.setBackground(rounded(background, 10, stroke));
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

    private static class Holding {
        String symbol = "";
        double shares;
        double averageCost;

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("symbol", symbol);
            item.put("shares", shares);
            item.put("averageCost", averageCost);
            return item;
        }

        static Holding fromJson(JSONObject item) {
            Holding holding = new Holding();
            holding.symbol = item.optString("symbol", "").toUpperCase(Locale.US);
            holding.shares = item.optDouble("shares");
            holding.averageCost = item.optDouble("averageCost");
            return holding;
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
