package pk.safarpsx.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ProgressBar;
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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
    private static final int REQUEST_EXPORT_CSV = 7101;
    private static final int REQUEST_EXPORT_BACKUP = 7102;
    private static final int REQUEST_IMPORT_BACKUP = 7103;
    private static final int REQUEST_NOTIFICATIONS = 7104;
    private static final String SUMMARY_URL = "https://dps.psx.com.pk/market-watch";
    private static final String HOME_URL = "https://dps.psx.com.pk/";
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final long REFRESH_MS = 5 * 60 * 1000L;
    private static final long UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Stock> stocks = new ArrayList<>();
    private final Set<String> watchlist = new HashSet<>();
    private final Map<String, PriceAlert> priceAlerts = new LinkedHashMap<>();
    private final Map<String, LinearLayout> navItems = new LinkedHashMap<>();
    private final List<Holding> holdings = new ArrayList<>();
    private final List<DividendEntry> dividendEntries = new ArrayList<>();
    private JSONObject history = new JSONObject();
    private JSONArray portfolioHistory = new JSONArray();
    private Market market = new Market();
    private FrameLayout contentFrame;
    private ScrollView homeScroll;
    private ScrollView marketScroll;
    private ScrollView portfolioScroll;
    private ScrollView dividendScroll;
    private ScrollView alertsScroll;
    private ScrollView toolsScroll;
    private ScrollView advancedScroll;
    private ScrollView stockDetailScroll;
    private LinearLayout filterRow;
    private LinearLayout stockList;
    private LinearLayout homeContent;
    private LinearLayout portfolioContent;
    private LinearLayout dividendContent;
    private LinearLayout alertsContent;
    private LinearLayout toolsContent;
    private LinearLayout advancedContent;
    private LinearLayout stockDetailContent;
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
    private String selectedSector = "all";
    private String marketRefreshError = "";
    private String activeTab = "home";
    private String detailOriginTab = "market";
    private boolean loading;
    private boolean showingOfflineSnapshot;
    private boolean updateDialogShown;
    private boolean updateCheckInProgress;
    private boolean advancedDataLoading;
    private AlertDialog updateProgressDialog;
    private File pendingUpdateFile;
    private Stock selectedStock;
    private PsxDataScraper.CompanyData stockDetails;
    private String selectedDetailTab = "quote";
    private String selectedChartRange = "1M";
    private String detailLoadError = "";
    private String selectedNoticeFilter = "All";
    private String advancedSection = "Indices";
    private PsxDataScraper.AdvancedData advancedData;
    private String advancedDataError = "";
    private Stock.ScreenerCriteria screenerCriteria;

    private final Runnable periodicRefresh = new Runnable() {
        @Override
        public void run() {
            refreshMarket(false);
            checkForUpdates();
            refreshAnnouncementDataSilently();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        disableForceDark(getWindow().getDecorView());
        getWindow().setStatusBarColor(NAVY_DARK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getWindow().setNavigationBarColor(PANEL);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            getWindow().setNavigationBarColor(NAVY_DARK);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        loadPreferences();
        createNotificationChannel();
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
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                AppToast.makeText(this, "Price alert notifications are enabled.", Toast.LENGTH_SHORT).show();
            } else {
                AppToast.makeText(this, "Price alerts will still be checked when PSX prices refresh; notifications are disabled.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT_CSV || requestCode == REQUEST_EXPORT_BACKUP) {
            writeExport(uri, requestCode == REQUEST_EXPORT_CSV);
        } else if (requestCode == REQUEST_IMPORT_BACKUP) {
            confirmBackupRestore(uri);
        }
    }

    @Override
    public void onBackPressed() {
        if ("details".equals(activeTab)) {
            selectTab(detailOriginTab);
            return;
        }
        super.onBackPressed();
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
            AppToast.makeText(this, "Saved watchlist could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            JSONArray savedAlerts = new JSONArray(
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("priceAlerts", "[]"));
            for (int i = 0; i < savedAlerts.length(); i++) {
                JSONObject item = savedAlerts.optJSONObject(i);
                if (item == null) continue;
                PriceAlert alert = PriceAlert.fromJson(item);
                if (!alert.symbol.isEmpty() && alert.target > 0) priceAlerts.put(alert.symbol, alert);
            }
        } catch (JSONException error) {
            AppToast.makeText(this, "Saved price alerts could not be read.", Toast.LENGTH_SHORT).show();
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
            AppToast.makeText(this, "Saved portfolio could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            JSONArray savedDividends = new JSONArray(
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("dividendEntries", "[]"));
            for (int i = 0; i < savedDividends.length(); i++) {
                JSONObject item = savedDividends.optJSONObject(i);
                if (item == null) continue;
                DividendEntry entry = DividendEntry.fromJson(item);
                if (!entry.symbol.isEmpty() && entry.shares > 0 && entry.perShare > 0) {
                    dividendEntries.add(entry);
                }
            }
        } catch (JSONException error) {
            AppToast.makeText(this, "Saved dividend history could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            String savedHistory = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("history", "{}");
            history = new JSONObject(savedHistory);
        } catch (JSONException error) {
            history = new JSONObject();
        }

        try {
            String savedPortfolioHistory = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                    .getString("portfolioHistory", "[]");
            portfolioHistory = new JSONArray(savedPortfolioHistory);
        } catch (JSONException error) {
            AppToast.makeText(this, "Saved portfolio history could not be read.", Toast.LENGTH_SHORT).show();
        }

        try {
            String savedMarket = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString("market", "");
            if (!savedMarket.isEmpty()) {
                market = Market.fromJson(new JSONObject(savedMarket));
                stocks.clear();
                stocks.addAll(market.stocks);
                showingOfflineSnapshot = !stocks.isEmpty();
                hydrateStockMetadata();
            }
        } catch (JSONException error) {
            AppToast.makeText(this, "Saved market data could not be read.", Toast.LENGTH_SHORT).show();
        }
        try {
            String savedAdvanced = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                    .getString("advancedData", "");
            if (!savedAdvanced.isEmpty()) {
                advancedData = PsxDataScraper.AdvancedData.fromJson(new JSONObject(savedAdvanced));
            }
        } catch (JSONException error) {
            Log.w("SafarPSX", "Could not read cached advanced PSX data.", error);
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
        headerContainer.setPadding(0, 0, 0, dp(8));
        headerContainer.setBackground(headerBackground);

        LinearLayout header = horizontal();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(6), dp(14), dp(2));

        ImageView brandLogo = new ImageView(this);
        disableForceDark(brandLogo);
        brandLogo.setImageResource(R.drawable.ic_launcher_native);
        brandLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brandLogo.setContentDescription("Safar PSX logo");
        brandLogo.setBackground(rounded(Color.argb(35, 255, 255, 255), 10,
                Color.argb(70, 255, 255, 255)));
        brandLogo.setClipToOutline(true);
        header.addView(brandLogo, margins(dp(38), dp(38), 0, 0, 8, 0));

        LinearLayout brand = vertical();
        LinearLayout brandName = horizontal();
        brandName.addView(label("Safar", 16, Color.WHITE, true));
        brandName.addView(label("PSX", 16, Color.rgb(251, 191, 36), true));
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
        headerMeta.setPadding(dp(16), dp(5), dp(16), 0);
        headerMeta.addView(label("Welcome, Investor", 10, Color.rgb(226, 232, 240), true),
                new LinearLayout.LayoutParams(0, -2, 1));
        headerMeta.addView(label("Free PSX market data", 9, Color.rgb(203, 213, 225), false));
        headerContainer.addView(headerMeta);
        root.addView(headerContainer, margins(-1, -2, 0, 0, 0, 0));

        contentFrame = new FrameLayout(this);
        disableForceDark(contentFrame);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, 0, 1);
        contentParams.topMargin = -dp(10);
        root.addView(contentFrame, contentParams);

        homeScroll = buildHomePage();
        marketScroll = buildMarketPage();
        portfolioScroll = buildPortfolioPage();
        dividendScroll = buildDividendPage();
        alertsScroll = buildAlertsPage();
        toolsScroll = buildToolsPage();
        advancedScroll = buildAdvancedPage();
        contentFrame.addView(homeScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(marketScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(portfolioScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(dividendScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(alertsScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(toolsScroll, new FrameLayout.LayoutParams(-1, -1));
        contentFrame.addView(advancedScroll, new FrameLayout.LayoutParams(-1, -1));
        stockDetailScroll = buildStockDetailPage();
        contentFrame.addView(stockDetailScroll, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bottomNav = horizontal();
        bottomNav.setGravity(Gravity.CENTER);
        bottomNav.setPadding(dp(6), dp(3), dp(6), dp(3));
        bottomNav.setBackgroundColor(PANEL);
        bottomNav.setElevation(dp(8));
        addNavItem(bottomNav, "home", "⌂", "Home");
        addNavItem(bottomNav, "market", "📈", "Market");
        addNavItem(bottomNav, "watchlist", "★", "Watchlist");
        addNavItem(bottomNav, "portfolio", "💼", "Portfolio");
        addNavItem(bottomNav, "tools", "⌁", "Tools");
        addNavItem(bottomNav, "advanced", "◎", "Advanced");
        root.addView(bottomNav, margins(-1, dp(64), 0, 0, 0, 0));

        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int topInset;
            int bottomInset;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets statusInsets = insets.getInsets(
                        WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout());
                Insets navigationInsets = insets.getInsets(WindowInsets.Type.navigationBars());
                topInset = statusInsets.top;
                bottomInset = navigationInsets.bottom;
            } else {
                topInset = insets.getSystemWindowInsetTop();
                bottomInset = insets.getSystemWindowInsetBottom();
            }
            headerContainer.setPadding(0, topInset, 0, dp(14));
            bottomNav.setPadding(dp(6), dp(3), dp(6), dp(3) + bottomInset);
            LinearLayout.LayoutParams navParams =
                    (LinearLayout.LayoutParams) bottomNav.getLayoutParams();
            navParams.height = dp(64) + bottomInset;
            bottomNav.setLayoutParams(navParams);
            return insets;
        });
        root.requestApplyInsets();

        selectTab("home");
    }

    private ScrollView buildHomePage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        homeContent = vertical();
        homeContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(homeContent);
        return scroll;
    }

    private ScrollView buildMarketPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        LinearLayout page = vertical();
        page.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(page);

        LinearLayout indexCard = cardContainer();
        indexCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        indexCard.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 20));
        indexCard.setElevation(dp(4));
        LinearLayout indexTitleRow = horizontal();
        indexTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        indexTitleRow.addView(label("KSE-100 INDEX", 10, Color.rgb(203, 213, 225), true),
                new LinearLayout.LayoutParams(0, -2, 1));
        refreshButton = buttonText("↻", Color.argb(35, 255, 255, 255), Color.WHITE);
        refreshButton.setTextSize(16);
        refreshButton.setContentDescription("Refresh market data");
        refreshButton.setOnClickListener(v -> refreshMarket(true));
        indexTitleRow.addView(refreshButton, new LinearLayout.LayoutParams(dp(42), dp(42)));
        refreshButton.setPadding(dp(4), 0, dp(4), 0);
        indexCard.addView(indexTitleRow);
        LinearLayout indexLine = horizontal();
        indexLine.setGravity(Gravity.CENTER_VERTICAL);
        indexValue = label("--", 29, Color.WHITE, true);
        indexLine.addView(indexValue, new LinearLayout.LayoutParams(0, -2, 1));
        indexChange = label("--", 11, GREEN, true);
        indexChange.setGravity(Gravity.CENTER);
        indexChange.setPadding(dp(9), dp(5), dp(9), dp(5));
        indexChange.setBackground(rounded(GREEN_BG, 16, GREEN_BG));
        indexLine.addView(indexChange);
        indexCard.addView(indexLine, margins(-1, -2, 0, 3, 0, 5));
        updatedAt = label("Loading PSX market data...", 10, Color.rgb(203, 213, 225), false);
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
        searchInput.setContentDescription("Search stocks by ticker or company name");
        searchInput.setTextSize(14);
        searchInput.setPadding(dp(14), 0, dp(14), 0);
        searchInput.setBackground(rounded(PANEL, 12, BORDER));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        page.addView(searchInput, margins(-1, dp(46), 0, 0, 0, 9));

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        disableForceDark(filterScroll);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filterRow = horizontal();
        addFilter(filterRow, "All", "all");
        addFilter(filterRow, "Gainers", "gainers");
        addFilter(filterRow, "Losers", "losers");
        addFilter(filterRow, "Watchlist", "watchlist");
        addFilter(filterRow, "Near 52W high", "high52");
        addFilter(filterRow, "Near 52W low", "low52");
        filterScroll.addView(filterRow);
        page.addView(filterScroll, margins(-1, dp(48), 0, 0, 0, 8));

        LinearLayout screenerActions = horizontal();
        TextView filtersButton = buttonText("Advanced filters", TEAL_SOFT, TEAL);
        filtersButton.setTextSize(10);
        filtersButton.setOnClickListener(v -> showScreenerDialog());
        screenerActions.addView(filtersButton, margins(-2, dp(36), 0, 0, 7, 0));
        TextView clearFiltersButton = buttonText("Clear", PANEL, MUTED);
        clearFiltersButton.setTextSize(10);
        clearFiltersButton.setOnClickListener(v -> {
            screenerCriteria = null;
            direction = "all";
            selectedSector = "all";
            updateFilterStyles();
            render();
        });
        screenerActions.addView(clearFiltersButton, margins(-2, dp(36), 0, 0, 0, 0));
        page.addView(screenerActions, margins(-1, -2, 0, 0, 0, 7));

        LinearLayout sorting = horizontal();
        sorting.addView(label("Sort:", 11, MUTED, false), centeredParams());
        sortSpinner = new Spinner(this);
        disableForceDark(sortSpinner);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"Most active", "Price", "Change", "Name", "Near 52W high", "Near 52W low"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sortSpinner.setAdapter(adapter);
        sortSpinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BORDER));
        sortSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { render(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        sorting.addView(sortSpinner, new LinearLayout.LayoutParams(dp(144), dp(44)));
        TextView sectorButton = buttonText("Sector ▾", PANEL, MUTED);
        sectorButton.setTextSize(10);
        sectorButton.setPadding(dp(7), dp(5), dp(7), dp(5));
        sectorButton.setOnClickListener(v -> showSectorPicker());
        sorting.addView(sectorButton, margins(-2, dp(44), 5, 0, 0, 0));
        resultCount = label("", 11, MUTED, false);
        sorting.addView(resultCount, new LinearLayout.LayoutParams(0, -1, 1));
        resultCount.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        page.addView(sorting, margins(-1, -2, 0, 0, 0, 8));
        page.addView(label("52-week filters show shares within 5% of the cached high or low.",
                9, MUTED, false), margins(-1, -2, 0, 0, 0, 7));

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

    private ScrollView buildDividendPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        dividendContent = vertical();
        dividendContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(dividendContent);
        return scroll;
    }

    private ScrollView buildAlertsPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        alertsContent = vertical();
        alertsContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(alertsContent);
        return scroll;
    }

    private ScrollView buildToolsPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        toolsContent = vertical();
        toolsContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(toolsContent);
        return scroll;
    }

    private ScrollView buildAdvancedPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        advancedContent = vertical();
        advancedContent.setPadding(dp(14), dp(12), dp(14), dp(22));
        scroll.addView(advancedContent);
        return scroll;
    }

    private ScrollView buildStockDetailPage() {
        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(true);
        stockDetailContent = vertical();
        stockDetailContent.setPadding(dp(14), dp(34), dp(14), dp(22));
        scroll.addView(stockDetailContent);
        return scroll;
    }

    private void addNavItem(LinearLayout nav, String tab, String icon, String title) {
        LinearLayout item = vertical();
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(5), dp(5), dp(5), dp(5));
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(v -> selectTab(tab));
        TextView glyph = label(icon, 16, MUTED, true);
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
        homeScroll.setVisibility("home".equals(tab) ? View.VISIBLE : View.GONE);
        portfolioScroll.setVisibility("portfolio".equals(tab) ? View.VISIBLE : View.GONE);
        marketScroll.setVisibility(showMarket ? View.VISIBLE : View.GONE);
        dividendScroll.setVisibility("dividends".equals(tab) ? View.VISIBLE : View.GONE);
        alertsScroll.setVisibility("announcements".equals(tab) ? View.VISIBLE : View.GONE);
        toolsScroll.setVisibility("tools".equals(tab) ? View.VISIBLE : View.GONE);
        advancedScroll.setVisibility("advanced".equals(tab) ? View.VISIBLE : View.GONE);
        stockDetailScroll.setVisibility(View.GONE);

        if ("watchlist".equals(tab)) {
            direction = "watchlist";
        } else if ("market".equals(tab) && "watchlist".equals(direction)) {
            direction = "all";
        }
        updateNavigationStyles(tab);
        updateFilterStyles();
        render();
        if ("advanced".equals(tab) && (advancedData == null
                || System.currentTimeMillis() - advancedData.updatedAt > 30 * 60 * 1000L)) {
            refreshAdvancedData(false);
        }
    }

    private void updateNavigationStyles(String tab) {
        for (Map.Entry<String, LinearLayout> entry : navItems.entrySet()) {
            boolean selected = entry.getKey().equals(tab);
            LinearLayout item = entry.getValue();
            item.setBackground(rounded(selected ? TEAL_SOFT : Color.TRANSPARENT, 12,
                    selected ? TEAL_SOFT : Color.TRANSPARENT));
            for (int i = 0; i < item.getChildCount(); i++) {
                ((TextView) item.getChildAt(i)).setTextColor(selected ? TEAL : MUTED);
            }
        }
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
        chip.setPadding(dp(10), dp(5), dp(10), dp(5));
        chip.setMinHeight(dp(44));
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
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
        params.setMargins(0, 0, dp(7), 0);
        row.addView(chip, params);
        chip.setTag(value);
        updateFilterStyles();
    }

    private void showSectorPicker() {
        Set<String> sectors = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Stock stock : stocks) {
            if (!stock.sector.trim().isEmpty()) sectors.add(stock.sector.trim());
        }
        if (sectors.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Sector filter")
                    .setMessage("Sector data is loaded from PSX company pages. Open a stock's details first, then its sector will be available here.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        List<String> options = new ArrayList<>();
        options.add("All sectors");
        options.addAll(sectors);
        int checked = selectedSector.equals("all") ? 0 : options.indexOf(selectedSector);
        new AlertDialog.Builder(this)
                .setTitle("Filter by sector")
                .setSingleChoiceItems(options.toArray(new String[0]), checked, (dialog, which) -> {
                    selectedSector = which == 0 ? "all" : options.get(which);
                    dialog.dismiss();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean isNear52WeekHigh(Stock stock) {
        return stock.high52 > 0 && stock.current > 0
                && stock.current >= stock.high52 * 0.95;
    }

    private boolean isNear52WeekLow(Stock stock) {
        return stock.low52 > 0 && stock.current > 0
                && stock.current <= stock.low52 * 1.05;
    }

    private double distanceFrom52WeekHigh(Stock stock) {
        if (stock.high52 <= 0 || stock.current <= 0) return Double.POSITIVE_INFINITY;
        return Math.max(0, (stock.high52 - stock.current) / stock.high52);
    }

    private double distanceFrom52WeekLow(Stock stock) {
        if (stock.low52 <= 0 || stock.current <= 0) return Double.POSITIVE_INFINITY;
        return Math.max(0, (stock.current - stock.low52) / stock.low52);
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
                : (showingOfflineSnapshot ? "Offline snapshot · updated " : "Updated ")
                + new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(market.updatedAt))
                + (showingOfflineSnapshot ? "" : " · may be delayed");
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
            portfolioContent.addView(portfolioExportRow(), margins(-1, -2, 0, 0, 0, 8));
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
        portfolioContent.addView(portfolioExportRow(), margins(-1, -2, 0, 0, 0, 12));
        portfolioContent.addView(portfolioTrendCard(), margins(-1, -2, 0, 0, 0, 12));
        portfolioContent.addView(portfolioRiskCard(), margins(-1, -2, 0, 0, 0, 12));
        portfolioContent.addView(portfolioCostBasisCard(totalCost),
                margins(-1, -2, 0, 0, 0, 12));
        portfolioContent.addView(portfolioAllocationCard(pricedValue, pricedHoldings),
                margins(-1, -2, 0, 0, 0, 12));
    }

    private LinearLayout portfolioExportRow() {
        LinearLayout exportRow = horizontal();
        TextView backupButton = buttonText("Backup / Restore", PANEL, TEAL);
        backupButton.setTextSize(10);
        backupButton.setOnClickListener(v -> showBackupOptions());
        exportRow.addView(backupButton, new LinearLayout.LayoutParams(0, dp(42), 1));
        TextView csvButton = buttonText("Export CSV", PANEL, TEAL);
        csvButton.setTextSize(10);
        csvButton.setOnClickListener(v -> requestPortfolioCsvExport());
        exportRow.addView(csvButton, margins(0, dp(42), 8, 0, 0, 0));
        LinearLayout.LayoutParams csvParams = (LinearLayout.LayoutParams) csvButton.getLayoutParams();
        csvParams.weight = 1;
        csvButton.setLayoutParams(csvParams);
        return exportRow;
    }

    private LinearLayout portfolioAllocationCard(double pricedValue, int pricedHoldings) {
        LinearLayout card = cardContainer();
        card.addView(label("Portfolio allocation", 14, TEXT, true));
        card.addView(label("Based on available PSX prices; unpriced holdings are excluded.",
                9, MUTED, false), margins(-1, -2, 0, 3, 0, 8));
        if (pricedValue <= 0 || pricedHoldings == 0) {
            card.addView(label("Allocation is unavailable until holdings have PSX prices.",
                    10, MUTED, false));
            return card;
        }

        List<Holding> sorted = new ArrayList<>(holdings);
        Collections.sort(sorted, (left, right) -> {
            Stock leftStock = findStock(left.symbol);
            Stock rightStock = findStock(right.symbol);
            double leftValue = leftStock == null ? 0 : left.shares * leftStock.current;
            double rightValue = rightStock == null ? 0 : right.shares * rightStock.current;
            return Double.compare(rightValue, leftValue);
        });
        for (Holding holding : sorted) {
            Stock stock = findStock(holding.symbol);
            if (stock == null || stock.current <= 0) continue;
            double value = holding.shares * stock.current;
            double share = value / pricedValue;
            LinearLayout row = horizontal();
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView symbol = label(holding.symbol, 10, TEXT, true);
            row.addView(symbol, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(label(formatPercent(share * 100) + "%", 10, TEAL, true));
            row.addView(label("PKR " + format(value), 9, MUTED, false),
                    margins(-2, -2, 7, 0, 0, 0));
            card.addView(row, margins(-1, -2, 0, 3, 0, 2));
            android.widget.ProgressBar bar = new android.widget.ProgressBar(
                    this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgress((int) Math.round(share * 1000));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(TEAL));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(BORDER));
            bar.setContentDescription(holding.symbol + " is " + formatPercent(share * 100)
                    + " percent of priced portfolio value");
            card.addView(bar, margins(-1, dp(7), 0, 0, 0, 5));
        }
        return card;
    }

    private LinearLayout portfolioTrendCard() {
        LinearLayout card = cardContainer();
        card.addView(label("Portfolio performance", 14, TEXT, true));
        card.addView(label("Daily value snapshots are stored only on this device.",
                10, MUTED, false), margins(-1, -2, 0, 3, 0, 7));

        List<Double> values = new ArrayList<>();
        List<String> dates = new ArrayList<>();
        for (int i = Math.max(0, portfolioHistory.length() - 90); i < portfolioHistory.length(); i++) {
            JSONObject point = portfolioHistory.optJSONObject(i);
            if (point == null) continue;
            values.add(point.optDouble("value", Double.NaN));
            String date = point.optString("date");
            dates.add(date.length() >= 10 ? date.substring(5) : date);
        }
        if (values.isEmpty()) {
            card.addView(label("Add holdings and refresh PSX data to start your chart.",
                    11, MUTED, false));
        } else {
            TrendChartView chart = new TrendChartView(this, TEAL);
            chart.setData(values, dates);
            card.addView(chart, new LinearLayout.LayoutParams(-1, dp(155)));
            if (values.size() < 2) {
                card.addView(label("The trend will appear after more daily snapshots.",
                        10, MUTED, false));
            }
        }
        return card;
    }

    private LinearLayout portfolioRiskCard() {
        LinearLayout card = cardContainer();
        card.addView(label("Portfolio risk snapshot", 14, TEXT, true));
        card.addView(label("Calculated from daily values saved on this device; not a forecast.",
                9, MUTED, false), margins(-1, -2, 0, 3, 0, 8));

        List<Double> values = new ArrayList<>();
        for (int i = Math.max(0, portfolioHistory.length() - 90);
             i < portfolioHistory.length(); i++) {
            JSONObject point = portfolioHistory.optJSONObject(i);
            if (point == null) continue;
            double value = point.optDouble("value", Double.NaN);
            if (!Double.isNaN(value) && !Double.isInfinite(value) && value > 0) {
                values.add(value);
            }
        }

        LinearLayout metrics = horizontal();
        if (values.size() >= 3) {
            double peak = values.get(0);
            double maxDrawdown = 0;
            List<Double> returns = new ArrayList<>();
            for (int i = 1; i < values.size(); i++) {
                double previous = values.get(i - 1);
                double current = values.get(i);
                returns.add((current - previous) / previous);
                peak = Math.max(peak, current);
                maxDrawdown = Math.min(maxDrawdown, current / peak - 1);
            }

            double averageReturn = 0;
            for (double value : returns) averageReturn += value;
            averageReturn /= returns.size();
            double squaredDeviation = 0;
            for (double value : returns) {
                double difference = value - averageReturn;
                squaredDeviation += difference * difference;
            }
            double annualizedVolatility = Math.sqrt(
                    squaredDeviation / (returns.size() - 1)) * Math.sqrt(252) * 100;

            metrics.addView(miniMetric("MAX DRAWDOWN",
                            formatPercent(maxDrawdown * 100) + "%"),
                    new LinearLayout.LayoutParams(0, -2, 1));
            metrics.addView(miniMetric("ANNUALIZED VOLATILITY",
                            formatPercent(annualizedVolatility) + "%"),
                    margins(0, -2, 8, 0, 0, 0));
        } else {
            metrics.addView(miniMetric("MAX DRAWDOWN", "Need 3+ snapshots"),
                    new LinearLayout.LayoutParams(0, -2, 1));
            metrics.addView(miniMetric("VOLATILITY", "Need 3+ snapshots"),
                    margins(0, -2, 8, 0, 0, 0));
        }
        card.addView(metrics);

        LinearLayout unavailable = horizontal();
        unavailable.setGravity(Gravity.CENTER_VERTICAL);
        unavailable.addView(label("Beta vs KSE-100", 10, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        unavailable.addView(label("Not available", 9, GOLD, true));
        card.addView(unavailable, margins(-1, -2, 0, 8, 0, 0));
        card.addView(label("PSX index history is not stored with these portfolio snapshots. Holding changes can also affect historical risk readings.",
                9, MUTED, false));
        return card;
    }

    private LinearLayout portfolioCostBasisCard(double totalCost) {
        LinearLayout card = cardContainer();
        card.addView(label("Cost basis and tax", 14, TEXT, true));
        card.addView(label("Recorded cost basis  ·  PKR " + format(totalCost),
                11, TEAL, true), margins(-1, -2, 0, 4, 0, 3));
        card.addView(label("Cost basis uses the average buy price you entered for each holding. A tax estimate is unavailable because tax treatment depends on your status, transaction dates and applicable rules.",
                9, MUTED, false));
        return card;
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
            int pnlColor = change >= 0 ? GREEN : RED;
            int pnlBackground = change >= 0 ? GREEN_BG : RED_BG;
            LinearLayout pnl = vertical();
            pnl.setGravity(Gravity.CENTER);
            pnl.setPadding(dp(7), dp(3), dp(7), dp(3));
            pnl.setBackground(rounded(pnlBackground, 14, pnlBackground));
            pnl.addView(label((change >= 0 ? "+" : "") + formatPercent(changePct) + "%",
                    10, pnlColor, true));
            pnl.addView(label((change >= 0 ? "+" : "-") + "PKR "
                    + format(Math.abs(change)), 8, pnlColor, false));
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

        card.setContentDescription("View portfolio details for " + holding.symbol);
        card.setOnClickListener(v -> showHoldingDetails(holding));
        return card;
    }

    private void showHoldingDetails(Holding holding) {
        Stock stock = findStock(holding.symbol);
        String companyName = stock == null ? holding.symbol : stock.name;
        boolean hasPrice = stock != null && stock.current > 0;
        double currentValue = hasPrice ? holding.shares * stock.current : 0;
        double invested = holding.shares * holding.averageCost;
        double change = hasPrice ? currentValue - invested : 0;
        double changePercent = invested > 0 ? change / invested * 100 : 0;

        LinearLayout content = vertical();
        content.setPadding(dp(18), dp(4), dp(18), dp(4));
        LinearLayout priceCard = vertical();
        priceCard.setPadding(dp(14), dp(13), dp(14), dp(13));
        priceCard.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 17));
        priceCard.addView(label(companyName, 11, Color.rgb(203, 213, 225), true));
        priceCard.addView(label(hasPrice ? "PKR " + format(stock.current) : "Price unavailable",
                24, Color.WHITE, true), margins(-1, -2, 0, 3, 0, 3));
        priceCard.addView(label(hasPrice
                        ? (change >= 0 ? "+" : "-") + "PKR " + format(Math.abs(change))
                        + "  (" + formatPercent(changePercent) + "%) unrealized"
                        : "Latest PSX price is not available",
                10, hasPrice ? (change >= 0 ? Color.rgb(110, 231, 183)
                        : Color.rgb(252, 165, 165)) : Color.rgb(203, 213, 225), true));
        content.addView(priceCard, margins(-1, -2, 0, 0, 0, 10));

        LinearLayout metrics = horizontal();
        metrics.addView(miniMetric("SHARES", formatQuantity(holding.shares)),
                new LinearLayout.LayoutParams(0, -2, 1));
        metrics.addView(miniMetric("AVG. BUY", "PKR " + format(holding.averageCost)),
                margins(0, -2, 7, 0, 7, 0));
        metrics.addView(miniMetric("INVESTED", "PKR " + format(invested)),
                new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(metrics, margins(-1, -2, 0, 0, 0, 8));
        content.addView(label(hasPrice ? "Market value · PKR " + format(currentValue)
                        : "Market value · Waiting for a PSX price",
                10, TEXT, true), margins(-1, -2, 0, 0, 0, 2));
        content.addView(label("Tap Edit only when you want to change this holding.",
                9, MUTED, false), margins(-1, -2, 0, 5, 0, 0));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(holding.symbol + " holding")
                .setView(content)
                .setNegativeButton("Done", null)
                .setNeutralButton("Remove", null)
                .setPositiveButton("Edit holding", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialog.dismiss();
            showHoldingEditor(holding);
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Remove " + holding.symbol + " from portfolio?")
                        .setMessage("This only removes the saved holding from this device.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Remove", (confirm, which) -> {
                            holdings.remove(holding);
                            saveHoldings();
                            dialog.dismiss();
                            render();
                        })
                        .show());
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

    private Holding findHolding(String symbol) {
        for (Holding holding : holdings) {
            if (holding.symbol.equalsIgnoreCase(symbol)) return holding;
        }
        return null;
    }

    private void hydrateStockMetadata() {
        for (Stock stock : stocks) {
            PsxDataScraper.CompanyData cached = loadCachedCompany(stock.symbol);
            if (cached != null) updateStockMetadata(cached);
        }
    }

    private void updateStockMetadata(PsxDataScraper.CompanyData data) {
        Stock stock = findStock(data.symbol);
        if (stock == null) return;
        if (!data.sector.trim().isEmpty()) stock.sector = data.sector.trim();
        String highValue = mapValue(data.quote, "52 Week High", "52-Week High");
        String lowValue = mapValue(data.quote, "52 Week Low", "52-Week Low");
        if (!highValue.isEmpty() && !lowValue.isEmpty()) {
            stock.high52 = number(highValue);
            stock.low52 = number(lowValue);
        }
        String range = mapValue(data.quote, "52 Week Range", "52-Week Range");
        Matcher matcher = Pattern.compile("-?[\\d,]+(?:\\.\\d+)?").matcher(range.replace(",", ""));
        List<Double> endpoints = new ArrayList<>();
        while (matcher.find() && endpoints.size() < 2) {
            try {
                double value = Double.parseDouble(matcher.group());
                if (value > 0) endpoints.add(value);
            } catch (NumberFormatException ignored) {
                // Ignore malformed range endpoints from the public page.
            }
        }
        if (endpoints.size() >= 2) {
            stock.low52 = Math.min(endpoints.get(0), endpoints.get(1));
            stock.high52 = Math.max(endpoints.get(0), endpoints.get(1));
        }
    }

    private String formatQuantity(double value) {
        return new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private String formatPercent(double value) {
        return new DecimalFormat("+#,##0.0;-#,##0.0", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private String formatPercentPrecise(double value) {
        return new DecimalFormat("+#,##0.00;-#,##0.00",
                DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    private String formatCompact(double value) {
        if (value >= 1_000_000_000d) return format(value / 1_000_000_000d) + "B";
        if (value >= 1_000_000d) return format(value / 1_000_000d) + "M";
        if (value >= 1_000d) return format(value / 1_000d) + "K";
        return format(value);
    }

    private void saveHoldings() {
        JSONArray items = new JSONArray();
        try {
            for (Holding holding : holdings) items.put(holding.toJson());
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("portfolio", items.toString())
                    .apply();
            savePortfolioSnapshot();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not save portfolio holdings.", error);
            AppToast.makeText(this, "Portfolio could not be saved.", Toast.LENGTH_LONG).show();
        }
    }

    private void showSettings() {
        Dialog dialog = new Dialog(this);
        LinearLayout screen = vertical();
        screen.setBackgroundColor(BACKGROUND);

        LinearLayout header = horizontal();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(14));
        header.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 0));
        TextView back = buttonText("‹", Color.argb(35, 255, 255, 255), Color.WHITE);
        back.setTextSize(25);
        back.setContentDescription("Close settings");
        back.setOnClickListener(v -> dialog.dismiss());
        header.addView(back, margins(dp(42), dp(42), 0, 0, 12, 0));

        LinearLayout heading = vertical();
        heading.addView(label("Settings", 19, Color.WHITE, true));
        heading.addView(label("Manage your app and local data", 10,
                Color.rgb(203, 213, 225), false), margins(-1, -2, 0, 3, 0, 0));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        screen.addView(header);

        ScrollView scroll = new ScrollView(this);
        disableForceDark(scroll);
        scroll.setFillViewport(false);
        LinearLayout content = vertical();
        content.setPadding(dp(14), dp(16), dp(14), dp(12));
        scroll.addView(content);

        LinearLayout marketGroup = settingsGroup(content, "MARKET DATA");
        addSettingsRow(marketGroup, "↻", "Refresh PSX prices",
                "Update market data from the public PSX portal", "›",
                () -> {
                    dialog.dismiss();
                    refreshMarket(true);
                });

        LinearLayout dataGroup = settingsGroup(content, "YOUR DATA");
        addSettingsRow(dataGroup, "▣", "Backup or restore",
                "Save or restore your portfolio and watchlist", "›",
                () -> {
                    dialog.dismiss();
                    showBackupOptions();
                });
        addSettingsRow(dataGroup, "⇩", "Export portfolio CSV",
                "Create a spreadsheet of your current holdings", "›",
                () -> {
                    dialog.dismiss();
                    requestPortfolioCsvExport();
                });

        LinearLayout alertsGroup = settingsGroup(content, "PRICE ALERTS");
        addSettingsRow(alertsGroup, "◎", "Notifications",
                "Price alerts are checked when market data refreshes", "›",
                () -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        AppToast.makeText(this, "Price alert notifications are enabled.",
                                Toast.LENGTH_SHORT).show();
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        requestAlertNotificationPermission();
                    } else {
                        AppToast.makeText(this,
                                "Price alert notifications are managed by Android settings.",
                                Toast.LENGTH_SHORT).show();
                    }
                });

        LinearLayout aboutGroup = settingsGroup(content, "ABOUT");
        addSettingsRow(aboutGroup, "i", "App version",
                "Safar PSX " + BuildConfig.VERSION_NAME, "", null);
        addSettingsRow(aboutGroup, "↑", "Check for updates",
                "Look for the latest Safar PSX version", "›",
                () -> {
                    dialog.dismiss();
                    checkForUpdates(true);
                });
        addSettingsRow(aboutGroup, "↗", "Data and privacy",
                "Public PSX data; your saved information stays on this device.", "", null);

        TextView note = label("PSX data may be delayed. Safar PSX is for information only and does not provide investment advice.",
                10, MUTED, false);
        note.setLineSpacing(dp(2), 1f);
        content.addView(note, margins(-1, -2, 0, dp(8), 0, 0));
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        dialog.setContentView(screen);
        dialog.setCancelable(true);
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT);
            window.setStatusBarColor(NAVY_DARK);
            window.setNavigationBarColor(PANEL);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
        }
    }

    private LinearLayout settingsGroup(LinearLayout content, String title) {
        content.addView(label(title, 10, MUTED, true), margins(-1, -2, 2, 0, 2, 7));
        LinearLayout group = vertical();
        group.setBackground(rounded(PANEL, 17, BORDER));
        group.setElevation(dp(1));
        content.addView(group, margins(-1, -2, 0, 0, 0, 15));
        return group;
    }

    private void addSettingsRow(LinearLayout group, String icon, String title,
                                String subtitle, String trailing, Runnable action) {
        if (group.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(BORDER);
            group.addView(divider, margins(-1, dp(1), 0, dp(1), 0, 1));
        }

        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView iconView = label(icon, 17, TEAL, true);
        iconView.setGravity(Gravity.CENTER);
        iconView.setBackground(rounded(TEAL_SOFT, 11, TEAL_SOFT));
        row.addView(iconView, margins(dp(38), dp(38), 0, 0, 11, 0));

        LinearLayout copy = vertical();
        copy.addView(label(title, 12, TEXT, true));
        if (!subtitle.isEmpty()) {
            TextView detail = label(subtitle, 9, MUTED, false);
            detail.setMaxLines(2);
            detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
            copy.addView(detail, margins(-1, -2, 0, 2, 0, 0));
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

        if (!trailing.isEmpty()) {
            TextView end = label(trailing, 20, MUTED, false);
            end.setGravity(Gravity.CENTER);
            row.addView(end, new LinearLayout.LayoutParams(dp(26), -2));
        }
        if (action != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(TEAL_SOFT),
                    null, rounded(PANEL, 14, PANEL)));
            row.setOnClickListener(v -> action.run());
        }
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showBackupOptions() {
        String[] options = {"Export full backup", "Restore from backup", "Export portfolio CSV"};
        new AlertDialog.Builder(this)
                .setTitle("Backup and export")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) requestBackupExport();
                    else if (which == 1) requestBackupImport();
                    else requestPortfolioCsvExport();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void requestBackupExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "safar-psx-backup.json");
        try {
            startActivityForResult(intent, REQUEST_EXPORT_BACKUP);
        } catch (ActivityNotFoundException error) {
            AppToast.makeText(this, "No file manager is available to save the backup.", Toast.LENGTH_LONG).show();
        }
    }

    private void requestBackupImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        try {
            startActivityForResult(intent, REQUEST_IMPORT_BACKUP);
        } catch (ActivityNotFoundException error) {
            AppToast.makeText(this, "No file manager is available to open the backup.", Toast.LENGTH_LONG).show();
        }
    }

    private void requestPortfolioCsvExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "safar-psx-portfolio.csv");
        try {
            startActivityForResult(intent, REQUEST_EXPORT_CSV);
        } catch (ActivityNotFoundException error) {
            AppToast.makeText(this, "No file manager is available to export the portfolio.", Toast.LENGTH_LONG).show();
        }
    }

    private void writeExport(Uri uri, boolean csv) {
        String content;
        try {
            content = csv ? portfolioCsv() : createBackupJson().toString(2);
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not prepare export data.", error);
            AppToast.makeText(this, "Export data could not be prepared.", Toast.LENGTH_LONG).show();
            return;
        }
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null) throw new IOException("The selected file could not be opened.");
            output.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            AppToast.makeText(this, csv ? "Portfolio CSV exported." : "Safar PSX backup exported.",
                    Toast.LENGTH_LONG).show();
        } catch (IOException error) {
            Log.e("SafarPSX", "Could not write export.", error);
            AppToast.makeText(this, "Export failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private JSONObject createBackupJson() throws JSONException {
        JSONObject backup = new JSONObject();
        JSONObject saved = new JSONObject();
        backup.put("formatVersion", 1);
        backup.put("appVersion", BuildConfig.VERSION_NAME);
        backup.put("exportedAt", System.currentTimeMillis());
        Map<String, ?> values = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            if (!isBackupDataKey(entry.getKey())) continue;
            Object value = entry.getValue();
            if (value instanceof String || value instanceof Number || value instanceof Boolean) {
                saved.put(entry.getKey(), value);
            }
        }
        backup.put("preferences", saved);
        return backup;
    }

    private String portfolioCsv() {
        StringBuilder csv = new StringBuilder();
        csv.append("Symbol,Company,Sector,Shares,Average Buy (PKR),Current Price (PKR),")
                .append("Market Value (PKR),Unrealized P/L (PKR),Unrealized P/L (%),Market Data Retrieved\r\n");
        String updated = market.updatedAt > 0
                ? new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date(market.updatedAt)) : "";
        for (Holding holding : holdings) {
            Stock stock = findStock(holding.symbol);
            double price = stock == null ? 0 : stock.current;
            double value = price > 0 ? holding.shares * price : 0;
            double pnl = price > 0 ? (price - holding.averageCost) * holding.shares : 0;
            double pnlPercent = price > 0 ? (price - holding.averageCost) / holding.averageCost * 100 : 0;
            csv.append(csvCell(holding.symbol)).append(',')
                    .append(csvCell(stock == null ? holding.symbol : stock.name)).append(',')
                    .append(csvCell(stock == null ? "" : stock.sector)).append(',')
                    .append(formatQuantity(holding.shares)).append(',')
                    .append(format(holding.averageCost)).append(',')
                    .append(price > 0 ? format(price) : "").append(',')
                    .append(price > 0 ? format(value) : "").append(',')
                    .append(price > 0 ? format(pnl) : "").append(',')
                    .append(price > 0 ? formatPercent(pnlPercent) : "").append(',')
                    .append(csvCell(price > 0 ? updated : "Unavailable"))
                    .append("\r\n");
        }
        return csv.toString();
    }

    private String csvCell(String value) {
        String safe = value == null ? "" : value.replace("\"", "\"\"");
        if (safe.matches("(?s)^\\s*[=+\\-@].*")) safe = "'" + safe;
        return "\"" + safe + "\"";
    }

    private void confirmBackupRestore(Uri uri) {
        new AlertDialog.Builder(this)
                .setTitle("Restore Safar PSX backup?")
                .setMessage("This replaces the app's saved watchlist, portfolio, dividend records, alerts, and history with the selected backup.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (dialog, which) -> restoreBackup(uri))
                .show();
    }

    private void restoreBackup(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            if (input == null) throw new IOException("The selected backup could not be opened.");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            JSONObject backup = new JSONObject(
                    new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
            if (backup.optInt("formatVersion") != 1) {
                throw new IOException("This backup format is not supported.");
            }
            JSONObject saved = backup.optJSONObject("preferences");
            if (saved == null) throw new IOException("The selected file is not a Safar PSX backup.");
            validateBackup(saved);
            restorePreferences(saved);
            AppToast.makeText(this, "Backup restored.", Toast.LENGTH_SHORT).show();
            recreate();
        } catch (IOException | JSONException error) {
            Log.e("SafarPSX", "Could not restore backup.", error);
            AppToast.makeText(this, "Backup could not be restored: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void validateBackup(JSONObject saved) throws IOException, JSONException {
        new JSONArray(saved.getString("watchlist"));
        new JSONArray(saved.getString("portfolio"));
        new JSONArray(saved.getString("analysisChecklist"));
        new JSONObject(saved.getString("history"));
        new JSONArray(saved.getString("portfolioHistory"));
        new JSONObject(saved.getString("market"));
        new JSONArray(saved.getString("priceAlerts"));
        if (saved.has("dividendEntries")) new JSONArray(saved.getString("dividendEntries"));
    }

    private void restorePreferences(JSONObject saved) {
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith("company_")) editor.remove(key);
        }
        if (!saved.has("dividendEntries")) editor.putString("dividendEntries", "[]");
        Iterator<String> keys = saved.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!isBackupDataKey(key)) continue;
            Object value = saved.opt(key);
            if (value instanceof String) editor.putString(key, (String) value);
            else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else if (value instanceof Number) editor.putLong(key, ((Number) value).longValue());
        }
        editor.apply();
    }

    private boolean isBackupDataKey(String key) {
        return key.equals("portfolio") || key.equals("watchlist")
                || key.equals("analysisChecklist") || key.equals("history")
                || key.equals("portfolioHistory") || key.equals("market")
                || key.equals("priceAlerts") || key.equals("dividendEntries")
                || key.startsWith("company_");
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
            if (userRequested) AppToast.makeText(this, "Update check is already running.", Toast.LENGTH_SHORT).show();
            return;
        }
        updateCheckInProgress = true;
        if (userRequested) {
            showUpdateProgress("Checking for updates...");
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
                        AppToast.makeText(this, "Safar PSX is up to date.", Toast.LENGTH_SHORT).show();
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
                        AppToast.makeText(this, message, Toast.LENGTH_LONG).show();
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
        showUpdateProgress("Downloading update...");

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
                        AppToast.makeText(this, "Could not download the update. Please try again.", Toast.LENGTH_LONG).show();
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

    private void showUpdateProgress(String message) {
        dismissUpdateProgress();
        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(22), dp(20), dp(22), dp(20));

        ProgressBar spinner = new ProgressBar(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(TEAL));
        }
        row.addView(spinner, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView status = label(message, 14, TEXT, true);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(0, -2, 1);
        statusParams.leftMargin = dp(16);
        row.addView(status, statusParams);

        updateProgressDialog = new AlertDialog.Builder(this)
                .setView(row)
                .setCancelable(false)
                .create();
        updateProgressDialog.show();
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
                            AppToast.makeText(this, "Open Android settings and allow Safar PSX to install apps.", Toast.LENGTH_LONG).show();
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
                        AppToast.makeText(this, "Could not start the update installer. Please try again.", Toast.LENGTH_LONG).show();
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
                    hydrateStockMetadata();
                    showingOfflineSnapshot = false;
                    marketRefreshError = "";
                    checkPriceAlerts();
                    saveMarket();
                    saveDailyHistory();
                    loading = false;
                    updateHeader();
                    render();
                    setRefreshControls(false);
                    if (showMessage) AppToast.makeText(this, "PSX data updated", Toast.LENGTH_SHORT).show();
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
                    showingOfflineSnapshot = !stocks.isEmpty();
                    marketRefreshError = message;
                    if (updatedAt != null) updateHeader();
                    setRefreshControls(false);
                    render();
                    if (stocks.isEmpty()) {
                        AppToast.makeText(this, message, Toast.LENGTH_LONG).show();
                    } else {
                        AppToast.makeText(this, "PSX is unavailable; showing saved data.", Toast.LENGTH_SHORT).show();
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
        for (Element item : home.select(".marketIndices__details[data-name]")) {
            String code = item.attr("data-name").trim().toUpperCase(Locale.US);
            if (code.isEmpty()) continue;
            IndexData indexData = new IndexData();
            indexData.code = code;
            indexData.current = number(item.attr("data-close"));
            String changeText = item.selectFirst(".marketIndices__change") == null
                    ? "" : item.selectFirst(".marketIndices__change").text();
            indexData.changePercent = number(match(changeText, "\\((-?[\\d,.]+)%\\)", "0"));
            for (Element stat : item.select(".stats_item")) {
                String statLabel = stat.select(".stats_label").text().trim().toLowerCase(Locale.US);
                String statValue = stat.select(".stats_value").text().trim();
                if ("high".equals(statLabel)) indexData.high = statValue;
                else if ("low".equals(statLabel)) indexData.low = statValue;
                else if ("volume".equals(statLabel)) indexData.volume = statValue;
            }
            result.indices.add(indexData);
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
            if (columns.containsKey("sector")) {
                stock.sector = cells.get(columns.get("sector")).text().trim();
            }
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
        marketStatus.setText(showingOfflineSnapshot ? "Offline snapshot" : market.status);
        volumeValue.setText(market.volume);
        rangeValue.setText(market.low + "–" + market.high);
        String refreshLabel = (showingOfflineSnapshot ? "Offline snapshot · saved " : "Retrieved ")
                + new SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(new Date(market.updatedAt));
        if (!marketRefreshError.isEmpty() && showingOfflineSnapshot) {
            String errorSummary = marketRefreshError.length() > 80
                    ? marketRefreshError.substring(0, 77) + "…" : marketRefreshError;
            refreshLabel += " · Refresh failed: " + errorSummary;
        }
        updatedAt.setText(refreshLabel);
        updatedAt.setMaxLines(3);
        updatedAt.setEllipsize(android.text.TextUtils.TruncateAt.END);
    }

    private void render() {
        if (stockList == null) return;
        updateHeader();
        renderHome();
        renderPortfolio();
        renderDividends();
        renderAlerts();
        renderTools();
        renderAdvanced();
        if ("details".equals(activeTab) && selectedStock != null) {
            Stock latest = findStock(selectedStock.symbol);
            if (latest != null) selectedStock = latest;
            renderStockDetails();
        }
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
                    || (direction.equals("watchlist") && watchlist.contains(stock.symbol))
                    || (direction.equals("high52") && isNear52WeekHigh(stock))
                    || (direction.equals("low52") && isNear52WeekLow(stock));
            boolean sectorMatches = selectedSector.equals("all")
                    || stock.sector.equalsIgnoreCase(selectedSector);
            PsxDataScraper.CompanyData company = screenerCriteria != null
                    && screenerCriteria.needsFundamentals()
                    ? loadCachedCompany(stock.symbol) : null;
            boolean screenerMatches = screenerCriteria == null
                    || screenerCriteria.matches(stock, company);
            if (matches && directionMatches && sectorMatches && screenerMatches) visible.add(stock);
        }

        int sort = sortSpinner == null ? 0 : sortSpinner.getSelectedItemPosition();
        Collections.sort(visible, new Comparator<Stock>() {
            @Override
            public int compare(Stock left, Stock right) {
                if (sort == 1) return Double.compare(right.current, left.current);
                if (sort == 2) return Double.compare(right.change, left.change);
                if (sort == 3) return left.symbol.compareToIgnoreCase(right.symbol);
                if (sort == 4) return Double.compare(distanceFrom52WeekHigh(left), distanceFrom52WeekHigh(right));
                if (sort == 5) return Double.compare(distanceFrom52WeekLow(left), distanceFrom52WeekLow(right));
                return Double.compare(right.volume, left.volume);
            }
        });

        if (resultCount != null) {
            resultCount.setText(visible.size() + " stocks"
                    + (selectedSector.equals("all") ? "" : " · " + selectedSector)
                    + (screenerCriteria == null ? "" : " · Filters active"));
        }
        if (visible.isEmpty()) {
            String emptyText;
            if (stocks.isEmpty()) {
                emptyText = "Loading PSX market...";
            } else if ("watchlist".equals(direction) && watchlist.isEmpty()) {
                emptyText = "No saved stocks yet. Tap the star on a stock to save it.";
            } else if ((direction.equals("high52") || direction.equals("low52"))
                    && visible.isEmpty()) {
                emptyText = "No matching 52-week data is cached yet. Open a stock to load its PSX company data.";
            } else if (!selectedSector.equals("all") && visible.isEmpty()) {
                emptyText = "No stocks match this cached sector. Open company details to load sector data.";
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

    private void renderHome() {
        if (homeContent == null) return;
        int previousScrollY = homeScroll.getScrollY();
        homeContent.removeAllViews();

        LinearLayout marketHeading = horizontal();
        marketHeading.setGravity(Gravity.CENTER_VERTICAL);
        marketHeading.addView(label("Today at PSX", 17, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        String marketLabel = showingOfflineSnapshot ? "Saved prices"
                : loading ? "Updating" : market.status.isEmpty() ? "Market data" : market.status;
        TextView marketBadge = label(marketLabel, 9, showingOfflineSnapshot ? GOLD : TEAL, true);
        marketBadge.setPadding(dp(9), dp(6), dp(9), dp(6));
        marketBadge.setBackground(rounded(showingOfflineSnapshot ? GOLD_SOFT : TEAL_SOFT,
                14, showingOfflineSnapshot ? GOLD_SOFT : TEAL_SOFT));
        marketHeading.addView(marketBadge);
        homeContent.addView(marketHeading, margins(-1, -2, 0, 0, 0, 9));

        LinearLayout marketCard = vertical();
        marketCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        marketCard.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 20));
        marketCard.setElevation(dp(4));
        LinearLayout marketTop = horizontal();
        marketTop.setGravity(Gravity.CENTER_VERTICAL);
        marketTop.addView(label("KSE-100 INDEX", 9, Color.rgb(203, 213, 225), true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView openMarket = label("Market →", 10, Color.rgb(153, 246, 228), true);
        openMarket.setPadding(dp(8), dp(5), dp(2), dp(5));
        openMarket.setOnClickListener(v -> selectTab("market"));
        marketTop.addView(openMarket);
        marketCard.addView(marketTop);

        LinearLayout indexRow = horizontal();
        indexRow.setGravity(Gravity.CENTER_VERTICAL);
        indexRow.addView(label(market.index > 0 ? format(market.index) : "--",
                26, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView indexMove = label((market.change >= 0 ? "+" : "")
                + format(market.change) + "%", 10,
                market.change >= 0 ? Color.rgb(110, 231, 183) : Color.rgb(252, 165, 165), true);
        indexMove.setPadding(dp(8), dp(5), dp(8), dp(5));
        indexMove.setBackground(rounded(Color.argb(35, 255, 255, 255), 14,
                Color.argb(35, 255, 255, 255)));
        indexRow.addView(indexMove);
        marketCard.addView(indexRow, margins(-1, -2, 0, 4, 0, 4));

        String updated = market.updatedAt > 0
                ? (showingOfflineSnapshot ? "Saved snapshot · " : "Updated · ")
                + new SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
                .format(new Date(market.updatedAt))
                : "Waiting for PSX market data";
        marketCard.addView(label(updated, 9, Color.rgb(203, 213, 225), false));
        homeContent.addView(marketCard, margins(-1, -2, 0, 0, 0, 12));

        double invested = 0;
        double currentValue = 0;
        double pricedCost = 0;
        int pricedCount = 0;
        for (Holding holding : holdings) {
            double cost = holding.shares * holding.averageCost;
            invested += cost;
            Stock stock = findStock(holding.symbol);
            if (stock != null && stock.current > 0) {
                currentValue += holding.shares * stock.current;
                pricedCost += cost;
                pricedCount++;
            }
        }

        LinearLayout portfolioCard = cardContainer();
        LinearLayout portfolioHeading = horizontal();
        portfolioHeading.setGravity(Gravity.CENTER_VERTICAL);
        portfolioHeading.addView(label("My portfolio", 14, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView viewPortfolio = label("Details →", 10, TEAL, true);
        viewPortfolio.setOnClickListener(v -> selectTab("portfolio"));
        portfolioHeading.addView(viewPortfolio);
        portfolioCard.addView(portfolioHeading);

        String currentValueText = holdings.isEmpty() ? "Add your first holding"
                : pricedCount == 0 ? "Waiting for PSX prices" : "PKR " + format(currentValue);
        portfolioCard.addView(label(currentValueText, 23, TEXT, true),
                margins(-1, -2, 0, 3, 0, 2));
        if (!holdings.isEmpty() && pricedCount > 0) {
            double pnl = currentValue - pricedCost;
            String pnlText = (pnl >= 0 ? "+" : "-") + "PKR " + format(Math.abs(pnl))
                    + "  (" + formatPercent(pricedCost == 0 ? 0 : pnl / pricedCost * 100) + "%)";
            TextView performance = label(pnlText, 10, pnl >= 0 ? GREEN : RED, true);
            portfolioCard.addView(performance, margins(-1, -2, 0, 0, 0, 9));
        }

        LinearLayout portfolioMetrics = horizontal();
        portfolioMetrics.addView(miniMetric("INVESTED", "PKR " + format(invested)),
                new LinearLayout.LayoutParams(0, -2, 1));
        portfolioMetrics.addView(miniMetric("LIVE VALUE",
                        pricedCount == 0 ? "--" : "PKR " + format(currentValue)),
                margins(0, -2, 8, 0, 0, 0));
        portfolioCard.addView(portfolioMetrics);
        if (pricedCount < holdings.size() && !holdings.isEmpty()) {
            portfolioCard.addView(label(pricedCount + " of " + holdings.size()
                            + " holdings have a current PSX price.",
                    9, MUTED, false), margins(-1, -2, 0, 0, 0, 0));
        }
        homeContent.addView(portfolioCard, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout quickActions = horizontal();
        quickActions.addView(homeAction("＋ Holding", () -> showHoldingEditor(null)),
                new LinearLayout.LayoutParams(0, dp(44), 1));
        quickActions.addView(homeAction("＋ Dividend", () -> showDividendEditor(null)),
                margins(0, dp(44), 7, 0, 7, 0));
        quickActions.addView(homeAction("★ Watchlist", () -> selectTab("watchlist")),
                new LinearLayout.LayoutParams(0, dp(44), 1));
        homeContent.addView(quickActions, margins(-1, -2, 0, 0, 0, 14));

        LinearLayout holdingsHeader = horizontal();
        holdingsHeader.setGravity(Gravity.CENTER_VERTICAL);
        holdingsHeader.addView(label("Holdings", 14, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView allHoldings = label("View all →", 10, TEAL, true);
        allHoldings.setOnClickListener(v -> selectTab("portfolio"));
        holdingsHeader.addView(allHoldings);
        homeContent.addView(holdingsHeader, margins(-1, -2, 0, 0, 0, 8));

        if (holdings.isEmpty()) {
            LinearLayout empty = cardContainer();
            empty.addView(label("Your holdings will appear here.",
                    11, MUTED, false));
            TextView add = buttonText("Add a holding", TEAL, Color.WHITE);
            add.setOnClickListener(v -> showHoldingEditor(null));
            empty.addView(add, margins(-1, dp(44), 0, 9, 0, 0));
            homeContent.addView(empty);
        } else {
            for (int i = 0; i < Math.min(3, holdings.size()); i++) {
                homeContent.addView(holdingCard(holdings.get(i)),
                        margins(-1, -2, 0, 0, 0, 8));
            }
        }

        LinearLayout dividendSummary = horizontal();
        dividendSummary.setGravity(Gravity.CENTER_VERTICAL);
        dividendSummary.setPadding(dp(13), dp(11), dp(13), dp(11));
        dividendSummary.setBackground(rounded(GOLD_SOFT, 15, Color.rgb(245, 210, 145)));
        LinearLayout dividendCopy = vertical();
        dividendCopy.addView(label("Dividend income", 11, GOLD, true));
        dividendCopy.addView(label("PKR " + format(totalDividendIncome()),
                14, TEXT, true), margins(-1, -2, 0, 2, 0, 0));
        dividendSummary.addView(dividendCopy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView dividendLink = buttonText("View", GOLD, Color.WHITE);
        dividendLink.setOnClickListener(v -> selectTab("dividends"));
        dividendSummary.addView(dividendLink);
        dividendSummary.setOnClickListener(v -> selectTab("dividends"));
        homeContent.addView(dividendSummary, margins(-1, -2, 0, 0, 0, 14));

        renderHomeMovers();
        homeContent.post(() -> homeScroll.scrollTo(0, previousScrollY));
    }

    private TextView homeAction(String title, Runnable action) {
        TextView button = buttonText(title, PANEL, TEAL);
        button.setTextSize(9);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void renderHomeMovers() {
        LinearLayout heading = horizontal();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(label("Market movers", 14, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView seeMarket = label("See market →", 10, TEAL, true);
        seeMarket.setOnClickListener(v -> selectTab("market"));
        heading.addView(seeMarket);
        homeContent.addView(heading, margins(-1, -2, 0, 0, 0, 8));

        if (stocks.isEmpty()) {
            LinearLayout empty = cardContainer();
            empty.addView(label("Market movers will appear when PSX prices are available.",
                    10, MUTED, false));
            homeContent.addView(empty);
            return;
        }

        Stock bestGainer = null;
        Stock biggestLoser = null;
        for (Stock stock : stocks) {
            if (stock.change > 0 && (bestGainer == null || stock.change > bestGainer.change)) {
                bestGainer = stock;
            }
            if (stock.change < 0 && (biggestLoser == null || stock.change < biggestLoser.change)) {
                biggestLoser = stock;
            }
        }
        LinearLayout row = horizontal();
        if (bestGainer != null) {
            row.addView(homeMoverCard("TOP GAINER", bestGainer, true),
                    new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (biggestLoser != null) {
            LinearLayout.LayoutParams loserParams = new LinearLayout.LayoutParams(0, -2, 1);
            loserParams.setMargins(dp(bestGainer == null ? 0 : 8), 0, 0, 0);
            row.addView(homeMoverCard("TOP DECLINER", biggestLoser, false), loserParams);
        }
        if (row.getChildCount() == 0) {
            LinearLayout unchanged = cardContainer();
            unchanged.addView(label("No positive or negative movers in the current snapshot.",
                    10, MUTED, false));
            homeContent.addView(unchanged);
        } else {
            homeContent.addView(row);
        }
    }

    private View homeMoverCard(String title, Stock stock, boolean positive) {
        LinearLayout card = vertical();
        card.setPadding(dp(12), dp(11), dp(12), dp(11));
        card.setBackground(rounded(PANEL, 15, BORDER));
        card.setElevation(dp(1));
        card.addView(label(title, 8, MUTED, true));
        card.addView(label(stock.symbol, 13, TEXT, true), margins(-1, -2, 0, 5, 0, 2));
        card.addView(label((positive ? "+" : "") + format(stock.change) + "%",
                13, positive ? GREEN : RED, true));
        card.addView(label("PKR " + format(stock.current), 9, MUTED, false),
                margins(-1, -2, 0, 3, 0, 0));
        card.setOnClickListener(v -> openStockDetails(stock));
        return card;
    }

    private double totalDividendIncome() {
        double total = 0;
        for (DividendEntry entry : dividendEntries) {
            total += entry.shares * entry.perShare;
        }
        return total;
    }

    private void showScreenerDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = vertical();
        form.setPadding(dp(18), dp(10), dp(18), dp(10));

        Spinner sector = new Spinner(this);
        List<String> sectors = new ArrayList<>();
        sectors.add("All sectors");
        Set<String> seenSectors = new HashSet<>();
        for (Stock stock : stocks) {
            if (!stock.sector.trim().isEmpty() && seenSectors.add(stock.sector.trim())) {
                sectors.add(stock.sector.trim());
            }
        }
        sector.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, sectors));
        if (screenerCriteria != null && !screenerCriteria.sector.isEmpty()) {
            int selected = sectors.indexOf(screenerCriteria.sector);
            if (selected >= 0) sector.setSelection(selected);
        }
        form.addView(label("Sector", 10, MUTED, true));
        form.addView(sector, margins(-1, dp(44), 0, 3, 0, 8));

        EditText[] price = addScreenerRange(form, "Price · PKR", "Min", "Max",
                screenerCriteria == null ? null : screenerCriteria.minPrice,
                screenerCriteria == null ? null : screenerCriteria.maxPrice, false);
        EditText[] volumeInputs = addScreenerRange(form, "Daily volume · shares", "Min", "Max",
                screenerCriteria == null ? null : screenerCriteria.minVolume,
                screenerCriteria == null ? null : screenerCriteria.maxVolume, false);
        EditText[] changeInputs = addScreenerRange(form, "Daily change · %", "Min", "Max",
                screenerCriteria == null ? null : screenerCriteria.minChange,
                screenerCriteria == null ? null : screenerCriteria.maxChange, true);
        EditText[] peInputs = addScreenerRange(form, "P/E ratio", "Min", "Max",
                screenerCriteria == null ? null : screenerCriteria.minPe,
                screenerCriteria == null ? null : screenerCriteria.maxPe, false);
        EditText[] yieldInputs = addScreenerRange(form, "Dividend yield · %", "Min", "Max",
                screenerCriteria == null ? null : screenerCriteria.minYield,
                screenerCriteria == null ? null : screenerCriteria.maxYield, false);
        form.addView(label("P/E and dividend yield only match stocks with those figures in the cached PSX company data.",
                9, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
        scroll.addView(form);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Stock screener")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Clear filters", null)
                .setPositiveButton("Apply filters", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                screenerCriteria = null;
                direction = "all";
                selectedSector = "all";
                dialog.dismiss();
                selectTab("market");
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    Stock.ScreenerCriteria criteria = new Stock.ScreenerCriteria();
                    criteria.sector = sector.getSelectedItemPosition() == 0
                            ? "" : sector.getSelectedItem().toString();
                    criteria.minPrice = optionalNumber(price[0], "Minimum price");
                    criteria.maxPrice = optionalNumber(price[1], "Maximum price");
                    criteria.minVolume = optionalNumber(volumeInputs[0], "Minimum volume");
                    criteria.maxVolume = optionalNumber(volumeInputs[1], "Maximum volume");
                    criteria.minChange = optionalNumber(changeInputs[0], "Minimum change");
                    criteria.maxChange = optionalNumber(changeInputs[1], "Maximum change");
                    criteria.minPe = optionalNumber(peInputs[0], "Minimum P/E");
                    criteria.maxPe = optionalNumber(peInputs[1], "Maximum P/E");
                    criteria.minYield = optionalNumber(yieldInputs[0], "Minimum yield");
                    criteria.maxYield = optionalNumber(yieldInputs[1], "Maximum yield");
                    if (!criteria.isValid()) {
                        AppToast.makeText(this, "Each minimum must be less than or equal to its maximum.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    screenerCriteria = criteria.hasFilters() ? criteria : null;
                    direction = "all";
                    selectedSector = "all";
                    dialog.dismiss();
                    selectTab("market");
                } catch (NumberFormatException error) {
                    AppToast.makeText(this, error.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        });
        dialog.show();
    }

    private EditText[] addScreenerRange(LinearLayout form, String title, String firstHint,
                                        String secondHint, Double firstValue,
                                        Double secondValue, boolean signed) {
        form.addView(label(title, 10, MUTED, true), margins(-1, -2, 0, 4, 0, 3));
        LinearLayout row = horizontal();
        EditText first = screenerInput(firstHint, firstValue, signed);
        EditText second = screenerInput(secondHint, secondValue, signed);
        row.addView(first, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        secondParams.setMargins(dp(7), 0, 0, 0);
        row.addView(second, secondParams);
        form.addView(row, margins(-1, dp(44), 0, 0, 0, 5));
        return new EditText[]{first, second};
    }

    private EditText screenerInput(String hint, Double value, boolean signed) {
        EditText input = new EditText(this);
        disableForceDark(input);
        input.setSingleLine(true);
        input.setTextSize(12);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | (signed ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
        input.setPadding(dp(11), 0, dp(11), 0);
        input.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        if (value != null) input.setText(format(value));
        return input;
    }

    private Double optionalNumber(EditText input, String title) {
        String text = input.getText().toString().trim().replace(",", "");
        if (text.isEmpty()) return null;
        try {
            double value = Double.parseDouble(text);
            if (Double.isNaN(value) || Double.isInfinite(value)) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) {
            input.setError("Enter a valid " + title.toLowerCase(Locale.US));
            throw new NumberFormatException("Enter a valid " + title.toLowerCase(Locale.US) + ".");
        }
    }

    private void showStockComparison() {
        if (stocks.size() < 2) {
            AppToast.makeText(this, "Load at least two PSX stocks before comparing.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        List<Stock> choices = new ArrayList<>(stocks);
        Collections.sort(choices, (left, right) ->
                left.symbol.compareToIgnoreCase(right.symbol));
        List<String> names = new ArrayList<>();
        for (Stock stock : choices) {
            names.add(stock.symbol + " · " + stock.name);
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = vertical();
        layout.setPadding(dp(18), dp(12), dp(18), dp(12));
        Spinner first = new Spinner(this);
        first.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        Spinner second = new Spinner(this);
        second.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        if (names.size() > 1) second.setSelection(1);
        layout.addView(label("First stock", 10, MUTED, true));
        layout.addView(first, margins(-1, dp(44), 0, 8, 0, 8));
        layout.addView(label("Second stock", 10, MUTED, true));
        layout.addView(second, margins(-1, dp(44), 0, 8, 0, 8));
        HorizontalScrollView tableScroll = new HorizontalScrollView(this);
        tableScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout table = vertical();
        tableScroll.addView(table, new HorizontalScrollView.LayoutParams(
                dp(390), -2));
        layout.addView(tableScroll, margins(-1, -2, 0, 8, 0, 0));
        scroll.addView(layout);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Stock-to-stock comparison")
                .setView(scroll)
                .setPositiveButton("Done", null)
                .setNegativeButton("Close", null)
                .create();
        dialog.setOnShowListener(dialogInterface -> {
            renderComparisonTable(table, choices.get(first.getSelectedItemPosition()),
                    choices.get(second.getSelectedItemPosition()));
            android.widget.AdapterView.OnItemSelectedListener update = new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                                                      View view, int position, long id) {
                    if (first.getSelectedItemPosition() == second.getSelectedItemPosition()) {
                        table.removeAllViews();
                        table.addView(emptyAdvancedCard("Choose two different stocks",
                                "Select a different symbol in each column."));
                        return;
                    }
                    renderComparisonTable(table, choices.get(first.getSelectedItemPosition()),
                            choices.get(second.getSelectedItemPosition()));
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            };
            first.setOnItemSelectedListener(update);
            second.setOnItemSelectedListener(update);
        });
        dialog.show();
    }

    private void renderComparisonTable(LinearLayout table, Stock left, Stock right) {
        table.removeAllViews();
        table.addView(comparisonRow("Metric", left.symbol, right.symbol, true));
        table.addView(comparisonRow("Price", "PKR " + format(left.current),
                "PKR " + format(right.current), false));
        table.addView(comparisonRow("Today", formatPercent(left.change) + "%",
                formatPercent(right.change) + "%", false));
        table.addView(comparisonRow("Volume", formatCompact(left.volume),
                formatCompact(right.volume), false));
        table.addView(comparisonRow("1 month", historyReturn(left.symbol, 30),
                historyReturn(right.symbol, 30), false));
        table.addView(comparisonRow("3 months", historyReturn(left.symbol, 90),
                historyReturn(right.symbol, 90), false));
        table.addView(comparisonRow("1 year", historyReturn(left.symbol, 365),
                historyReturn(right.symbol, 365), false));

        PsxDataScraper.CompanyData leftData = loadCachedCompany(left.symbol);
        PsxDataScraper.CompanyData rightData = loadCachedCompany(right.symbol);
        table.addView(comparisonRow("P/E", fundamentalValue(leftData, "P/E", "P/E Ratio"),
                fundamentalValue(rightData, "P/E", "P/E Ratio"), false));
        table.addView(comparisonRow("EPS", fundamentalValue(leftData, "EPS"),
                fundamentalValue(rightData, "EPS"), false));
        table.addView(comparisonRow("Dividend yield", fundamentalValue(leftData, "Dividend Yield"),
                fundamentalValue(rightData, "Dividend Yield"), false));
        table.addView(comparisonRow("Dividend/share", fundamentalValue(leftData,
                        "Dividend per Share", "Cash Dividend"),
                fundamentalValue(rightData, "Dividend per Share", "Cash Dividend"), false));
        table.addView(label("Returns use locally saved daily snapshots. Fundamentals appear after each company page has been loaded.",
                9, MUTED, false), margins(-1, -2, 0, 7, 0, 0));
    }

    private LinearLayout comparisonRow(String title, String left, String right, boolean header) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(header ? 9 : 8), dp(7), dp(header ? 9 : 8));
        row.setBackground(rounded(header ? TEAL_SOFT : PANEL,
                header ? 9 : 7, header ? TEAL_SOFT : BORDER));
        TextView label = label(title, header ? 9 : 10,
                header ? TEAL : MUTED, header);
        row.addView(label, new LinearLayout.LayoutParams(dp(96), -2));
        TextView leftValue = label(left, header ? 10 : 9, TEXT, true);
        leftValue.setGravity(Gravity.CENTER);
        row.addView(leftValue, new LinearLayout.LayoutParams(0, -2, 1));
        TextView rightValue = label(right, header ? 10 : 9, TEXT, true);
        rightValue.setGravity(Gravity.CENTER);
        row.addView(rightValue, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private String fundamentalValue(PsxDataScraper.CompanyData data, String... metrics) {
        if (data == null) return "Not cached";
        String value = mapValue(data.quote, metrics);
        if (value.isEmpty()) value = mapValue(data.fundamentals, metrics);
        return value.isEmpty() ? "Not reported" : value;
    }

    private String historyReturn(String symbol, int days) {
        JSONArray points = history.optJSONArray(symbol);
        if (points == null || points.length() < 2) return "Insufficient history";
        Calendar cutoff = Calendar.getInstance();
        cutoff.add(Calendar.DAY_OF_YEAR, -days);
        String firstDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(cutoff.getTime());
        double start = 0;
        double end = 0;
        int samples = 0;
        for (int i = 0; i < points.length(); i++) {
            JSONObject point = points.optJSONObject(i);
            if (point == null) continue;
            double price = point.optDouble("current", 0);
            if (price <= 0) continue;
            if (point.optString("date").compareTo(firstDate) >= 0) {
                if (start == 0) start = price;
                end = price;
                samples++;
            }
        }
        if (start <= 0 || end <= 0 || samples < 2) {
            return "Insufficient history";
        }
        double performance = (end - start) / start * 100d;
        return (performance > 0 ? "+" : "") + formatPercent(performance) + "%";
    }

    private void refreshAdvancedData(boolean showMessage) {
        if (advancedDataLoading) return;
        advancedDataLoading = true;
        advancedDataError = "";
        renderAdvanced();
        executor.execute(() -> {
            try {
                PsxDataScraper.AdvancedData fresh = PsxDataScraper.fetchAdvancedData();
                String json = fresh.toJson().toString();
                runOnUiThread(() -> {
                    advancedData = fresh;
                    advancedDataLoading = false;
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                            .putString("advancedData", json).apply();
                    renderAdvanced();
                    if (showMessage) {
                        AppToast.makeText(this, "PSX advanced data updated", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (IOException | RuntimeException | JSONException error) {
                Log.e("SafarPSX", "Failed to fetch PSX advanced market data.", error);
                runOnUiThread(() -> {
                    advancedDataLoading = false;
                    advancedDataError = "Could not refresh public PSX tables. Showing saved data if available.";
                    renderAdvanced();
                    if (showMessage) {
                        AppToast.makeText(this, advancedDataError, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void renderAdvanced() {
        if (advancedContent == null) return;
        advancedContent.removeAllViews();

        LinearLayout hero = horizontal();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(16), dp(16), dp(16), dp(16));
        hero.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 20));
        hero.setElevation(dp(4));
        LinearLayout heroText = vertical();
        heroText.addView(label("Advanced market", 18, Color.WHITE, true));
        heroText.addView(label("Official PSX tables, cached for offline viewing.",
                10, Color.rgb(203, 213, 225), false), margins(-1, -2, 0, 3, 0, 0));
        hero.addView(heroText, new LinearLayout.LayoutParams(0, -2, 1));
        TextView refresh = buttonText(advancedDataLoading ? "Loading" : "Refresh",
                advancedDataLoading ? Color.rgb(51, 65, 85) : TEAL, Color.WHITE);
        refresh.setTextSize(10);
        refresh.setOnClickListener(v -> refreshAdvancedData(true));
        hero.addView(refresh, margins(-2, dp(36), 0, 0, 0, 0));
        advancedContent.addView(hero, margins(-1, -2, 0, 0, 0, 10));

        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = horizontal();
        for (String section : new String[]{"Indices", "Sectors", "IPOs", "Futures", "Participants"}) {
            boolean selected = section.equals(advancedSection);
            TextView chip = buttonText(section, selected ? TEAL_SOFT : PANEL,
                    selected ? TEAL : MUTED);
            chip.setTextSize(9);
            chip.setPadding(dp(10), dp(6), dp(10), dp(6));
            chip.setOnClickListener(v -> {
                advancedSection = section;
                renderAdvanced();
            });
            tabs.addView(chip, margins(-2, dp(34), 0, 0, 6, 0));
        }
        tabsScroll.addView(tabs);
        advancedContent.addView(tabsScroll, margins(-1, dp(38), 0, 0, 0, 10));

        if (!advancedDataError.isEmpty()) {
            advancedContent.addView(label(advancedDataError, 10,
                    advancedData == null ? RED : MUTED, false),
                    margins(-1, -2, 0, 0, 0, 8));
        } else if (advancedData != null) {
            String updated = new SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
                    .format(new Date(advancedData.updatedAt));
            advancedContent.addView(label("PSX source · updated " + updated, 9, MUTED, false),
                    margins(-1, -2, 0, 0, 0, 8));
        } else if (advancedDataLoading) {
            advancedContent.addView(label("Loading official PSX data…", 10, MUTED, false),
                    margins(-1, -2, 0, 0, 0, 8));
        }

        if ("Indices".equals(advancedSection)) renderAdvancedIndices();
        else if ("Sectors".equals(advancedSection)) renderAdvancedSectors();
        else if ("IPOs".equals(advancedSection)) renderAdvancedIPOs();
        else if ("Futures".equals(advancedSection)) renderAdvancedFutures();
        else renderAdvancedParticipants();
    }

    private void renderAdvancedIndices() {
        if (advancedData != null && !advancedData.indices.isEmpty()) {
            for (PsxDataScraper.IndexSnapshot index : advancedData.indices) {
                LinearLayout card = cardContainer();
                LinearLayout top = horizontal();
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(label(index.code, 12, TEXT, true),
                        new LinearLayout.LayoutParams(0, -2, 1));
                top.addView(label(index.change, 10,
                        index.change.startsWith("-") ? RED : GREEN, true));
                card.addView(top);
                card.addView(label(index.current, 22, TEXT, true),
                        margins(-1, -2, 0, 4, 0, 7));
                card.addView(label("High  " + index.high + "   ·   Low  " + index.low,
                        9, MUTED, false));
                card.addView(label("Volume  " + index.volume + "   ·   Value  " + index.value,
                        9, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
                card.setOnClickListener(v -> showIndexDetails(index.code));
                card.setClickable(true);
                card.setFocusable(true);
                advancedContent.addView(card, margins(-1, -2, 0, 0, 0, 8));
            }
            return;
        }
        List<String> codes = new ArrayList<>();
        Collections.addAll(codes, "ALLSHR", "KSE100", "KSE30", "KMI30");
        boolean hasIndex = false;
        for (String code : codes) {
            IndexData found = null;
            for (IndexData index : market.indices) {
                if (code.equalsIgnoreCase(index.code)) found = index;
            }
            if (found == null && "KSE100".equals(code) && market.index > 0) {
                found = new IndexData();
                found.code = "KSE100";
                found.current = market.index;
                found.changePercent = market.change;
                found.high = market.high;
                found.low = market.low;
                found.volume = market.volume;
            }
            if (found == null) continue;
            hasIndex = true;
            LinearLayout card = cardContainer();
            LinearLayout top = horizontal();
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(label(found.code, 12, TEXT, true),
                    new LinearLayout.LayoutParams(0, -2, 1));
            TextView move = label((found.changePercent >= 0 ? "+" : "")
                            + formatPercent(found.changePercent) + "%",
                    10, found.changePercent >= 0 ? GREEN : RED, true);
            move.setPadding(dp(8), dp(5), dp(8), dp(5));
            move.setBackground(rounded(found.changePercent >= 0 ? GREEN_BG : RED_BG,
                    12, found.changePercent >= 0 ? GREEN_BG : RED_BG));
            top.addView(move);
            card.addView(top);
            card.addView(label(format(found.current), 23, TEXT, true),
                    margins(-1, -2, 0, 4, 0, 8));
            card.addView(label("Day high  " + found.high
                            + "   ·   Day low  " + found.low
                            + "   ·   Volume  " + found.volume,
                    9, MUTED, false));
            String indexCode = found.code;
            card.setOnClickListener(v -> showIndexDetails(indexCode));
            card.setClickable(true);
            card.setFocusable(true);
            advancedContent.addView(card, margins(-1, -2, 0, 0, 0, 8));
        }
        if (!hasIndex) {
            advancedContent.addView(emptyAdvancedCard(
                    "Index details will refresh from PSX",
                    "Tap Refresh to load the full public PSX index table."),
                    margins(-1, -2, 0, 0, 0, 8));
        }
    }

    private void renderAdvancedSectors() {
        Map<String, SectorSummary> sectors = new LinkedHashMap<>();
        for (Stock stock : stocks) {
            String name = stock.sector.isEmpty() ? "Unclassified" : stock.sector;
            SectorSummary sector = sectors.computeIfAbsent(name, key -> new SectorSummary());
            sector.name = name;
            sector.count++;
            sector.changeTotal += stock.change;
            sector.volume += stock.volume;
        }
        if (sectors.isEmpty()) {
            advancedContent.addView(emptyAdvancedCard(
                    "Sector summary is waiting for PSX",
                    "Open company details once to cache sector names, then refresh market data."),
                    margins(-1, -2, 0, 0, 0, 8));
            return;
        }
        List<SectorSummary> rows = new ArrayList<>(sectors.values());
        for (SectorSummary sector : rows) sector.averageChange =
                sector.count == 0 ? 0 : sector.changeTotal / sector.count;
        Collections.sort(rows, (left, right) ->
                Double.compare(right.averageChange, left.averageChange));
        for (SectorSummary sector : rows) {
            LinearLayout card = cardContainer();
            card.addView(label(sector.name, 12, TEXT, true));
            card.addView(label(sector.count + " stocks  ·  Average change "
                            + formatPercent(sector.averageChange) + "%"
                            + "  ·  Volume " + formatCompact(sector.volume),
                    9, sector.averageChange >= 0 ? GREEN : RED, true),
                    margins(-1, -2, 0, 5, 0, 0));
            advancedContent.addView(card, margins(-1, -2, 0, 0, 0, 7));
        }
        advancedContent.addView(label("Locally calculated equal-weight average of cached stocks; not an official PSX sector index.",
                9, MUTED, false), margins(-1, -2, 0, 2, 0, 0));
    }

    private void showIndexDetails(String indexCode) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = vertical();
        content.setPadding(dp(16), dp(12), dp(16), dp(18));
        content.addView(emptyAdvancedCard("Loading " + indexCode + " details",
                "Fetching public constituents and historical prices from PSX."));
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(indexCode + " index")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .create();
        dialog.show();
        executor.execute(() -> {
            try {
                PsxDataScraper.IndexDetail detail =
                        PsxDataScraper.fetchIndexDetail(indexCode);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    renderIndexDetails(content, detail, dialog);
                });
            } catch (IOException | RuntimeException error) {
                Log.w("SafarPSX", "Could not load PSX index details for " + indexCode, error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    content.removeAllViews();
                    content.addView(emptyAdvancedCard("Index details unavailable",
                            error.getMessage() == null
                                    ? "PSX could not return constituent data. Try again later."
                                    : error.getMessage()));
                });
            }
        });
    }

    private void renderIndexDetails(LinearLayout content, PsxDataScraper.IndexDetail detail,
                                   AlertDialog dialog) {
        content.removeAllViews();
        LinearLayout summary = cardContainer();
        summary.addView(label(detail.code + " constituents", 14, TEXT, true));
        summary.addView(label(detail.constituents.size() + " stocks · Source: PSX Data Portal",
                9, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
        content.addView(summary, margins(-1, -2, 0, 0, 0, 9));

        LinearLayout historyCard = cardContainer();
        historyCard.addView(label("Historical performance", 13, TEXT, true),
                margins(-1, -2, 0, 0, 0, 6));
        if (detail.history.isEmpty()) {
            historyCard.addView(label(detail.historyError.isEmpty()
                            ? "Historical index prices are not available from PSX right now."
                            : "PSX history unavailable: " + detail.historyError,
                    9, MUTED, false));
        } else {
            List<Double> values = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM", Locale.US);
            for (PsxDataScraper.PricePoint point : detail.history) {
                values.add(point.value);
                long timestamp = point.timestamp < 100000000000L
                        ? point.timestamp * 1000 : point.timestamp;
                labels.add(dateFormat.format(new Date(timestamp)));
            }
            TrendChartView chart = new TrendChartView(this, TEAL);
            chart.setData(values, labels);
            historyCard.addView(chart, new LinearLayout.LayoutParams(-1, dp(185)));
        }
        content.addView(historyCard, margins(-1, -2, 0, 0, 0, 9));

        List<PsxDataScraper.IndexConstituent> movers =
                new ArrayList<>(detail.constituents);
        Collections.sort(movers, (left, right) ->
                Double.compare(right.changePercent, left.changePercent));
        addIndexMoverSection(content, "Top movers", movers.subList(0,
                Math.min(5, movers.size())), dialog);
        Collections.reverse(movers);
        addIndexMoverSection(content, "Top decliners", movers.subList(0,
                Math.min(5, movers.size())), dialog);

        LinearLayout constituents = cardContainer();
        constituents.addView(label("Constituents", 13, TEXT, true),
                margins(-1, -2, 0, 0, 0, 6));
        for (PsxDataScraper.IndexConstituent row : detail.constituents) {
            LinearLayout item = horizontal();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(3), dp(8), dp(3), dp(8));
            LinearLayout identity = vertical();
            identity.addView(label(row.symbol, 10, TEXT, true));
            identity.addView(label(row.name, 8, MUTED, false));
            item.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
            item.addView(label("PKR " + format(row.current), 9, TEXT, true),
                    margins(-2, -2, 0, 0, 7, 0));
            item.addView(label((row.changePercent > 0 ? "+" : "")
                            + formatPercentPrecise(row.changePercent) + "%",
                    9, row.changePercent >= 0 ? GREEN : RED, true));
            Stock stock = findStock(row.symbol);
            if (stock == null) {
                stock = new Stock();
                stock.symbol = row.symbol;
                stock.name = row.name;
                stock.current = row.current;
                stock.change = row.changePercent;
            }
            Stock selected = stock;
            item.setOnClickListener(v -> {
                dialog.dismiss();
                openStockDetails(selected);
            });
            item.setClickable(true);
            item.setFocusable(true);
            constituents.addView(item);
            View divider = new View(this);
            divider.setBackgroundColor(BORDER);
            constituents.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        content.addView(constituents, margins(-1, -2, 0, 0, 0, 8));
    }

    private void addIndexMoverSection(LinearLayout content, String title,
                                      List<PsxDataScraper.IndexConstituent> rows,
                                      AlertDialog dialog) {
        LinearLayout card = cardContainer();
        card.addView(label(title, 13, TEXT, true),
                margins(-1, -2, 0, 0, 0, 5));
        for (PsxDataScraper.IndexConstituent row : rows) {
            LinearLayout item = horizontal();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.addView(label(row.symbol, 10, TEXT, true),
                    new LinearLayout.LayoutParams(0, -2, 1));
            item.addView(label(row.name, 8, MUTED, false),
                    new LinearLayout.LayoutParams(0, -2, 2));
            item.addView(label((row.changePercent > 0 ? "+" : "")
                            + formatPercentPrecise(row.changePercent) + "%",
                    9, row.changePercent >= 0 ? GREEN : RED, true));
            Stock stock = findStock(row.symbol);
            if (stock == null) {
                stock = new Stock();
                stock.symbol = row.symbol;
                stock.name = row.name;
                stock.current = row.current;
                stock.change = row.changePercent;
            }
            Stock selected = stock;
            item.setOnClickListener(v -> {
                dialog.dismiss();
                openStockDetails(selected);
            });
            card.addView(item, margins(-1, dp(34), 0, 0, 0, 0));
        }
        content.addView(card, margins(-1, -2, 0, 0, 0, 8));
    }

    private void renderAdvancedIPOs() {
        LinearLayout card = cardContainer();
        card.addView(label("IPO / FPO issues", 14, TEXT, true));
        card.addView(label("Current publicly listed IPO/FPO-eligible scrips from PSX.",
                10, MUTED, false), margins(-1, -2, 0, 5, 0, 8));
        List<PsxDataScraper.EligibleScrip> rows = advancedData == null
                ? Collections.emptyList() : advancedData.ipos;
        if (rows.isEmpty()) {
            card.addView(label(advancedData == null
                            ? "Refresh to check the official PSX eligibility table."
                            : "No IPO/FPO scrips are currently listed in the public eligibility table.",
                    10, MUTED, false));
        } else {
            for (PsxDataScraper.EligibleScrip scrip : rows) {
                card.addView(label(scrip.symbol + "  ·  " + scrip.name, 11, TEXT, true),
                        margins(-1, -2, 0, 0, 0, 7));
            }
        }
        card.addView(label("Offer price, subscription dates and prospectuses are not included in this eligibility table.",
                9, MUTED, false), margins(-1, -2, 0, 7, 0, 0));
        advancedContent.addView(card);
    }

    private void renderAdvancedFutures() {
        LinearLayout card = cardContainer();
        card.addView(label("Futures market activity", 14, TEXT, true));
        if (advancedData == null) {
            card.addView(label("Refresh to load futures activity and eligible scrips.", 10, MUTED, false),
                    margins(-1, -2, 0, 5, 0, 0));
        } else {
            for (PsxDataScraper.MarketStat stat : advancedData.markets) {
                if (!stat.market.toLowerCase(Locale.US).contains("future")) continue;
                addAdvancedMarketRow(card, stat);
            }
            card.addView(label(advancedData.futures.size() + " PSX-eligible futures scrips",
                    11, TEAL, true), margins(-1, -2, 0, 10, 0, 5));
            StringBuilder eligibleList = new StringBuilder();
            for (PsxDataScraper.EligibleScrip scrip : advancedData.futures) {
                if (eligibleList.length() > 0) eligibleList.append('\n');
                eligibleList.append(scrip.symbol).append("  ·  ").append(scrip.name);
            }
            if (advancedData.futures.isEmpty()) {
                card.addView(label("No futures-eligible scrips were returned by PSX.",
                        10, MUTED, false));
            } else {
                card.addView(label(eligibleList.toString(), 10, TEXT, false));
            }
        }
        card.addView(label("Eligible scrips are not individual contracts. Contract expiry, open interest and settlement are not available in this table.",
                9, MUTED, false), margins(-1, -2, 0, 8, 0, 0));
        advancedContent.addView(card);
    }

    private void renderAdvancedParticipants() {
        LinearLayout card = cardContainer();
        card.addView(label("Exchange activity", 14, TEXT, true));
        card.addView(label("Public PSX market totals (not broker-level positions).",
                10, MUTED, false), margins(-1, -2, 0, 5, 0, 8));
        if (advancedData == null || advancedData.exchange.isEmpty()) {
            card.addView(label("Refresh to load exchange totals.", 10, MUTED, false));
        } else {
            for (Map.Entry<String, String> item : advancedData.exchange.entrySet()) {
                LinearLayout row = horizontal();
                row.addView(label(item.getKey(), 10, MUTED, false),
                        new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(label(item.getValue(), 10, TEXT, true));
                card.addView(row, margins(-1, -2, 0, 0, 0, 6));
            }
        }
        advancedContent.addView(card, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout markets = cardContainer();
        markets.addView(label("Market segment activity", 14, TEXT, true));
        if (advancedData != null) {
            for (PsxDataScraper.MarketStat stat : advancedData.markets) {
                addAdvancedMarketRow(markets, stat);
            }
        } else {
            markets.addView(label("Refresh to load activity by PSX market segment.",
                    10, MUTED, false), margins(-1, -2, 0, 5, 0, 0));
        }
        advancedContent.addView(markets);

        advancedContent.addView(emptyAdvancedCard(
                "Broker-wise reports are not included",
                "Top buyers/sellers and participant positions are not present in the public trading-panel tables. The app does not infer or fabricate them."),
                margins(-1, -2, 0, 8, 0, 0));
    }

    private void addAdvancedMarketRow(LinearLayout container, PsxDataScraper.MarketStat stat) {
        LinearLayout row = vertical();
        LinearLayout title = horizontal();
        title.addView(label(stat.market, 10, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        title.addView(label(stat.state, 9, MUTED, false));
        row.addView(title);
        row.addView(label("Trades " + stat.trades + "  ·  Volume " + stat.volume
                        + "  ·  Value " + stat.value, 9, MUTED, false),
                margins(-1, -2, 0, 2, 0, 0));
        container.addView(row, margins(-1, -2, 0, 0, 0, 8));
    }

    private LinearLayout emptyAdvancedCard(String title, String copy) {
        LinearLayout card = cardContainer();
        card.addView(label(title, 13, TEXT, true));
        card.addView(label(copy, 10, MUTED, false),
                margins(-1, -2, 0, 5, 0, 0));
        return card;
    }

    private static class SectorSummary {
        String name = "";
        int count;
        double changeTotal;
        double volume;
        double averageChange;
    }

    private void renderTools() {
        if (toolsContent == null) return;
        toolsContent.removeAllViews();

        LinearLayout hero = vertical();
        hero.setPadding(dp(16), dp(16), dp(16), dp(16));
        hero.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 20));
        hero.setElevation(dp(4));
        hero.addView(label("Research tools", 18, Color.WHITE, true));
        hero.addView(label("Screen, compare and track the PSX market.", 11,
                Color.rgb(203, 213, 225), false), margins(-1, -2, 0, 3, 0, 0));
        toolsContent.addView(hero, margins(-1, -2, 0, 0, 0, 12));

        int gainers = 0;
        int losers = 0;
        int unchanged = 0;
        double totalChange = 0;
        for (Stock stock : stocks) {
            if (stock.change > 0) gainers++;
            else if (stock.change < 0) losers++;
            else unchanged++;
            totalChange += stock.change;
        }

        LinearLayout breadthHeading = horizontal();
        breadthHeading.setGravity(Gravity.CENTER_VERTICAL);
        breadthHeading.addView(label("Market breadth", 15, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView breadthRefresh = label("Live snapshot", 9, TEAL, true);
        breadthHeading.addView(breadthRefresh);
        toolsContent.addView(breadthHeading, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout breadth = cardContainer();
        breadth.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout breadthMetrics = horizontal();
        breadthMetrics.addView(toolMetric("ADVANCING", String.valueOf(gainers), GREEN),
                new LinearLayout.LayoutParams(0, -2, 1));
        breadthMetrics.addView(toolMetric("DECLINING", String.valueOf(losers), RED),
                margins(0, -2, 7, 0, 7, 0));
        breadthMetrics.addView(toolMetric("UNCHANGED", String.valueOf(unchanged), MUTED),
                new LinearLayout.LayoutParams(0, -2, 1));
        breadth.addView(breadthMetrics);
        int breadthTotal = gainers + losers + unchanged;
        double advancingPercent = breadthTotal == 0 ? 0 : gainers * 100d / breadthTotal;
        LinearLayout breadthBar = horizontal();
        breadthBar.setBackground(rounded(BORDER, 7, BORDER));
        TextView advance = new TextView(this);
        advance.setLayoutParams(new LinearLayout.LayoutParams(0, dp(8),
                breadthTotal == 0 ? 1 : (float) Math.max(0, gainers)));
        advance.setBackground(rounded(GREEN, 7, GREEN));
        breadthBar.addView(advance);
        TextView decline = new TextView(this);
        decline.setLayoutParams(new LinearLayout.LayoutParams(0, dp(8),
                breadthTotal == 0 ? 1 : (float) Math.max(0, losers)));
        decline.setBackground(rounded(RED, 7, RED));
        breadthBar.addView(decline);
        breadth.addView(breadthBar, margins(-1, dp(8), 0, 0, 0, 8));
        breadth.addView(label(format(advancingPercent) + "% advancing"
                        + (breadthTotal == 0 ? "" : " · " + breadthTotal + " listed stocks"),
                10, MUTED, false));
        toolsContent.addView(breadth, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout toolGrid = horizontal();
        toolGrid.addView(toolCard("⇅", "Stock screener", "Filter and rank stocks",
                        TEAL, () -> showScreenerDialog()),
                new LinearLayout.LayoutParams(0, dp(116), 1));
        toolGrid.addView(toolCard("↔", "Compare stocks", "Side-by-side market data",
                        NAVY, () -> showStockComparison()),
                margins(0, dp(116), 8, 0, 0, 0));
        toolsContent.addView(toolGrid, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout toolGridTwo = horizontal();
        toolGridTwo.addView(toolCard("◷", "Dividend calendar", "Payout and income tracker",
                        GOLD, () -> selectTab("dividends")),
                new LinearLayout.LayoutParams(0, dp(116), 1));
        toolGridTwo.addView(toolCard("◉", "Corporate notices", "Board, closure and results",
                        TEAL, () -> selectTab("announcements")),
                margins(0, dp(116), 8, 0, 0, 0));
        toolsContent.addView(toolGridTwo, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout calendarCard = cardContainer();
        calendarCard.addView(label("Corporate action calendar", 14, TEXT, true));
        calendarCard.addView(label("Upcoming, recorded and exchange-sourced actions",
                10, MUTED, false), margins(-1, -2, 0, 4, 0, 8));
        TextView openCalendar = buttonText("Open notice calendar", TEAL, Color.WHITE);
        openCalendar.setOnClickListener(v -> selectTab("announcements"));
        calendarCard.addView(openCalendar);
        toolsContent.addView(calendarCard, margins(-1, -2, 0, 0, 0, 8));

        LinearLayout holidayCard = cardContainer();
        holidayCard.addView(label("Market holidays", 14, TEXT, true));
        holidayCard.addView(label("Open the official PSX holiday notice and exchange calendar.",
                10, MUTED, false), margins(-1, -2, 0, 6, 0, 8));
        TextView holidayLink = buttonText("View official calendar", PANEL_LIGHT, TEAL);
        holidayLink.setOnClickListener(v -> openExternalUrl("https://www.psx.com.pk/psx/market-information/market-calendar"));
        holidayCard.addView(holidayLink);
        toolsContent.addView(holidayCard);
    }

    private LinearLayout toolMetric(String title, String value, int color) {
        LinearLayout metric = vertical();
        metric.setGravity(Gravity.CENTER);
        metric.addView(label(title, 8, MUTED, true));
        metric.addView(label(value, 20, color, true), margins(-1, -2, 0, 2, 0, 0));
        return metric;
    }

    private LinearLayout toolCard(String icon, String title, String subtitle, int accent,
                                  Runnable action) {
        LinearLayout card = cardContainer();
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> action.run());
        TextView iconView = label(icon, 20, accent, true);
        iconView.setPadding(dp(8), dp(7), dp(8), dp(7));
        iconView.setBackground(rounded(TEAL_SOFT, 12, TEAL_SOFT));
        card.addView(iconView, margins(-1, dp(36), 0, 0, 0, 8));
        card.addView(label(title, 12, TEXT, true));
        card.addView(label(subtitle, 9, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
        return card;
    }

    private void renderDividends() {
        if (dividendContent == null) return;
        int previousScrollY = dividendScroll.getScrollY();
        dividendContent.removeAllViews();

        LinearLayout summary = cardContainer();
        summary.setPadding(dp(16), dp(16), dp(16), dp(16));
        summary.addView(label("TOTAL RECORDED DIVIDENDS", 9, MUTED, true));
        summary.addView(label("PKR " + format(totalDividendIncome()), 25, TEXT, true),
                margins(-1, -2, 0, 3, 0, 5));
        summary.addView(label("Entered manually from your dividend payout notices.",
                9, MUTED, false));
        dividendContent.addView(summary, margins(-1, -2, 0, 0, 0, 12));

        List<NoticeItem> payouts = collectCachedPayouts();
        if (!payouts.isEmpty()) {
            LinearLayout official = cardContainer();
            official.addView(label("Official cached payouts", 13, TEXT, true));
            official.addView(label("From watched or portfolio company pages",
                    9, MUTED, false), margins(-1, -2, 0, 5, 0, 6));
            int limit = Math.min(payouts.size(), 6);
            for (int i = 0; i < limit; i++) {
                NoticeItem item = payouts.get(i);
                LinearLayout row = vertical();
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                row.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
                row.addView(label(item.symbol + " · " + item.notice.date,
                        9, TEAL, true));
                row.addView(label(item.notice.title, 11, TEXT, true),
                        margins(-1, -2, 0, 3, 0, 0));
                if (!item.notice.url.isEmpty()) {
                    TextView open = label("Open official notice  ›", 9, TEAL, true);
                    open.setOnClickListener(v -> openExternalUrl(item.notice.url));
                    row.addView(open, margins(-1, -2, 0, 4, 0, 0));
                }
                official.addView(row, margins(-1, -2, 0, 0, 0, 6));
            }
            dividendContent.addView(official, margins(-1, -2, 0, 0, 0, 12));
        }

        LinearLayout heading = horizontal();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(label("Payout history", 15, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView addButton = buttonText("+ Add payout", TEAL, Color.WHITE);
        addButton.setTextSize(10);
        addButton.setOnClickListener(v -> showDividendEditor(null));
        heading.addView(addButton);
        dividendContent.addView(heading, margins(-1, -2, 0, 0, 0, 9));

        if (dividendEntries.isEmpty()) {
            LinearLayout empty = cardContainer();
            empty.addView(label("No dividend payouts recorded yet.", 13, TEXT, true));
            empty.addView(label("Add a payout using the share count and dividend per share shown in your PSX notice.",
                    10, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
            dividendContent.addView(empty);
        } else {
            List<DividendEntry> sorted = new ArrayList<>(dividendEntries);
            Collections.sort(sorted, (left, right) -> Long.compare(right.paidAt, left.paidAt));
            for (DividendEntry entry : sorted) {
                dividendContent.addView(dividendCard(entry), margins(-1, -2, 0, 0, 0, 9));
            }
        }
        dividendContent.post(() -> dividendScroll.scrollTo(0, previousScrollY));
    }

    private void renderAlerts() {
        if (alertsContent == null) return;
        alertsContent.removeAllViews();

        LinearLayout heading = horizontal();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(label("Announcements", 17, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView refresh = buttonText("Refresh", PANEL, TEAL);
        refresh.setTextSize(9);
        refresh.setPadding(dp(8), dp(5), dp(8), dp(5));
        refresh.setOnClickListener(v -> refreshAnnouncementData());
        heading.addView(refresh);
        alertsContent.addView(heading, margins(-1, -2, 0, 0, 0, 10));

        LinearLayout intro = cardContainer();
        intro.setBackground(rounded(TEAL_SOFT, 15, TEAL_SOFT));
        intro.addView(label("Official corporate and PSX notices", 12, TEAL, true));
        intro.addView(label("Includes announcements, book closures, board meetings, financial results and payouts.",
                10, MUTED, false), margins(-1, -2, 0, 4, 0, 0));
        alertsContent.addView(intro, margins(-1, -2, 0, 0, 0, 10));

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = horizontal();
        for (String filter : new String[]{"All", "Corporate", "PSX", "Book closure",
                "Board meeting", "Financial results", "Payout"}) {
            boolean selected = selectedNoticeFilter.equals(filter);
            TextView chip = buttonText(filter, selected ? TEAL_SOFT : PANEL,
                    selected ? TEAL : MUTED);
            chip.setTextSize(9);
            chip.setPadding(dp(9), dp(6), dp(9), dp(6));
            chip.setOnClickListener(v -> {
                selectedNoticeFilter = filter;
                renderAlerts();
            });
            filters.addView(chip, margins(-2, dp(32), 0, 0, 6, 0));
        }
        filterScroll.addView(filters);
        alertsContent.addView(filterScroll, margins(-1, dp(38), 0, 0, 0, 9));

        List<NoticeItem> notices = collectCachedNotices();
        int matching = 0;
        for (NoticeItem item : notices) {
            if (!noticeMatchesFilter(item)) continue;
            matching++;
            LinearLayout card = cardContainer();
            LinearLayout top = horizontal();
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView category = label(item.category, 9, TEAL, true);
            category.setPadding(dp(7), dp(4), dp(7), dp(4));
            category.setBackground(rounded(TEAL_SOFT, 8, TEAL_SOFT));
            top.addView(category);
            TextView date = label(item.notice.date, 9, MUTED, false);
            date.setGravity(Gravity.RIGHT);
            top.addView(date, new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(top);
            card.addView(label(item.notice.title.isEmpty() ? "Official company notice" : item.notice.title,
                    12, TEXT, true), margins(-1, -2, 0, 6, 0, 3));
            if (!item.symbol.isEmpty()) {
                card.addView(label(item.symbol + " · " + item.companyName, 9, MUTED, false));
            }
            if (!item.notice.url.isEmpty()) {
                TextView open = label("Open notice  ›", 10, TEAL, true);
                open.setOnClickListener(v -> openExternalUrl(item.notice.url));
                card.addView(open, margins(-1, -2, 0, 7, 0, 0));
            }
            alertsContent.addView(card, margins(-1, -2, 0, 0, 0, 9));
        }

        if (matching == 0) {
            LinearLayout card = cardContainer();
            card.addView(label("No saved notices in this category", 13, TEXT, true));
            card.addView(label("Open stocks to load their official announcements and PSX notices.",
                    10, MUTED, false), margins(-1, -2, 0, 5, 0, 8));
            TextView browse = buttonText("Browse stocks", TEAL, Color.WHITE);
            browse.setOnClickListener(v -> selectTab("market"));
            card.addView(browse, new LinearLayout.LayoutParams(-1, dp(44)));
            alertsContent.addView(card);
        }
    }

    private void refreshAnnouncementData() {
        List<Stock> candidates = new ArrayList<>();
        for (Stock stock : stocks) {
            if (watchlist.contains(stock.symbol) || findHolding(stock.symbol) != null) {
                candidates.add(stock);
            }
            if (candidates.size() >= 20) break;
        }
        if (candidates.isEmpty()) {
            AppToast.makeText(this, "Add watchlist or portfolio stocks, then refresh notices.",
                    Toast.LENGTH_SHORT).show();
            selectTab("market");
            return;
        }
        AppToast.makeText(this, "Refreshing official PSX notices…", Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            int refreshed = 0;
            for (Stock stock : candidates) {
                try {
                    PsxDataScraper.CompanyData data =
                            PsxDataScraper.fetchCompany(stock.symbol);
                    saveCachedCompany(data);
                    refreshed++;
                } catch (IOException ignored) {
                }
            }
            final int count = refreshed;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                renderAlerts();
                AppToast.makeText(this, count == 0
                                ? "PSX notices could not be refreshed."
                                : "Refreshed notices for " + count + " stocks.",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void refreshAnnouncementDataSilently() {
        if (watchlist.isEmpty() && holdings.isEmpty()) return;
        List<Stock> candidates = new ArrayList<>();
        for (Stock stock : stocks) {
            if (watchlist.contains(stock.symbol) || findHolding(stock.symbol) != null) {
                candidates.add(stock);
            }
            if (candidates.size() >= 5) break;
        }
        if (candidates.isEmpty()) return;
        Set<String> before = cachedNoticeKeys();
        executor.execute(() -> {
            int refreshed = 0;
            for (Stock stock : candidates) {
                try {
                    PsxDataScraper.CompanyData data =
                            PsxDataScraper.fetchCompany(stock.symbol);
                    saveCachedCompany(data);
                    refreshed++;
                } catch (IOException ignored) {
                }
            }
            if (refreshed == 0) return;
            Set<String> after = cachedNoticeKeys();
            after.removeAll(before);
            if (after.isEmpty()) return;
            runOnUiThread(() -> postAnnouncementNotification(after.size()));
        });
    }

    private Set<String> cachedNoticeKeys() {
        Set<String> keys = new HashSet<>();
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith("company_")
                    || !(entry.getValue() instanceof String)) continue;
            try {
                PsxDataScraper.CompanyData data =
                        PsxDataScraper.CompanyData.fromJson(
                                new JSONObject((String) entry.getValue()));
                for (PsxDataScraper.Notice notice : data.announcements) {
                    keys.add(notice.date + "|" + notice.title + "|" + notice.url);
                }
                for (PsxDataScraper.Notice notice : data.payouts) {
                    keys.add(notice.date + "|" + notice.title + "|" + notice.url);
                }
            } catch (JSONException ignored) {
            }
        }
        return keys;
    }

    private void postAnnouncementNotification(int count) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Notification notification = new Notification.Builder(this, "psx_price_alerts")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(count == 1 ? "New PSX announcement" : count + " new PSX announcements")
                .setContentText("New corporate notices are available in Safar PSX.")
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EVENT)
                .build();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(9001, notification);
    }

    private List<NoticeItem> collectCachedPayouts() {
        List<NoticeItem> items = new ArrayList<>();
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith("company_")
                    || !(entry.getValue() instanceof String)) continue;
            try {
                PsxDataScraper.CompanyData data =
                        PsxDataScraper.CompanyData.fromJson(
                                new JSONObject((String) entry.getValue()));
                for (PsxDataScraper.Notice notice : data.payouts) {
                    items.add(new NoticeItem(data.symbol, data.companyName,
                            "Payout", notice));
                }
            } catch (JSONException ignored) {
            }
        }
        Collections.sort(items, (left, right) ->
                right.notice.date.compareTo(left.notice.date));
        return items;
    }

    private List<NoticeItem> collectCachedNotices() {
        List<NoticeItem> items = new ArrayList<>();
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith("company_")) continue;
            Object value = entry.getValue();
            if (!(value instanceof String)) continue;
            try {
                PsxDataScraper.CompanyData data =
                        PsxDataScraper.CompanyData.fromJson(new JSONObject((String) value));
                for (PsxDataScraper.Notice notice : data.announcements) {
                    items.add(new NoticeItem(data.symbol, data.companyName, "Corporate", notice));
                }
                for (PsxDataScraper.Notice notice : data.news) {
                    items.add(new NoticeItem("", "", "PSX Notice", notice));
                }
                for (PsxDataScraper.Notice notice : data.payouts) {
                    items.add(new NoticeItem(data.symbol, data.companyName, "Payout", notice));
                }
            } catch (JSONException ignored) {
            }
        }
        return items;
    }

    private boolean noticeMatchesFilter(NoticeItem item) {
        if ("All".equals(selectedNoticeFilter)) return true;
        String haystack = (item.category + " " + item.notice.category + " " + item.notice.title)
                .toLowerCase(Locale.US);
        if ("Corporate".equals(selectedNoticeFilter)) return "Corporate".equals(item.category);
        if ("PSX".equals(selectedNoticeFilter)) return "PSX Notice".equals(item.category);
        if ("Book closure".equals(selectedNoticeFilter)) return haystack.contains("book closure")
                || haystack.contains("book close");
        if ("Board meeting".equals(selectedNoticeFilter)) return haystack.contains("board meeting")
                || haystack.contains("board of directors");
        if ("Financial results".equals(selectedNoticeFilter)) return haystack.contains("financial result")
                || haystack.contains("financial statement")
                || haystack.contains("quarterly")
                || haystack.contains("half year")
                || haystack.contains("annual report");
        if ("Payout".equals(selectedNoticeFilter)) return "Payout".equals(item.category)
                || haystack.contains("dividend") || haystack.contains("bonus")
                || haystack.contains("right");
        return true;
    }

    private void openExternalUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception error) {
            AppToast.makeText(this, "No browser is available to open this notice.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private View dividendCard(DividendEntry entry) {
        LinearLayout card = cardContainer();
        LinearLayout top = horizontal();
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView symbol = label(entry.symbol, 11, TEAL, true);
        symbol.setPadding(dp(8), dp(4), dp(8), dp(4));
        symbol.setBackground(rounded(TEAL_SOFT, 8, TEAL_SOFT));
        top.addView(symbol);
        TextView date = label(new SimpleDateFormat("dd MMM yyyy", Locale.US)
                .format(new Date(entry.paidAt)), 9, MUTED, false);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(0, -2, 1);
        dateParams.leftMargin = dp(8);
        top.addView(date, dateParams);
        TextView amount = label("PKR " + format(entry.shares * entry.perShare), 12, GREEN, true);
        top.addView(amount);
        card.addView(top);

        card.addView(label(formatQuantity(entry.shares) + " shares  ×  PKR "
                        + format(entry.perShare) + " per share",
                10, MUTED, false), margins(-1, -2, 0, 8, 0, 0));
        if (!entry.note.isEmpty()) {
            card.addView(label(entry.note, 10, TEXT, false), margins(-1, -2, 0, 0, 0, 0));
        }
        card.setOnClickListener(v -> showDividendDetails(entry));
        return card;
    }

    private void showDividendEditor(DividendEntry existing) {
        LinearLayout form = vertical();
        form.setPadding(dp(18), dp(4), dp(18), 0);
        form.addView(label("Record the payout from an official company or PSX notice.",
                10, MUTED, false), margins(-1, -2, 0, 0, 0, 9));

        EditText symbolInput = new EditText(this);
        disableForceDark(symbolInput);
        symbolInput.setSingleLine(true);
        symbolInput.setHint("PSX symbol, e.g. OGDC");
        symbolInput.setTextSize(13);
        symbolInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        symbolInput.setTextColor(TEXT);
        symbolInput.setHintTextColor(MUTED);
        symbolInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        symbolInput.setPadding(dp(12), 0, dp(12), 0);
        form.addView(symbolInput, margins(-1, dp(46), 0, 0, 0, 8));
        if (existing != null) {
            symbolInput.setText(existing.symbol);
        } else if (!holdings.isEmpty()) {
            symbolInput.setText(holdings.get(0).symbol);
        }

        EditText sharesInput = new EditText(this);
        disableForceDark(sharesInput);
        sharesInput.setSingleLine(true);
        sharesInput.setHint("Shares eligible for this payout");
        sharesInput.setTextSize(13);
        sharesInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        sharesInput.setTextColor(TEXT);
        sharesInput.setHintTextColor(MUTED);
        sharesInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        sharesInput.setPadding(dp(12), 0, dp(12), 0);
        form.addView(sharesInput, margins(-1, dp(46), 0, 0, 0, 8));
        if (existing != null) {
            sharesInput.setText(formatQuantity(existing.shares));
        } else {
            Holding holding = findHolding(symbolInput.getText().toString().trim());
            if (holding != null) sharesInput.setText(formatQuantity(holding.shares));
        }

        EditText perShareInput = new EditText(this);
        disableForceDark(perShareInput);
        perShareInput.setSingleLine(true);
        perShareInput.setHint("Dividend per share (PKR)");
        perShareInput.setTextSize(13);
        perShareInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        perShareInput.setTextColor(TEXT);
        perShareInput.setHintTextColor(MUTED);
        perShareInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        perShareInput.setPadding(dp(12), 0, dp(12), 0);
        form.addView(perShareInput, margins(-1, dp(46), 0, 0, 0, 8));
        if (existing != null) perShareInput.setText(format(existing.perShare));

        Calendar selectedDate = Calendar.getInstance();
        if (existing != null) selectedDate.setTimeInMillis(existing.paidAt);
        TextView dateButton = buttonText("", PANEL_LIGHT, TEXT);
        dateButton.setTextSize(12);
        dateButton.setGravity(Gravity.CENTER_VERTICAL);
        dateButton.setContentDescription("Select dividend payment date");
        updateDividendDateLabel(dateButton, selectedDate.getTimeInMillis());
        dateButton.setOnClickListener(v -> new android.app.DatePickerDialog(
                this,
                (picker, year, month, day) -> {
                    selectedDate.set(year, month, day, 12, 0, 0);
                    selectedDate.set(Calendar.MILLISECOND, 0);
                    updateDividendDateLabel(dateButton, selectedDate.getTimeInMillis());
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
        ).show());
        form.addView(dateButton, margins(-1, dp(46), 0, 0, 0, 8));

        EditText noteInput = new EditText(this);
        disableForceDark(noteInput);
        noteInput.setSingleLine(true);
        noteInput.setHint("Optional note, e.g. interim dividend");
        noteInput.setTextSize(13);
        noteInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noteInput.setTextColor(TEXT);
        noteInput.setHintTextColor(MUTED);
        noteInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        noteInput.setPadding(dp(12), 0, dp(12), 0);
        form.addView(noteInput, new LinearLayout.LayoutParams(-1, dp(46)));
        if (existing != null) noteInput.setText(existing.note);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add dividend payout" : "Edit dividend payout")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save payout", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String symbol = symbolInput.getText().toString().trim().toUpperCase(Locale.US);
            if (!symbol.matches("[A-Z0-9][A-Z0-9._&-]{0,15}")) {
                symbolInput.setError("Enter a valid PSX symbol");
                return;
            }

            double shares;
            double perShare;
            try {
                shares = Double.parseDouble(sharesInput.getText().toString().trim().replace(",", ""));
            } catch (NumberFormatException error) {
                sharesInput.setError("Enter the eligible share count");
                return;
            }
            try {
                perShare = Double.parseDouble(perShareInput.getText().toString().trim().replace(",", ""));
            } catch (NumberFormatException error) {
                perShareInput.setError("Enter dividend per share");
                return;
            }
            if (Double.isNaN(shares) || Double.isInfinite(shares) || shares <= 0) {
                sharesInput.setError("Shares must be greater than zero");
                return;
            }
            if (Double.isNaN(perShare) || Double.isInfinite(perShare) || perShare <= 0) {
                perShareInput.setError("Dividend per share must be greater than zero");
                return;
            }

            DividendEntry entry = existing == null ? new DividendEntry() : existing;
            entry.symbol = symbol;
            entry.shares = shares;
            entry.perShare = perShare;
            entry.paidAt = selectedDate.getTimeInMillis();
            entry.note = noteInput.getText().toString().trim();
            if (existing == null) dividendEntries.add(entry);
            saveDividendEntries();
            dialog.dismiss();
            render();
            AppToast.makeText(this, "Dividend payout saved.", Toast.LENGTH_SHORT).show();
        });
    }

    private void updateDividendDateLabel(TextView button, long time) {
        button.setText("Payment date  ·  "
                + new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date(time)));
    }

    private void showDividendDetails(DividendEntry entry) {
        LinearLayout content = vertical();
        content.setPadding(dp(18), dp(4), dp(18), dp(4));
        content.addView(label("PKR " + format(entry.shares * entry.perShare),
                25, GREEN, true), margins(-1, -2, 0, 0, 0, 5));
        content.addView(label(entry.symbol + "  ·  "
                        + new SimpleDateFormat("dd MMM yyyy", Locale.US)
                        .format(new Date(entry.paidAt)),
                11, TEXT, true));
        content.addView(label(formatQuantity(entry.shares) + " eligible shares  ×  PKR "
                        + format(entry.perShare) + " per share",
                10, MUTED, false), margins(-1, -2, 0, 6, 0, 0));
        if (!entry.note.isEmpty()) {
            content.addView(label(entry.note, 10, MUTED, false),
                    margins(-1, -2, 0, 4, 0, 0));
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Dividend payout")
                .setView(content)
                .setNegativeButton("Done", null)
                .setNeutralButton("Remove", null)
                .setPositiveButton("Edit", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialog.dismiss();
            showDividendEditor(entry);
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Remove this payout?")
                        .setMessage("This removes the dividend record from this device.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Remove", (confirm, which) -> {
                            dividendEntries.remove(entry);
                            saveDividendEntries();
                            dialog.dismiss();
                            render();
                        })
                        .show());
    }

    private void saveDividendEntries() {
        JSONArray items = new JSONArray();
        try {
            for (DividendEntry entry : dividendEntries) items.put(entry.toJson());
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("dividendEntries", items.toString())
                    .apply();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not save dividend entries.", error);
            AppToast.makeText(this, "Dividend history could not be saved.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private View stockCard(Stock stock) {
        LinearLayout card = horizontal();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(11), dp(11), dp(9), dp(11));
        card.setBackground(rounded(PANEL, 13, BORDER));
        card.setElevation(dp(1));

        String iconText = stock.symbol.length() > 2 ? stock.symbol.substring(0, 2) : stock.symbol;
        TextView symbolIcon = label(iconText, 11, TEAL, true);
        symbolIcon.setGravity(Gravity.CENTER);
        symbolIcon.setBackground(rounded(TEAL_SOFT, 11, TEAL_SOFT));
        card.addView(symbolIcon, margins(dp(34), dp(34), 0, 0, 8, 0));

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
        star.setContentDescription((watchlist.contains(stock.symbol) ? "Remove " : "Save ")
                + stock.symbol + (watchlist.contains(stock.symbol) ? " from saved stocks" : " to saved stocks"));
        star.setOnClickListener(v -> {
            if (watchlist.contains(stock.symbol)) watchlist.remove(stock.symbol);
            else watchlist.add(stock.symbol);
            saveWatchlist();
            render();
        });
        card.addView(star, new LinearLayout.LayoutParams(dp(40), dp(42)));
        card.setOnClickListener(v -> openStockDetails(stock));
        return card;
    }

    private void openStockDetails(Stock stock) {
        if (!"details".equals(activeTab)) detailOriginTab = activeTab;
        selectedStock = stock;
        selectedDetailTab = "quote";
        detailLoadError = "";
        stockDetails = loadCachedCompany(stock.symbol);
        activeTab = "details";
        homeScroll.setVisibility(View.GONE);
        portfolioScroll.setVisibility(View.GONE);
        marketScroll.setVisibility(View.GONE);
        dividendScroll.setVisibility(View.GONE);
        alertsScroll.setVisibility(View.GONE);
        toolsScroll.setVisibility(View.GONE);
        advancedScroll.setVisibility(View.GONE);
        stockDetailScroll.setVisibility(View.VISIBLE);
        stockDetailScroll.scrollTo(0, 0);
        updateNavigationStyles(detailOriginTab);
        renderStockDetails();

        executor.execute(() -> {
            try {
                PsxDataScraper.CompanyData fresh = PsxDataScraper.fetchCompany(stock.symbol);
                saveCachedCompany(fresh);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || selectedStock == null
                            || !selectedStock.symbol.equalsIgnoreCase(fresh.symbol)) return;
                    stockDetails = fresh;
                    updateStockMetadata(fresh);
                    saveMarket();
                    detailLoadError = "";
                    renderStockDetails();
                    render();
                });
            } catch (IOException error) {
                Log.w("SafarPSX", "Could not refresh PSX company data for " + stock.symbol, error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || selectedStock == null
                            || !selectedStock.symbol.equalsIgnoreCase(stock.symbol)) return;
                    detailLoadError = error.getMessage() == null
                            ? "Could not refresh company data." : error.getMessage();
                    renderStockDetails();
                });
            }
        });
    }

    private PsxDataScraper.CompanyData loadCachedCompany(String symbol) {
        String cached = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                .getString("company_" + symbol.toUpperCase(Locale.US), null);
        if (cached == null) return null;
        try {
            return PsxDataScraper.CompanyData.fromJson(new JSONObject(cached));
        } catch (JSONException error) {
            Log.w("SafarPSX", "Could not read cached PSX company data for " + symbol, error);
            return null;
        }
    }

    private void saveCachedCompany(PsxDataScraper.CompanyData data) {
        try {
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("company_" + data.symbol.toUpperCase(Locale.US), data.toJson().toString())
                    .apply();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not cache PSX company data for " + data.symbol, error);
        }
    }

    private void renderStockDetails() {
        if (stockDetailContent == null || selectedStock == null) return;
        int previousScrollY = stockDetailScroll.getScrollY();
        stockDetailContent.removeAllViews();

        LinearLayout heading = horizontal();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = buttonText("‹", PANEL, TEXT);
        back.setTextSize(22);
        back.setContentDescription("Back");
        back.setOnClickListener(v -> selectTab(detailOriginTab));
        heading.addView(back, margins(dp(42), dp(40), 0, 0, 8, 0));
        LinearLayout title = vertical();
        title.addView(label(selectedStock.symbol, 15, TEXT, true));
        String companyName = stockDetails != null && !stockDetails.companyName.isEmpty()
                ? stockDetails.companyName : selectedStock.name;
        TextView subtitle = label(companyName, 10, MUTED, false);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.addView(subtitle);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        PriceAlert currentAlert = priceAlerts.get(selectedStock.symbol);
        TextView alertButton = buttonText(currentAlert == null ? "Alert" : "Alert set",
                currentAlert == null ? PANEL : GOLD_SOFT,
                currentAlert == null ? MUTED : GOLD);
        alertButton.setTextSize(10);
        alertButton.setPadding(dp(8), dp(6), dp(8), dp(6));
        alertButton.setContentDescription(currentAlert == null
                ? "Set a price alert for " + selectedStock.symbol
                : "Edit price alert for " + selectedStock.symbol);
        alertButton.setOnClickListener(v -> showPriceAlertEditor(selectedStock));
        heading.addView(alertButton, margins(-2, dp(40), 0, 0, 5, 0));
        TextView star = buttonText(watchlist.contains(selectedStock.symbol) ? "★" : "☆",
                watchlist.contains(selectedStock.symbol) ? GOLD_SOFT : PANEL,
                watchlist.contains(selectedStock.symbol) ? GOLD : MUTED);
        star.setTextSize(19);
        star.setContentDescription(watchlist.contains(selectedStock.symbol)
                ? "Remove from saved stocks" : "Save stock");
        star.setOnClickListener(v -> {
            if (watchlist.contains(selectedStock.symbol)) watchlist.remove(selectedStock.symbol);
            else watchlist.add(selectedStock.symbol);
            saveWatchlist();
            renderStockDetails();
            render();
        });
        heading.addView(star, margins(dp(42), dp(40), 6, 0, 0, 0));
        stockDetailContent.addView(heading, margins(-1, -2, 0, 0, 0, 11));

        if (stockDetails == null) {
            LinearLayout status = cardContainer();
            status.addView(label(detailLoadError.isEmpty()
                    ? "Loading official PSX company data…" : "Company data could not be loaded",
                    12, detailLoadError.isEmpty() ? MUTED : RED, true));
            if (!detailLoadError.isEmpty()) {
                status.addView(label(detailLoadError, 10, MUTED, false), margins(-1, -2, 0, 5, 0, 0));
            }
            stockDetailContent.addView(status, margins(-1, -2, 0, 0, 0, 10));
        } else {
            String updated = stockDetails.updatedAt > 0
                    ? new SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
                    .format(new Date(stockDetails.updatedAt))
                    : "saved snapshot";
            String sourceText = "Official PSX Data Portal · " + updated
                    + (stockDetails.quoteDate.isEmpty() ? "" : " · quote " + stockDetails.quoteDate)
                    + (detailLoadError.isEmpty() ? "" : " · refresh failed");
            LinearLayout status = horizontal();
            status.setGravity(Gravity.CENTER_VERTICAL);
            status.setPadding(dp(10), dp(8), dp(10), dp(8));
            status.setBackground(rounded(detailLoadError.isEmpty() ? TEAL_SOFT : GOLD_SOFT, 11,
                    detailLoadError.isEmpty() ? TEAL_SOFT : GOLD_SOFT));
            TextView statusText = label(sourceText, 9, detailLoadError.isEmpty() ? TEAL : GOLD, true);
            status.addView(statusText, new LinearLayout.LayoutParams(0, -2, 1));
            stockDetailContent.addView(status, margins(-1, -2, 0, 0, 0, 10));
            if (!detailLoadError.isEmpty()) {
                TextView error = label("Could not refresh PSX data: " + detailLoadError, 10, RED, false);
                stockDetailContent.addView(error, margins(-1, -2, 2, 0, 2, 8));
            }
        }

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        disableForceDark(tabScroll);
        LinearLayout tabs = horizontal();
        String[][] tabItems = {
                {"quote", "Quote"}, {"fundamentals", "Fundamentals"},
                {"announcements", "Announcements"}, {"news", "News"}, {"payouts", "Payouts"},
                {"profile", "Profile"}
        };
        for (String[] item : tabItems) {
            boolean selected = selectedDetailTab.equals(item[0]);
            TextView chip = buttonText(item[1], selected ? TEAL_SOFT : PANEL,
                    selected ? TEAL : MUTED);
            chip.setTextSize(10);
            chip.setPadding(dp(11), dp(7), dp(11), dp(7));
            chip.setOnClickListener(v -> {
                selectedDetailTab = item[0];
                renderStockDetails();
            });
            tabs.addView(chip, margins(-2, dp(34), 0, 0, 7, 0));
        }
        tabScroll.addView(tabs);
        stockDetailContent.addView(tabScroll, margins(-1, dp(38), 0, 0, 0, 10));

        switch (selectedDetailTab) {
            case "fundamentals":
                renderFundamentalsTab();
                break;
            case "announcements":
                renderNoticeTab(stockDetails == null ? null : stockDetails.announcements,
                        "Company announcements", "No company announcements are listed on the PSX page.");
                break;
            case "news":
                renderNoticeTab(stockDetails == null ? null : stockDetails.news,
                        "Latest PSX market notices",
                        stockDetails != null && !stockDetails.newsError.isEmpty()
                                ? "Could not load PSX notices: " + stockDetails.newsError
                                : "No PSX notices are available in the saved data.");
                stockDetailContent.addView(label("Market-wide official exchange notices, not company-specific media news.",
                        9, MUTED, false), margins(-1, -2, 2, 5, 2, 0));
                break;
            case "payouts":
                renderNoticeTab(stockDetails == null ? null : stockDetails.payouts,
                        "Dividends and payouts", "The PSX company page does not currently list a payout.");
                break;
            case "profile":
                renderProfileTab();
                break;
            default:
                renderQuoteTab();
                break;
        }
        stockDetailContent.post(() -> stockDetailScroll.scrollTo(0, previousScrollY));
    }

    private void renderQuoteTab() {
        LinearLayout card = cardContainer();
        card.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.setBackground(gradientRounded(new int[]{NAVY_DARK, NAVY}, 20));
        card.setElevation(dp(4));
        double officialPrice = stockDetails == null ? 0 : number(stockDetails.price);
        double price = officialPrice > 0 ? officialPrice : selectedStock.current;
        double officialChange = stockDetails == null || stockDetails.change.isEmpty()
                ? selectedStock.change : number(stockDetails.change);
        double change = officialChange;
        double reference = selectedStock.ldcp > 0 ? selectedStock.ldcp : selectedStock.current - change;
        double changePercent = stockDetails != null && !stockDetails.changePercent.isEmpty()
                ? number(stockDetails.changePercent)
                : (reference == 0 ? 0 : change / reference * 100);
        int movementColor = change > 0 ? Color.rgb(110, 231, 183)
                : change < 0 ? Color.rgb(252, 165, 165) : Color.rgb(203, 213, 225);
        card.addView(label("LAST TRADED PRICE", 9, Color.rgb(203, 213, 225), true));
        card.addView(label("PKR " + format(price), 28, Color.WHITE, true),
                margins(-1, -2, 0, 3, 0, 4));
        String directionText = change > 0 ? "Positive price movement today"
                : change < 0 ? "Negative price movement today" : "Flat price movement today";
        card.addView(label((change > 0 ? "+" : "") + format(change) + "  ("
                + (changePercent > 0 ? "+" : "") + format(changePercent) + "%)  ·  " + directionText,
                10, movementColor, true));
        card.addView(label("Price direction only; this is not an investment recommendation.",
                9, Color.rgb(203, 213, 225), false), margins(-1, -2, 0, 5, 0, 0));
        stockDetailContent.addView(card, margins(-1, -2, 0, 0, 0, 10));

        String[][] metrics = {
                {"Open", quoteOrStock("Open", selectedStock.open)},
                {"High", quoteOrStock("High", selectedStock.high)},
                {"Low", quoteOrStock("Low", selectedStock.low)},
                {"Volume", quoteOrStock("Volume", selectedStock.volume)},
                {"LDCP", quoteOrStock("LDCP", selectedStock.ldcp)},
                {"Day range", firstQuote("Day Range", "Range")},
                {"52-week range", quote52WeekRange()},
                {"Circuit breaker", firstQuote("Circuit Breaker", "Circuit")},
                {"P/E ratio", firstQuote("P/E", "P/E Ratio")}
        };
        addDetailMetrics("Market statistics", metrics);
        renderChartTab();
    }

    private void showPriceAlertEditor(Stock stock) {
        PriceAlert existing = priceAlerts.get(stock.symbol);
        LinearLayout form = vertical();
        form.setPadding(dp(18), dp(4), dp(18), 0);
        form.addView(label("Notify when the PSX price moves above or below your target.",
                11, MUTED, false), margins(-1, -2, 0, 0, 0, 8));

        EditText targetInput = new EditText(this);
        disableForceDark(targetInput);
        targetInput.setSingleLine(true);
        targetInput.setHint("Target price (PKR)");
        targetInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        targetInput.setTextColor(TEXT);
        targetInput.setHintTextColor(MUTED);
        targetInput.setBackground(rounded(PANEL_LIGHT, 10, BORDER));
        targetInput.setPadding(dp(12), 0, dp(12), 0);
        if (existing != null) targetInput.setText(format(existing.target));
        else if (stock.current > 0) targetInput.setHint("Target price (PKR) · current " + format(stock.current));
        form.addView(targetInput, margins(-1, dp(48), 0, 0, 0, 8));

        RadioGroup directionGroup = new RadioGroup(this);
        directionGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton above = new RadioButton(this);
        above.setId(1);
        above.setText("Price rises above");
        above.setTextColor(TEXT);
        above.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
        RadioButton below = new RadioButton(this);
        below.setId(2);
        below.setText("Price falls below");
        below.setTextColor(TEXT);
        below.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
        directionGroup.addView(above);
        directionGroup.addView(below);
        directionGroup.check(existing != null && !existing.above ? below.getId() : above.getId());
        form.addView(directionGroup);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(stock.symbol + " price alert")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(existing == null ? "Set alert" : "Save alert", null);
        if (existing != null) {
            builder.setNeutralButton("Remove", (dialog, which) -> {
                priceAlerts.remove(stock.symbol);
                savePriceAlerts();
                if ("details".equals(activeTab)) renderStockDetails();
                AppToast.makeText(this, "Price alert removed.", Toast.LENGTH_SHORT).show();
            });
        }
        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String rawTarget = targetInput.getText().toString().trim().replace(",", "");
            double target;
            try {
                target = Double.parseDouble(rawTarget);
            } catch (NumberFormatException error) {
                targetInput.setError("Enter a valid target price");
                return;
            }
            if (Double.isNaN(target) || Double.isInfinite(target) || target <= 0) {
                targetInput.setError("Target price must be greater than zero");
                return;
            }
            PriceAlert alert = new PriceAlert();
            alert.symbol = stock.symbol;
            alert.target = target;
            alert.above = directionGroup.getCheckedRadioButtonId() != below.getId();
            priceAlerts.put(alert.symbol, alert);
            savePriceAlerts();
            requestAlertNotificationPermission();
            renderStockDetails();
            dialog.dismiss();
            AppToast.makeText(this, "Alert saved. It will be checked when PSX prices refresh.",
                    Toast.LENGTH_LONG).show();
        });
    }

    private void savePriceAlerts() {
        JSONArray items = new JSONArray();
        try {
            for (PriceAlert alert : priceAlerts.values()) items.put(alert.toJson());
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("priceAlerts", items.toString())
                    .apply();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not save price alerts.", error);
            AppToast.makeText(this, "Price alerts could not be saved.", Toast.LENGTH_LONG).show();
        }
    }

    private void checkPriceAlerts() {
        boolean changed = false;
        for (PriceAlert alert : priceAlerts.values()) {
            Stock stock = findStock(alert.symbol);
            if (stock == null || stock.current <= 0) continue;
            boolean reached = alert.above ? stock.current >= alert.target : stock.current <= alert.target;
            boolean crossed = alert.above ? stock.current > alert.target : stock.current < alert.target;
            if (crossed && !alert.triggered) {
                alert.triggered = true;
                changed = true;
                postPriceAlert(alert, stock.current);
            } else if (!reached && alert.triggered) {
                alert.triggered = false;
                changed = true;
            }
        }
        if (changed) savePriceAlerts();
    }

    private void postPriceAlert(PriceAlert alert, double currentPrice) {
        String movement = alert.above ? "rose above " : "fell below ";
        String message = alert.symbol + " " + movement + " PKR " + format(alert.target)
                + ". Current: PKR " + format(currentPrice) + ".";
        AppToast.makeText(this, message, Toast.LENGTH_LONG).show();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        Notification notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, "psx_price_alerts")
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Safar PSX price alert")
                    .setContentText(message)
                    .setStyle(new Notification.BigTextStyle().bigText(message))
                    .setColor(TEAL)
                    .setSubText("Price alert")
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_EVENT)
                    .build();
        } else {
            notification = new Notification.Builder(this)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Safar PSX price alert")
                    .setContentText(message)
                    .setColor(TEAL)
                    .setAutoCancel(true)
                    .build();
        }
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(alert.symbol.hashCode(), notification);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(
                "psx_price_alerts", "Safar PSX price alerts", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Branded alerts when a watched PSX share reaches your target price.");
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.createNotificationChannel(channel);
    }

    private void requestAlertNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
        }
    }

    private String quoteOrStock(String key, double fallback) {
        String value = stockDetails == null ? "" : mapValue(stockDetails.quote, key);
        if (!value.isEmpty()) return value;
        if (fallback == 0) return "Not reported";
        return "Volume".equals(key) ? volume(fallback) : format(fallback);
    }

    private String firstQuote(String... hints) {
        return stockDetails == null ? "Not reported" : valueOrMissing(mapValue(stockDetails.quote, hints));
    }

    private String quote52WeekRange() {
        if (stockDetails == null) return "Not reported";
        String range = mapValue(stockDetails.quote, "52 Week Range", "52-Week Range");
        if (!range.isEmpty()) return range;
        String high = mapValue(stockDetails.quote, "52 Week High", "52-Week High");
        String low = mapValue(stockDetails.quote, "52 Week Low", "52-Week Low");
        if (high.isEmpty() || low.isEmpty()) return "Not reported";
        return low + " – " + high;
    }

    private void addDetailMetrics(String title, String[][] metrics) {
        LinearLayout card = cardContainer();
        card.addView(label(title, 13, TEXT, true), margins(-1, -2, 0, 0, 0, 8));
        for (int i = 0; i < metrics.length; i += 2) {
            LinearLayout row = horizontal();
            metricCard(row, metrics[i][0], metrics[i][1]);
            if (i + 1 < metrics.length) {
                metricCard(row, metrics[i + 1][0], metrics[i + 1][1]);
            } else {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            }
            card.addView(row, margins(-1, -2, 0, 0, 0, 7));
        }
        stockDetailContent.addView(card, margins(-1, -2, 0, 0, 0, 10));
    }

    private void renderChartTab() {
        LinearLayout card = cardContainer();
        card.addView(label("PSX price history", 13, TEXT, true), margins(-1, -2, 0, 0, 0, 8));
        LinearLayout ranges = horizontal();
        TextView selectedRangeChip = null;
        String[] rangeNames = {"1m", "5m", "15m", "1H", "1D", "1M", "6M", "YTD", "1Y", "3Y", "5Y"};
        for (String range : rangeNames) {
            boolean selected = range.equals(selectedChartRange);
            TextView chip = buttonText(range, selected ? TEAL : PANEL_LIGHT,
                    selected ? Color.WHITE : MUTED);
            chip.setTextSize(10);
            chip.setPadding(dp(10), dp(7), dp(10), dp(7));
            if (selected) chip.setElevation(dp(2));
            chip.setOnClickListener(v -> {
                selectedChartRange = range;
                renderStockDetails();
            });
            if (selected) selectedRangeChip = chip;
            ranges.addView(chip, margins(-2, dp(36), 0, 0, 6, 0));
        }
        HorizontalScrollView rangeScroll = new HorizontalScrollView(this);
        rangeScroll.setHorizontalScrollBarEnabled(false);
        rangeScroll.addView(ranges);
        if (selectedRangeChip != null) {
            TextView selectedChip = selectedRangeChip;
            rangeScroll.post(() -> rangeScroll.smoothScrollTo(selectedChip.getLeft(), 0));
        }
        card.addView(rangeScroll, margins(-1, dp(40), 0, 0, 0, 7));

        List<CandleChartView.Candle> candles = isIntradayRange()
                ? intradayCandles() : Collections.emptyList();
        List<Double> values = isIntradayRange() ? Collections.emptyList() : chartValues();
        if (isIntradayRange() && !candles.isEmpty()) {
            CandleChartView chart = new CandleChartView(this);
            chart.setData(candles);
            card.addView(chart, new LinearLayout.LayoutParams(-1, dp(220)));
        } else if (!isIntradayRange() && !values.isEmpty()) {
            TrendChartView chart = new TrendChartView(this, TEAL);
            chart.setData(values, chartLabels());
            card.addView(chart, new LinearLayout.LayoutParams(-1, dp(220)));
        } else {
            LinearLayout empty = vertical();
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(18), dp(16), dp(18));
            empty.setBackground(rounded(PANEL_LIGHT, 14, BORDER));
            empty.addView(label("Chart data isn’t available", 13, TEXT, true));
            String explanation = isIntradayRange()
                    ? "PSX returned no intraday price points for this timeframe. Daily prices are not substituted for intraday candles."
                    : "No PSX daily prices or saved history are available for this range yet.";
            empty.addView(label(explanation, 10, MUTED, false),
                    margins(-1, -2, 0, 4, 0, 0));
            card.addView(empty, new LinearLayout.LayoutParams(-1, dp(150)));
        }
        String chartError = stockDetails == null ? ""
                : (isIntradayRange()
                ? stockDetails.intradayChartError : stockDetails.dailyChartError);
        String note = stockDetails == null ? "Waiting for PSX company data."
                : isIntradayRange() && candles.isEmpty() && !chartError.isEmpty()
                ? "PSX intraday data: " + chartError
                : !isIntradayRange() && values.isEmpty() && !chartError.isEmpty()
                ? "PSX daily data: " + chartError
                : isIntradayRange()
                ? "Source-derived interval candles from PSX intraday prices · may be delayed."
                : "Source: PSX Data Portal · chart data may be delayed.";
        card.addView(label(note, 9, MUTED, false), margins(-1, -2, 0, 5, 0, 0));
        if (!detailLoadError.isEmpty()) {
            card.addView(label("Refresh issue: " + detailLoadError, 9, RED, false),
                    margins(-1, -2, 0, 3, 0, 0));
        }
        stockDetailContent.addView(card, margins(-1, -2, 0, 0, 0, 10));
    }

    private List<PsxDataScraper.PricePoint> chartPoints() {
        if (stockDetails == null) return Collections.emptyList();
        List<PsxDataScraper.PricePoint> source = isIntradayRange()
                ? stockDetails.intradayPrices : stockDetails.dailyPrices;
        long start = chartStartTime();
        List<PsxDataScraper.PricePoint> result = new ArrayList<>();
        for (PsxDataScraper.PricePoint point : source) {
            long timestamp = point.timestamp < 100000000000L ? point.timestamp * 1000 : point.timestamp;
            if (timestamp >= start) result.add(point);
        }
        return result;
    }

    private boolean isIntradayRange() {
        return "1m".equals(selectedChartRange)
                || "5m".equals(selectedChartRange)
                || "15m".equals(selectedChartRange)
                || "1H".equals(selectedChartRange)
                || "1D".equals(selectedChartRange);
    }

    private List<CandleChartView.Candle> intradayCandles() {
        List<PsxDataScraper.PricePoint> points = chartPoints();
        if (points.isEmpty()) return Collections.emptyList();
        long intervalMinutes = "1m".equals(selectedChartRange) ? 1
                : "5m".equals(selectedChartRange) ? 5
                : "15m".equals(selectedChartRange) ? 15
                : "1H".equals(selectedChartRange) ? 60 : 24 * 60;
        long intervalMillis = intervalMinutes * 60 * 1000L;
        Map<Long, List<PsxDataScraper.PricePoint>> buckets =
                new LinkedHashMap<>();
        for (PsxDataScraper.PricePoint point : points) {
            long timestamp = point.timestamp < 100000000000L
                    ? point.timestamp * 1000 : point.timestamp;
            long bucket = timestamp - (timestamp % intervalMillis);
            List<PsxDataScraper.PricePoint> bucketPoints =
                    buckets.computeIfAbsent(bucket, key -> new ArrayList<>());
            bucketPoints.add(point);
        }
        List<CandleChartView.Candle> candles = new ArrayList<>();
        for (Map.Entry<Long, List<PsxDataScraper.PricePoint>> entry : buckets.entrySet()) {
            double open = entry.getValue().get(0).value;
            double close = entry.getValue().get(entry.getValue().size() - 1).value;
            double high = open;
            double low = open;
            for (PsxDataScraper.PricePoint point : entry.getValue()) {
                high = Math.max(high, point.value);
                low = Math.min(low, point.value);
            }
            candles.add(new CandleChartView.Candle(
                    entry.getKey(), open, high, low, close));
        }
        return candles;
    }

    private long chartStartTime() {
        Calendar calendar = Calendar.getInstance();
        if ("YTD".equals(selectedChartRange)) {
            calendar.set(Calendar.MONTH, Calendar.JANUARY);
            calendar.set(Calendar.DAY_OF_MONTH, 1);
            calendar.set(Calendar.HOUR_OF_DAY, 0);
            calendar.set(Calendar.MINUTE, 0);
            calendar.set(Calendar.SECOND, 0);
            calendar.set(Calendar.MILLISECOND, 0);
            return calendar.getTimeInMillis();
        }
        int days = isIntradayRange() ? 1
                : "1M".equals(selectedChartRange) ? 31
                : "6M".equals(selectedChartRange) ? 183
                : "1Y".equals(selectedChartRange) ? 365
                : "3Y".equals(selectedChartRange) ? 1095 : 1825;
        calendar.add(Calendar.DAY_OF_YEAR, -days);
        return calendar.getTimeInMillis();
    }

    private List<Double> chartValues() {
        List<Double> values = new ArrayList<>();
        List<PsxDataScraper.PricePoint> points = chartPoints();
        for (PsxDataScraper.PricePoint point : points) values.add(point.value);
        if (values.isEmpty()) {
            JSONArray saved = filteredSavedHistory();
            if (saved != null) {
                for (int i = 0; i < saved.length(); i++) {
                    JSONObject point = saved.optJSONObject(i);
                    if (point != null) {
                        double value = point.optDouble("current", Double.NaN);
                        if (!Double.isNaN(value) && value > 0) values.add(value);
                    }
                }
            }
        }
        return values;
    }

    private List<String> chartLabels() {
        List<String> labels = new ArrayList<>();
        List<PsxDataScraper.PricePoint> points = chartPoints();
        SimpleDateFormat format = new SimpleDateFormat(
                isIntradayRange() ? "HH:mm" : "dd MMM", Locale.US);
        for (PsxDataScraper.PricePoint point : points) {
            long timestamp = point.timestamp < 100000000000L ? point.timestamp * 1000 : point.timestamp;
            labels.add(format.format(new Date(timestamp)));
        }
        if (labels.isEmpty()) {
            JSONArray saved = filteredSavedHistory();
            if (saved != null) {
                for (int i = 0; i < saved.length(); i++) {
                    JSONObject point = saved.optJSONObject(i);
                    if (point != null && point.optDouble("current", 0) > 0) {
                        labels.add(point.optString("date"));
                    }
                }
            }
        }
        return labels;
    }

    private JSONArray filteredSavedHistory() {
        JSONArray saved = history.optJSONArray(selectedStock.symbol);
        JSONArray filtered = new JSONArray();
        if (saved == null) return filtered;
        String firstDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date(chartStartTime()));
        for (int i = 0; i < saved.length(); i++) {
            JSONObject point = saved.optJSONObject(i);
            if (point == null) continue;
            if (point.optString("date").compareTo(firstDate) >= 0) filtered.put(point);
        }
        return filtered;
    }

    private void collectAnnualMetric(String metric, List<Double> values, List<String> labels) {
        if (stockDetails == null) return;
        Map<String, Double> byYear = new TreeMap<>();
        Pattern yearPattern = Pattern.compile("\\((\\d{4})\\)$");
        for (Map.Entry<String, String> entry : stockDetails.fundamentals.entrySet()) {
            String key = entry.getKey();
            if (!key.contains("Financials · Annual") || !key.contains(" · " + metric)) continue;
            Matcher yearMatcher = yearPattern.matcher(key);
            if (!yearMatcher.find()) continue;
            Double value = parseDouble(entry.getValue());
            if (value != null) byYear.put(yearMatcher.group(1), value);
        }
        for (Map.Entry<String, Double> entry : byYear.entrySet()) {
            labels.add(entry.getKey());
            values.add(entry.getValue());
        }
    }

    private Double parseDouble(String value) {
        if (value == null) return null;
        String cleaned = value.replace(",", "").replace("(", "-").replace(")", "").trim();
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void renderFundamentalsTab() {
        String eps = stockDetails == null ? "" : mapValue(stockDetails.fundamentals, "EPS");
        String pe = stockDetails == null ? "" : mapValue(stockDetails.quote, "P/E");
        if (pe.isEmpty() && stockDetails != null) pe = mapValue(stockDetails.fundamentals, "P/E");
        String roe = stockDetails == null ? "" : mapValue(stockDetails.fundamentals, "ROE", "Return on Equity");
        String debt = stockDetails == null ? "" : mapValue(stockDetails.fundamentals, "Debt/Equity", "Debt to Equity");
        String yield = stockDetails == null ? "" : mapValue(stockDetails.fundamentals, "Dividend Yield");
        String dividend = stockDetails == null ? "" : mapValue(stockDetails.fundamentals, "Dividend per Share");
        addDetailMetrics("Key fundamentals", new String[][]{
                {"EPS", valueOrMissing(eps)}, {"P/E ratio", valueOrMissing(pe)},
                {"ROE", valueOrMissing(roe)}, {"Debt / equity", valueOrMissing(debt)},
                {"Dividend yield", valueOrMissing(yield)}, {"Dividend per share", valueOrMissing(dividend)}
        });

        if (stockDetails != null) {
            List<Double> annualEps = new ArrayList<>();
            List<String> epsLabels = new ArrayList<>();
            collectAnnualMetric("EPS", annualEps, epsLabels);
            if (!annualEps.isEmpty()) {
                LinearLayout epsCard = cardContainer();
                epsCard.addView(label("Annual EPS trend", 13, TEXT, true),
                        margins(-1, -2, 0, 0, 0, 8));
                TrendChartView epsChart = new TrendChartView(this, TEAL);
                epsChart.setData(annualEps, epsLabels);
                epsCard.addView(epsChart, new LinearLayout.LayoutParams(-1, dp(190)));
                epsCard.addView(label("Source: PSX company financials · PKR per share",
                        9, MUTED, false), margins(-1, -2, 0, 5, 0, 0));
                stockDetailContent.addView(epsCard, margins(-1, -2, 0, 0, 0, 10));
            }
        }

        LinearLayout note = cardContainer();
        note.addView(label("Unavailable figures are shown as not reported; no values are estimated.",
                10, MUTED, false));
        note.addView(label("Financial statements and ratios on PSX may be provided by third-party data vendors. Verify issuer filings.",
                9, MUTED, false), margins(-1, -2, 0, 5, 0, 0));
        stockDetailContent.addView(note, margins(-1, -2, 0, 0, 0, 10));

        if (stockDetails != null && !stockDetails.fundamentals.isEmpty()) {
            String[][] entries = new String[Math.min(16, stockDetails.fundamentals.size())][2];
            int index = 0;
            for (Map.Entry<String, String> entry : stockDetails.fundamentals.entrySet()) {
                if (index >= entries.length) break;
                entries[index][0] = entry.getKey();
                entries[index][1] = entry.getValue();
                index++;
            }
            if (index < entries.length) {
                String[][] trimmed = new String[index][2];
                System.arraycopy(entries, 0, trimmed, 0, index);
                entries = trimmed;
            }
            addDetailMetrics("PSX financial data", entries);
        }
    }

    private void renderNoticeTab(List<PsxDataScraper.Notice> notices, String title, String emptyText) {
        LinearLayout card = cardContainer();
        card.addView(label(title, 13, TEXT, true), margins(-1, -2, 0, 0, 0, 7));
        if (notices == null || notices.isEmpty()) {
            card.addView(label(emptyText, 10, MUTED, false));
        } else {
            for (int i = 0; i < Math.min(notices.size(), 30); i++) {
                PsxDataScraper.Notice notice = notices.get(i);
                LinearLayout item = vertical();
                if (!notice.date.isEmpty() || !notice.category.isEmpty()) {
                    item.addView(label((notice.date + (notice.category.isEmpty() ? "" : " · " + notice.category)).trim(),
                            9, TEAL, true));
                }
                item.addView(label(notice.title, 11, TEXT, true), margins(-1, -2, 0, 3, 0, 0));
                if (!notice.url.isEmpty()) {
                    TextView link = label("View official document", 10, TEAL, true);
                    link.setPadding(0, dp(4), 0, dp(3));
                    link.setOnClickListener(v -> openOfficialDocument(notice.url));
                    item.addView(link);
                }
                card.addView(item, margins(-1, -2, 0, 0, 0, 8));
                if (i + 1 < Math.min(notices.size(), 30)) {
                    View divider = new View(this);
                    divider.setBackgroundColor(BORDER);
                    card.addView(divider, margins(-1, dp(1), 0, 0, 0, 8));
                }
            }
        }
        stockDetailContent.addView(card, margins(-1, -2, 0, 0, 0, 10));
    }

    private void renderProfileTab() {
        LinearLayout card = cardContainer();
        card.addView(label("Company profile", 13, TEXT, true), margins(-1, -2, 0, 0, 0, 7));
        if (stockDetails == null || stockDetails.profile.isEmpty()) {
            card.addView(label("PSX does not provide profile details for this company.", 10, MUTED, false));
        } else {
            for (Map.Entry<String, String> entry : stockDetails.profile.entrySet()) {
                card.addView(label(entry.getKey(), 9, MUTED, true), margins(-1, -2, 0, 4, 0, 0));
                TextView value = label(entry.getValue(), 10, TEXT, false);
                value.setLineSpacing(dp(2), 1f);
                card.addView(value, margins(-1, -2, 0, 2, 0, 2));
            }
        }
        if (stockDetails != null && !stockDetails.sector.isEmpty()) {
            card.addView(label("Sector: " + stockDetails.sector, 10, TEAL, true),
                    margins(-1, -2, 0, 7, 0, 0));
        }
        stockDetailContent.addView(card, margins(-1, -2, 0, 0, 0, 10));
    }

    private String mapValue(Map<String, String> values, String... hints) {
        for (String hint : hints) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (entry.getKey().trim().equalsIgnoreCase(hint)
                        && !entry.getValue().trim().isEmpty()) return entry.getValue();
            }
        }
        for (String hint : hints) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (entry.getKey().toLowerCase(Locale.US).contains(hint.toLowerCase(Locale.US))
                        && !entry.getValue().trim().isEmpty()) return entry.getValue();
            }
        }
        return "";
    }

    private String valueOrMissing(String value) {
        return value == null || value.trim().isEmpty() ? "Not reported by PSX" : value;
    }

    private void openOfficialDocument(String url) {
        Uri uri = Uri.parse(url);
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"dps.psx.com.pk".equalsIgnoreCase(uri.getHost())) {
            AppToast.makeText(this, "This document link is not an official PSX address.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException error) {
            AppToast.makeText(this, "No app is available to open this document.", Toast.LENGTH_LONG).show();
        }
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
            savePortfolioSnapshot();
        } catch (JSONException error) {
            AppToast.makeText(this, "Could not save local stock history.", Toast.LENGTH_SHORT).show();
        }
    }

    private void savePortfolioSnapshot() {
        if (holdings.isEmpty() || stocks.isEmpty()) return;
        double value = 0;
        double invested = 0;
        int pricedHoldings = 0;
        for (Holding holding : holdings) {
            Stock stock = findStock(holding.symbol);
            if (stock == null || stock.current <= 0) continue;
            value += holding.shares * stock.current;
            invested += holding.shares * holding.averageCost;
            pricedHoldings++;
        }
        if (pricedHoldings != holdings.size()) return;

        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(market.updatedAt));
        JSONObject point = new JSONObject();
        try {
            point.put("date", date);
            point.put("value", value);
            point.put("invested", invested);
            JSONObject latest = portfolioHistory.length() == 0
                    ? null : portfolioHistory.optJSONObject(portfolioHistory.length() - 1);
            if (latest != null && date.equals(latest.optString("date"))) {
                portfolioHistory.put(portfolioHistory.length() - 1, point);
            } else {
                portfolioHistory.put(point);
                while (portfolioHistory.length() > 365) portfolioHistory.remove(0);
            }
            getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putString("portfolioHistory", portfolioHistory.toString())
                    .apply();
        } catch (JSONException error) {
            Log.e("SafarPSX", "Could not save portfolio performance snapshot.", error);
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
        view.setMinHeight(dp(44));
        view.setMinWidth(dp(44));
        view.setFocusable(true);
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

    private GradientDrawable gradientRounded(int[] colors, int radius) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, colors);
        drawable.setCornerRadius(dp(radius));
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
        String sector = "";
        double ldcp;
        double open;
        double high;
        double low;
        double current;
        double change;
        double volume;
        double low52;
        double high52;

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("symbol", symbol);
            item.put("name", name);
            item.put("sector", sector);
            item.put("ldcp", ldcp);
            item.put("open", open);
            item.put("high", high);
            item.put("low", low);
            item.put("current", current);
            item.put("change", change);
            item.put("volume", volume);
            item.put("low52", low52);
            item.put("high52", high52);
            return item;
        }

        private static class ScreenerCriteria {
            String sector = "";
            Double minPrice;
            Double maxPrice;
            Double minVolume;
            Double maxVolume;
            Double minChange;
            Double maxChange;
            Double minPe;
            Double maxPe;
            Double minYield;
            Double maxYield;

            boolean needsFundamentals() {
                return minPe != null || maxPe != null || minYield != null || maxYield != null;
            }

            boolean hasFilters() {
                return !sector.isEmpty() || minPrice != null || maxPrice != null
                        || minVolume != null || maxVolume != null
                        || minChange != null || maxChange != null
                        || minPe != null || maxPe != null
                        || minYield != null || maxYield != null;
            }

            boolean isValid() {
                return inOrder(minPrice, maxPrice) && inOrder(minVolume, maxVolume)
                        && inOrder(minChange, maxChange) && inOrder(minPe, maxPe)
                        && inOrder(minYield, maxYield);
            }

            boolean matches(Stock stock, PsxDataScraper.CompanyData company) {
                if (!sector.isEmpty() && !sector.equalsIgnoreCase(stock.sector)) return false;
                if (!within(stock.current, minPrice, maxPrice)
                        || !within(stock.volume, minVolume, maxVolume)
                        || !within(stock.change, minChange, maxChange)) return false;
                if (!needsFundamentals()) return true;
                if (company == null) return false;
                Double pe = metric(company, "P/E", "P/E Ratio", "P/E Ratio (TTM)");
                Double yield = metric(company, "Dividend Yield", "Dividend Yield (%)");
                return within(pe, minPe, maxPe) && within(yield, minYield, maxYield);
            }

            private Double metric(PsxDataScraper.CompanyData company, String... hints) {
                String value = "";
                for (String hint : hints) {
                    for (Map.Entry<String, String> entry : company.quote.entrySet()) {
                        if (entry.getKey().equalsIgnoreCase(hint)
                                || entry.getKey().toLowerCase(Locale.US).contains(hint.toLowerCase(Locale.US))) {
                            value = entry.getValue();
                            break;
                        }
                    }
                    if (!value.isEmpty()) break;
                }
                if (value.isEmpty()) {
                    for (String hint : hints) {
                        for (Map.Entry<String, String> entry : company.fundamentals.entrySet()) {
                            if (entry.getKey().equalsIgnoreCase(hint)
                                    || entry.getKey().toLowerCase(Locale.US).contains(hint.toLowerCase(Locale.US))) {
                                value = entry.getValue();
                                break;
                            }
                        }
                        if (!value.isEmpty()) break;
                    }
                }
                if (value.isEmpty()) return null;
                String cleaned = value.replace(",", "").replace("%", "").replace("x", "")
                        .replace("X", "").replace("(", "-").replace(")", "").trim();
                try {
                    return Double.parseDouble(cleaned);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }

            private boolean within(double value, Double min, Double max) {
                return (min == null || value >= min) && (max == null || value <= max);
            }

            private boolean within(Double value, Double min, Double max) {
                if (min == null && max == null) return true;
                return value != null && within(value.doubleValue(), min, max);
            }

            private boolean inOrder(Double min, Double max) {
                return min == null || max == null || min <= max;
            }
        }

        static Stock fromJson(JSONObject item) {
            Stock stock = new Stock();
            stock.symbol = item.optString("symbol");
            stock.name = item.optString("name");
            stock.sector = item.optString("sector");
            stock.ldcp = item.optDouble("ldcp");
            stock.open = item.optDouble("open");
            stock.high = item.optDouble("high");
            stock.low = item.optDouble("low");
            stock.current = item.optDouble("current");
            stock.change = item.optDouble("change");
            stock.volume = item.optDouble("volume");
            stock.low52 = item.optDouble("low52");
            stock.high52 = item.optDouble("high52");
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

    private static class NoticeItem {
        final String symbol;
        final String companyName;
        final String category;
        final PsxDataScraper.Notice notice;

        NoticeItem(String symbol, String companyName, String category,
                   PsxDataScraper.Notice notice) {
            this.symbol = symbol;
            this.companyName = companyName;
            this.category = category;
            this.notice = notice;
        }
    }

    private static class DividendEntry {
        String symbol = "";
        double shares;
        double perShare;
        long paidAt = System.currentTimeMillis();
        String note = "";

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("symbol", symbol);
            item.put("shares", shares);
            item.put("perShare", perShare);
            item.put("paidAt", paidAt);
            item.put("note", note);
            return item;
        }

        static DividendEntry fromJson(JSONObject item) {
            DividendEntry entry = new DividendEntry();
            entry.symbol = item.optString("symbol", "").toUpperCase(Locale.US);
            entry.shares = item.optDouble("shares");
            entry.perShare = item.optDouble("perShare");
            entry.paidAt = item.optLong("paidAt", System.currentTimeMillis());
            entry.note = item.optString("note", "");
            return entry;
        }
    }

    private static class PriceAlert {
        String symbol = "";
        double target;
        boolean above = true;
        boolean triggered;

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("symbol", symbol);
            item.put("target", target);
            item.put("above", above);
            item.put("triggered", triggered);
            return item;
        }

        static PriceAlert fromJson(JSONObject item) {
            PriceAlert alert = new PriceAlert();
            alert.symbol = item.optString("symbol", "").toUpperCase(Locale.US);
            alert.target = item.optDouble("target");
            alert.above = item.optBoolean("above", true);
            alert.triggered = item.optBoolean("triggered", false);
            return alert;
        }
    }

    private static class IndexData {
        String code = "";
        String high = "--";
        String low = "--";
        String volume = "--";
        double current;
        double changePercent;

        JSONObject toJson() throws JSONException {
            JSONObject item = new JSONObject();
            item.put("code", code);
            item.put("high", high);
            item.put("low", low);
            item.put("volume", volume);
            item.put("current", current);
            item.put("changePercent", changePercent);
            return item;
        }

        static IndexData fromJson(JSONObject item) {
            IndexData index = new IndexData();
            index.code = item.optString("code");
            index.high = item.optString("high", "--");
            index.low = item.optString("low", "--");
            index.volume = item.optString("volume", "--");
            index.current = item.optDouble("current");
            index.changePercent = item.optDouble("changePercent");
            return index;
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
        final List<IndexData> indices = new ArrayList<>();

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
                JSONArray indexItems = new JSONArray();
                for (IndexData index : indices) indexItems.put(index.toJson());
                result.put("indices", indexItems);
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
            JSONArray indexItems = value.optJSONArray("indices");
            if (indexItems != null) {
                for (int i = 0; i < indexItems.length(); i++) {
                    JSONObject item = indexItems.optJSONObject(i);
                    if (item != null) market.indices.add(IndexData.fromJson(item));
                }
            }
            return market;
        }
    }
}
