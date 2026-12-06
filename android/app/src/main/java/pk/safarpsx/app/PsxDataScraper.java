package pk.safarpsx.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PsxDataScraper {
    private static final String BASE_URL = "https://dps.psx.com.pk";
    private static final String HOME_URL = BASE_URL + "/";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36";

    private PsxDataScraper() {}

    static AdvancedData fetchAdvancedData() throws IOException {
        AdvancedData data = new AdvancedData();
        Document tradingPanel = fetchPublicPage(BASE_URL + "/trading-panel");
        Element exchange = tradingPanel.selectFirst("#tradingPanelExchange table");
        if (exchange != null) {
            readFirstTableRow(exchange, data.exchange);
        }

        Element marketSection = tradingPanel.selectFirst("#tradingPanelMarkets");
        if (marketSection != null) {
            for (Element panel : marketSection.select(".tabs__panel")) {
                String code = panel.attr("data-name").trim();
                Element table = panel.selectFirst("table");
                if (table == null) continue;
                for (List<String> row : readTableRows(table)) {
                    if (row.size() < 5) continue;
                    MarketStat stat = new MarketStat();
                    stat.code = code;
                    stat.market = row.get(0);
                    stat.state = row.get(1);
                    stat.trades = row.get(2);
                    stat.volume = row.get(3);
                    stat.value = row.get(4);
                    data.markets.add(stat);
                }
            }
        }

        Element indexSection = tradingPanel.selectFirst("#tradingPanelIndices");
        if (indexSection != null) {
            for (Element table : indexSection.select("table")) {
                for (List<String> row : readTableRows(table)) {
                    if (row.size() < 7) continue;
                    IndexSnapshot index = new IndexSnapshot();
                    index.code = row.get(0);
                    index.current = row.get(1);
                    index.high = row.get(2);
                    index.low = row.get(3);
                    index.change = row.get(4);
                    index.volume = row.get(5);
                    index.value = row.get(6);
                    data.indices.add(index);
                }
            }
        }

        Document eligibleScrips = fetchPublicPage(BASE_URL + "/eligible-scrips");
        readEligibleScrips(eligibleScrips.selectFirst("#IPOTable"), data.ipos);
        readEligibleScrips(eligibleScrips.selectFirst("#FUTTable"), data.futures);
        data.updatedAt = System.currentTimeMillis();
        if (data.exchange.isEmpty() && data.markets.isEmpty()
                && data.indices.isEmpty() && data.ipos.isEmpty() && data.futures.isEmpty()) {
            throw new IOException("PSX advanced market data was empty.");
        }
        return data;
    }

    static IndexDetail fetchIndexDetail(String rawCode) throws IOException {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.US);
        if (!code.matches("[A-Z0-9]{2,12}")) {
            throw new IOException("The PSX index code is invalid.");
        }

        Document page = fetchPublicPage(BASE_URL + "/indices/" + code);
        Element table = page.selectFirst("table");
        if (table == null) throw new IOException("PSX index constituents were not found.");
        IndexDetail detail = new IndexDetail();
        detail.code = code;
        for (Element row : table.select("tbody tr")) {
            Elements cells = row.select("td");
            if (cells.size() < 6) continue;
            Element symbolLink = cells.get(0).selectFirst("a[href]");
            IndexConstituent constituent = new IndexConstituent();
            constituent.symbol = symbolLink == null ? text(cells.get(0)) : text(symbolLink);
            constituent.name = text(cells.get(1));
            constituent.current = numericCell(cells.get(3));
            constituent.changePercent = numericCell(cells.get(5));
            if (!constituent.symbol.isEmpty()) detail.constituents.add(constituent);
        }
        if (detail.constituents.isEmpty()) {
            throw new IOException("PSX returned no constituents for " + code + ".");
        }

        try {
            Connection.Response home = Jsoup.connect(HOME_URL)
                    .userAgent(USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-PK,en;q=0.9")
                    .timeout(20000)
                    .execute();
            String requestId = match(home.body(), "\"_k\"\\s*:\\s*\"([^\"]+)\"");
            if (requestId.isEmpty()) throw new IOException("PSX request token was missing.");
            detail.history = fetchPriceSeries(code, "eod", requestId, home.cookies(),
                    BASE_URL + "/indices/" + code);
        } catch (IOException error) {
            detail.historyError = error.getMessage() == null
                    ? "PSX index history is currently unavailable." : error.getMessage();
        }
        detail.updatedAt = System.currentTimeMillis();
        return detail;
    }

    private static double numericCell(Element cell) {
        if (cell == null) return 0;
        String ordered = cell.attr("data-order");
        String value = ordered.isEmpty() ? text(cell) : ordered;
        try {
            return Double.parseDouble(value.replace(",", "").replace("%", "").trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static Document fetchPublicPage(String url) throws IOException {
        return Jsoup.connect(url)
                .userAgent(USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-PK,en;q=0.9")
                .timeout(25000)
                .get();
    }

    private static void readFirstTableRow(Element table, Map<String, String> output) {
        Elements headers = table.select("thead th");
        Element row = table.selectFirst("tbody tr");
        if (row == null) return;
        Elements cells = row.select("td");
        for (int i = 0; i < Math.min(headers.size(), cells.size()); i++) {
            String key = text(headers.get(i));
            String value = text(cells.get(i));
            if (!key.isEmpty() && !value.isEmpty()) output.put(key, value);
        }
    }

    private static List<List<String>> readTableRows(Element table) {
        List<List<String>> rows = new ArrayList<>();
        for (Element row : table.select("tbody tr")) {
            List<String> cells = new ArrayList<>();
            for (Element cell : row.select("th, td")) cells.add(text(cell));
            if (!cells.isEmpty()) rows.add(cells);
        }
        return rows;
    }

    private static void readEligibleScrips(Element table, List<EligibleScrip> output) {
        if (table == null) return;
        for (List<String> row : readTableRows(table)) {
            if (row.size() < 2 || row.get(0).isEmpty() || row.get(1).isEmpty()) continue;
            EligibleScrip scrip = new EligibleScrip();
            scrip.symbol = row.get(0);
            scrip.name = row.get(1);
            output.add(scrip);
        }
    }

    static CompanyData fetchCompany(String rawSymbol) throws IOException {
        String symbol = rawSymbol == null ? "" : rawSymbol.trim().toUpperCase(Locale.US);
        if (!symbol.matches("[A-Z0-9][A-Z0-9._&-]{0,15}")) {
            throw new IOException("The PSX symbol is invalid.");
        }

        Connection.Response home = Jsoup.connect(HOME_URL)
                .userAgent(USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-PK,en;q=0.9")
                .timeout(20000)
                .execute();
        String requestId = match(home.body(), "\"_k\"\\s*:\\s*\"([^\"]+)\"");
        if (requestId.isEmpty()) throw new IOException("PSX request token was missing.");

        Connection.Response companyResponse = Jsoup.connect(BASE_URL + "/company/" + symbol)
                .userAgent(USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-PK,en;q=0.9")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-Req-Id", requestId)
                .referrer(HOME_URL)
                .cookies(home.cookies())
                .timeout(20000)
                .execute();
        Document company = companyResponse.parse();
        CompanyData data = parseCompany(company, symbol);
        Map<String, String> cookies = new LinkedHashMap<>(home.cookies());
        cookies.putAll(companyResponse.cookies());

        try {
            data.dailyPrices = fetchPriceSeries(symbol, "eod", requestId, cookies, companyResponse.url().toString());
        } catch (IOException error) {
            data.dailyChartError = error.getMessage();
        }
        try {
            data.intradayPrices = fetchPriceSeries(symbol, "int", requestId, cookies, companyResponse.url().toString());
        } catch (IOException error) {
            data.intradayChartError = error.getMessage();
        }
        try {
            data.news.addAll(fetchPsxNotices(requestId, cookies));
        } catch (IOException error) {
            data.newsError = error.getMessage();
        }
        data.updatedAt = System.currentTimeMillis();
        return data;
    }

    private static CompanyData parseCompany(Document document, String symbol) throws IOException {
        Element quote = document.selectFirst("#quote");
        if (quote == null) throw new IOException("PSX company quote was not found.");

        CompanyData data = new CompanyData();
        data.symbol = symbol;
        data.companyName = text(quote.selectFirst(".quote__name"));
        data.sector = text(quote.selectFirst(".quote__sector"));
        data.price = text(quote.selectFirst(".quote__close"));
        data.change = text(quote.selectFirst(".quote__change .quote__value"));
        data.changePercent = text(quote.selectFirst(".quote__change .quote__percent"));
        data.quoteDate = text(quote.selectFirst(".quote__date"));

        Element regularPanel = quote.selectFirst(".tabs__panel[data-name=REG]");
        if (regularPanel != null) collectQuoteStats(regularPanel, data.quote);

        Element profile = document.selectFirst("#profile");
        if (profile != null) {
            for (Element item : profile.select(".profile__item")) {
                String title = text(item.selectFirst(".item__head"));
                String value = profileValue(item);
                if (!title.isEmpty() && !value.isEmpty()) data.profile.put(title, value);
            }
        }
        Element equity = document.selectFirst("#equity");
        if (equity != null) collectSimpleRows(equity, data.profile, "Equity · ");

        collectFinancials(document.selectFirst("#financials"), "Financials", data.fundamentals);
        collectFinancials(document.selectFirst("#ratios"), "Ratios", data.fundamentals);
        Element payouts = document.selectFirst("#payouts");
        if (payouts != null) data.payouts.addAll(readNotices(payouts, "Payout"));
        Element announcements = document.selectFirst("#announcements");
        if (announcements != null) data.announcements.addAll(readNotices(announcements, ""));
        return data;
    }

    private static void collectQuoteStats(Element section, Map<String, String> target) {
        for (Element item : section.select(".stats_item")) {
            String label = text(item.selectFirst(".stats_label"));
            String value = text(item.selectFirst(".stats_value"));
            if (!label.isEmpty() && !value.isEmpty()) {
                target.put(cleanLabel(label), value);
            }
        }
    }

    private static void collectFinancials(Element section, String group, Map<String, String> target) {
        if (section == null) return;
        Elements panels = section.select(".tabs__panel");
        if (panels.isEmpty()) panels = new Elements(section);
        for (Element panel : panels) {
            String period = panel.hasAttr("data-name") ? panel.attr("data-name").trim() : "";
            for (Element table : panel.select("table")) {
                Elements headers = table.select("thead th");
                for (Element row : table.select("tr")) {
                    Elements cells = row.select("th, td");
                    if (cells.size() < 2) continue;
                    String metric = text(cells.get(0));
                    String value = text(cells.get(1));
                    if (metric.isEmpty() || value.isEmpty()) continue;
                    String year = headers.size() > 1 ? text(headers.get(1)) : "";
                    StringBuilder key = new StringBuilder(group);
                    if (!period.isEmpty()) key.append(" · ").append(period);
                    key.append(" · ").append(metric);
                    if (!year.isEmpty()) key.append(" (").append(year).append(')');
                    target.put(key.toString(), value);
                    target.putIfAbsent(metric, value);
                }
            }
        }
    }

    private static void collectSimpleRows(Element section, Map<String, String> target, String prefix) {
        for (Element row : section.select("table tr")) {
            Elements cells = row.select("th, td");
            if (cells.size() < 2) continue;
            String key = text(cells.get(0));
            String value = text(cells.get(1));
            if (!key.isEmpty() && !value.isEmpty()) target.put(prefix + key, value);
        }
        for (Element item : section.select(".stats_item")) {
            String key = text(item.selectFirst(".stats_label"));
            String value = text(item.selectFirst(".stats_value"));
            if (!key.isEmpty() && !value.isEmpty()) target.put(prefix + key, value);
        }
    }

    private static String profileValue(Element item) {
        List<String> parts = new ArrayList<>();
        for (Element paragraph : item.select("p")) {
            String value = text(paragraph);
            if (!value.isEmpty()) parts.add(value);
        }
        for (Element row : item.select("table tr")) {
            Elements cells = row.select("th, td");
            if (cells.isEmpty()) continue;
            List<String> values = new ArrayList<>();
            for (Element cell : cells) {
                String value = text(cell);
                if (!value.isEmpty()) values.add(value);
            }
            if (!values.isEmpty()) parts.add(join(values, " · "));
        }
        if (parts.isEmpty()) {
            String value = text(item);
            String title = text(item.selectFirst(".item__head"));
            if (!title.isEmpty() && value.startsWith(title)) value = value.substring(title.length()).trim();
            return value;
        }
        return join(parts, "\n");
    }

    private static List<Notice> readNotices(Element section, String defaultCategory) {
        List<Notice> notices = new ArrayList<>();
        for (Element panel : section.select(".tabs__panel")) {
            String category = panel.hasAttr("data-name") ? panel.attr("data-name").trim() : defaultCategory;
            readNoticeRows(panel, category, notices);
        }
        if (notices.isEmpty()) readNoticeRows(section, defaultCategory, notices);
        return notices;
    }

    private static void readNoticeRows(Element section, String category, List<Notice> output) {
        for (Element row : section.select("table tbody tr")) {
            Elements cells = row.select("td");
            if (cells.size() < 2) continue;
            Notice notice = new Notice();
            notice.date = text(cells.get(0));
            notice.title = text(cells.get(1));
            notice.category = category;
            for (Element link : row.select("a[href]")) {
                String href = link.attr("href");
                if (href.startsWith("/download/")) {
                    notice.url = BASE_URL + href;
                    break;
                }
            }
            if (!notice.title.isEmpty()) output.add(notice);
        }
    }

    private static List<PricePoint> fetchPriceSeries(
            String symbol, String type, String requestId, Map<String, String> cookies, String referrer
    ) throws IOException {
        String body = Jsoup.connect(BASE_URL + "/timeseries/" + type + "/" + symbol)
                .userAgent(USER_AGENT)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-Req-Id", requestId)
                .referrer(referrer)
                .cookies(cookies)
                .ignoreContentType(true)
                .timeout(20000)
                .execute()
                .body();
        try {
            JSONObject response = new JSONObject(body);
            JSONArray rows = response.optJSONArray("data");
            if (response.optInt("status") != 1 || rows == null) {
                throw new IOException("PSX did not return " + type + " chart data.");
            }
            List<PricePoint> points = new ArrayList<>();
            for (int i = rows.length() - 1; i >= 0; i--) {
                JSONArray row = rows.optJSONArray(i);
                if (row == null || row.length() < 2) continue;
                long timestamp = row.optLong(0);
                double value = row.optDouble(1, Double.NaN);
                if (timestamp <= 0 || Double.isNaN(value) || Double.isInfinite(value)) continue;
                points.add(new PricePoint(timestamp, value));
            }
            if (points.isEmpty()) throw new IOException("PSX chart data was empty.");
            return points;
        } catch (JSONException error) {
            throw new IOException("PSX chart data could not be read.", error);
        }
    }

    private static List<Notice> fetchPsxNotices(String requestId, Map<String, String> cookies)
            throws IOException {
        String body = Jsoup.connect(BASE_URL + "/announcements")
                .userAgent(USER_AGENT)
                .header("Accept", "text/html, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-Req-Id", requestId)
                .referrer(BASE_URL + "/announcements/psx")
                .cookies(cookies)
                .data("type", "E")
                .data("symbol", "")
                .data("query", "")
                .data("count", "20")
                .data("offset", "0")
                .data("date_from", "")
                .data("date_to", "")
                .data("page", "annc")
                .timeout(20000)
                .execute()
                .body();
        Document fragment = Jsoup.parseBodyFragment(body);
        List<Notice> notices = new ArrayList<>();
        Element table = fragment.selectFirst("#announcementsTable");
        if (table == null) throw new IOException("PSX notice list was missing.");
        for (Element row : table.select("tbody tr")) {
            Elements cells = row.select("td");
            if (cells.size() < 3) continue;
            Notice notice = new Notice();
            notice.date = text(cells.get(0));
            notice.title = text(cells.get(2));
            notice.category = "PSX Notice";
            Element link = cells.size() > 3 ? cells.get(3).selectFirst("a[href]") : null;
            if (link != null) {
                String href = link.attr("href");
                if (href.startsWith("/download/")) notice.url = BASE_URL + href;
            }
            if (!notice.title.isEmpty()) notices.add(notice);
        }
        return notices;
    }

    private static String match(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        return matcher.find() ? matcher.group(1).trim() : "";
    }

    private static String text(Element element) {
        return element == null ? "" : element.text().replaceAll("\\s+", " ").trim();
    }

    private static String cleanLabel(String value) {
        return value.replaceAll("[*^]+$", "").replaceAll("\\s+", " ").trim();
    }

    private static String join(List<String> values, String delimiter) {
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (result.length() > 0) result.append(delimiter);
            result.append(value);
        }
        return result.toString();
    }

    static final class AdvancedData {
        long updatedAt;
        final Map<String, String> exchange = new LinkedHashMap<>();
        final List<MarketStat> markets = new ArrayList<>();
        final List<IndexSnapshot> indices = new ArrayList<>();
        final List<EligibleScrip> ipos = new ArrayList<>();
        final List<EligibleScrip> futures = new ArrayList<>();

        JSONObject toJson() throws JSONException {
            JSONObject value = new JSONObject();
            value.put("updatedAt", updatedAt);
            value.put("exchange", mapToJson(exchange));
            value.put("markets", marketStatsToJson(markets));
            value.put("indices", indicesToJson(indices));
            value.put("ipos", eligibleScripsToJson(ipos));
            value.put("futures", eligibleScripsToJson(futures));
            return value;
        }

        static final class IndexDetail {
            String code = "";
            String historyError = "";
            long updatedAt;
            final List<IndexConstituent> constituents = new ArrayList<>();
            List<PricePoint> history = new ArrayList<>();
        }

        static final class IndexConstituent {
            String symbol = "";
            String name = "";
            double current;
            double changePercent;
        }

        static AdvancedData fromJson(JSONObject value) {
            AdvancedData data = new AdvancedData();
            data.updatedAt = value.optLong("updatedAt");
            readMap(value.optJSONObject("exchange"), data.exchange);
            readMarketStats(value.optJSONArray("markets"), data.markets);
            readIndices(value.optJSONArray("indices"), data.indices);
            readEligibleScrips(value.optJSONArray("ipos"), data.ipos);
            readEligibleScrips(value.optJSONArray("futures"), data.futures);
            return data;
        }
    }

    static final class MarketStat {
        String code = "";
        String market = "";
        String state = "";
        String trades = "";
        String volume = "";
        String value = "";
    }

    static final class IndexSnapshot {
        String code = "";
        String current = "";
        String high = "";
        String low = "";
        String change = "";
        String volume = "";
        String value = "";
    }

    static final class EligibleScrip {
        String symbol = "";
        String name = "";
    }

    private static JSONArray marketStatsToJson(List<MarketStat> rows) throws JSONException {
        JSONArray result = new JSONArray();
        for (MarketStat row : rows) {
            JSONObject item = new JSONObject();
            item.put("code", row.code);
            item.put("market", row.market);
            item.put("state", row.state);
            item.put("trades", row.trades);
            item.put("volume", row.volume);
            item.put("value", row.value);
            result.put(item);
        }
        return result;
    }

    private static void readMarketStats(JSONArray source, List<MarketStat> target) {
        if (source == null) return;
        for (int i = 0; i < source.length(); i++) {
            JSONObject item = source.optJSONObject(i);
            if (item == null) continue;
            MarketStat row = new MarketStat();
            row.code = item.optString("code");
            row.market = item.optString("market");
            row.state = item.optString("state");
            row.trades = item.optString("trades");
            row.volume = item.optString("volume");
            row.value = item.optString("value");
            target.add(row);
        }
    }

    private static JSONArray indicesToJson(List<IndexSnapshot> rows) throws JSONException {
        JSONArray result = new JSONArray();
        for (IndexSnapshot row : rows) {
            JSONObject item = new JSONObject();
            item.put("code", row.code);
            item.put("current", row.current);
            item.put("high", row.high);
            item.put("low", row.low);
            item.put("change", row.change);
            item.put("volume", row.volume);
            item.put("value", row.value);
            result.put(item);
        }
        return result;
    }

    private static void readIndices(JSONArray source, List<IndexSnapshot> target) {
        if (source == null) return;
        for (int i = 0; i < source.length(); i++) {
            JSONObject item = source.optJSONObject(i);
            if (item == null) continue;
            IndexSnapshot row = new IndexSnapshot();
            row.code = item.optString("code");
            row.current = item.optString("current");
            row.high = item.optString("high");
            row.low = item.optString("low");
            row.change = item.optString("change");
            row.volume = item.optString("volume");
            row.value = item.optString("value");
            target.add(row);
        }
    }

    private static JSONArray eligibleScripsToJson(List<EligibleScrip> rows) throws JSONException {
        JSONArray result = new JSONArray();
        for (EligibleScrip row : rows) {
            JSONObject item = new JSONObject();
            item.put("symbol", row.symbol);
            item.put("name", row.name);
            result.put(item);
        }
        return result;
    }

    private static void readEligibleScrips(JSONArray source, List<EligibleScrip> target) {
        if (source == null) return;
        for (int i = 0; i < source.length(); i++) {
            JSONObject item = source.optJSONObject(i);
            if (item == null) continue;
            EligibleScrip row = new EligibleScrip();
            row.symbol = item.optString("symbol");
            row.name = item.optString("name");
            target.add(row);
        }
    }

    static final class CompanyData {
        String symbol = "";
        String companyName = "";
        String sector = "";
        String price = "";
        String change = "";
        String changePercent = "";
        String quoteDate = "";
        String dailyChartError = "";
        String intradayChartError = "";
        String newsError = "";
        long updatedAt;
        final Map<String, String> quote = new LinkedHashMap<>();
        final Map<String, String> fundamentals = new LinkedHashMap<>();
        final Map<String, String> profile = new LinkedHashMap<>();
        final List<Notice> announcements = new ArrayList<>();
        final List<Notice> payouts = new ArrayList<>();
        final List<Notice> news = new ArrayList<>();
        List<PricePoint> dailyPrices = new ArrayList<>();
        List<PricePoint> intradayPrices = new ArrayList<>();

        JSONObject toJson() throws JSONException {
            JSONObject value = new JSONObject();
            value.put("symbol", symbol);
            value.put("companyName", companyName);
            value.put("sector", sector);
            value.put("price", price);
            value.put("change", change);
            value.put("changePercent", changePercent);
            value.put("quoteDate", quoteDate);
            value.put("dailyChartError", dailyChartError);
            value.put("intradayChartError", intradayChartError);
            value.put("newsError", newsError);
            value.put("updatedAt", updatedAt);
            value.put("quote", mapToJson(quote));
            value.put("fundamentals", mapToJson(fundamentals));
            value.put("profile", mapToJson(profile));
            value.put("announcements", noticesToJson(announcements));
            value.put("payouts", noticesToJson(payouts));
            value.put("news", noticesToJson(news));
            value.put("dailyPrices", pricesToJson(dailyPrices));
            value.put("intradayPrices", pricesToJson(intradayPrices));
            return value;
        }

        static CompanyData fromJson(JSONObject value) {
            CompanyData data = new CompanyData();
            data.symbol = value.optString("symbol");
            data.companyName = value.optString("companyName");
            data.sector = value.optString("sector");
            data.price = value.optString("price");
            data.change = value.optString("change");
            data.changePercent = value.optString("changePercent");
            data.quoteDate = value.optString("quoteDate");
            data.dailyChartError = value.optString("dailyChartError");
            data.intradayChartError = value.optString("intradayChartError");
            data.newsError = value.optString("newsError");
            data.updatedAt = value.optLong("updatedAt");
            readMap(value.optJSONObject("quote"), data.quote);
            readMap(value.optJSONObject("fundamentals"), data.fundamentals);
            readMap(value.optJSONObject("profile"), data.profile);
            readNotices(value.optJSONArray("announcements"), data.announcements);
            readNotices(value.optJSONArray("payouts"), data.payouts);
            readNotices(value.optJSONArray("news"), data.news);
            data.dailyPrices = readPrices(value.optJSONArray("dailyPrices"));
            data.intradayPrices = readPrices(value.optJSONArray("intradayPrices"));
            return data;
        }
    }

    static final class Notice {
        String date = "";
        String category = "";
        String title = "";
        String url = "";

        private JSONObject toJson() throws JSONException {
            JSONObject value = new JSONObject();
            value.put("date", date);
            value.put("category", category);
            value.put("title", title);
            value.put("url", url);
            return value;
        }

        private static Notice fromJson(JSONObject value) {
            Notice notice = new Notice();
            notice.date = value.optString("date");
            notice.category = value.optString("category");
            notice.title = value.optString("title");
            notice.url = value.optString("url");
            return notice;
        }
    }

    static final class PricePoint {
        final long timestamp;
        final double value;

        PricePoint(long timestamp, double value) {
            this.timestamp = timestamp;
            this.value = value;
        }
    }

    private static JSONObject mapToJson(Map<String, String> values) throws JSONException {
        JSONObject result = new JSONObject();
        for (Map.Entry<String, String> entry : values.entrySet()) result.put(entry.getKey(), entry.getValue());
        return result;
    }

    private static void readMap(JSONObject source, Map<String, String> target) {
        if (source == null) return;
        Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            target.put(key, source.optString(key));
        }
    }

    private static JSONArray noticesToJson(List<Notice> notices) throws JSONException {
        JSONArray result = new JSONArray();
        for (Notice notice : notices) result.put(notice.toJson());
        return result;
    }

    private static void readNotices(JSONArray source, List<Notice> target) {
        if (source == null) return;
        for (int i = 0; i < source.length(); i++) {
            JSONObject value = source.optJSONObject(i);
            if (value != null) target.add(Notice.fromJson(value));
        }
    }

    private static JSONArray pricesToJson(List<PricePoint> prices) throws JSONException {
        JSONArray result = new JSONArray();
        for (PricePoint price : prices) {
            JSONObject point = new JSONObject();
            point.put("timestamp", price.timestamp);
            point.put("value", price.value);
            result.put(point);
        }
        return result;
    }

    private static List<PricePoint> readPrices(JSONArray source) {
        List<PricePoint> prices = new ArrayList<>();
        if (source == null) return prices;
        for (int i = 0; i < source.length(); i++) {
            JSONObject point = source.optJSONObject(i);
            if (point != null) prices.add(new PricePoint(
                    point.optLong("timestamp"),
                    point.optDouble("value", Double.NaN)
            ));
        }
        return prices;
    }
}
