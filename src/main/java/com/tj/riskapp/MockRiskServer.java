package com.tj.riskapp;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mock OTC Derivatives Counterparty Risk System ("RiskHub").
 *
 * A small replica of a bank's counterparty credit risk platform, built with the JDK only
 * (no external libraries) so it can run anywhere Java runs.
 *
 * It supports: login tokens (two roles), trade booking and cancellation, collateral with
 * haircuts, FX market data, and counterparty exposure with netting and credit limits.
 * It also serves a small web UI for Selenium tests.
 *
 * Run:  mvn compile exec:java      (then open http://localhost:8085)
 */
public class MockRiskServer {

    // ---------- reference data ----------
    static final Map<String, Double> FX_TO_USD = new LinkedHashMap<>();
    static final Map<String, Double> HAIRCUTS = new LinkedHashMap<>();
    static final Map<String, String[]> COUNTERPARTIES = new LinkedHashMap<>(); // id -> {name, rating, limitUsd}
    static final Set<String> TRADE_TYPES = new LinkedHashSet<>(List.of("IRS", "FX_FORWARD", "FX_OPTION", "CDS"));
    static final Map<String, String[]> USERS = Map.of(            // username -> {password, role}
            "risk_user", new String[]{"Passw0rd!", "TRADER"},
            "viewer", new String[]{"View0nly!", "VIEWER"});

    static {
        FX_TO_USD.put("USD", 1.0);
        FX_TO_USD.put("EUR", 1.08);
        FX_TO_USD.put("GBP", 1.27);
        FX_TO_USD.put("INR", 0.012);

        HAIRCUTS.put("CASH", 0.0);
        HAIRCUTS.put("GOVT_BOND", 0.02);
        HAIRCUTS.put("CORP_BOND", 0.10);
        HAIRCUTS.put("EQUITY", 0.15);

        COUNTERPARTIES.put("CP001", new String[]{"Alpha Capital Fund", "A", "50000000"});
        COUNTERPARTIES.put("CP002", new String[]{"Beta Industries Ltd", "BBB", "20000000"});
        COUNTERPARTIES.put("CP003", new String[]{"Gamma Pension Trust", "AA", "100000000"});
        COUNTERPARTIES.put("CP004", new String[]{"Delta Energy Corp", "BB", "10000000"});
    }

    // ---------- in-memory stores ----------
    final Map<String, Map<String, Object>> trades = new ConcurrentHashMap<>();
    final Map<String, Map<String, Object>> collateral = new ConcurrentHashMap<>();
    final Map<String, String> tokens = new ConcurrentHashMap<>();   // token -> username
    final AtomicInteger tradeSeq = new AtomicInteger(100000);
    final AtomicInteger collSeq = new AtomicInteger(5000);

    private HttpServer server;
    private final int port;

    public MockRiskServer(int port) { this.port = port; }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8085;
        MockRiskServer s = new MockRiskServer(port);
        s.seedDemoData();
        s.start();
        System.out.println("RiskHub mock running at http://localhost:" + port + "  (Ctrl+C to stop)");
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::route);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
    }

    public void stop() { if (server != null) server.stop(0); }

    /** A few demo trades on CP003 so the UI is not empty when you open it manually. */
    public void seedDemoData() {
        bookTrade(parseJson("{\"tradeType\":\"IRS\",\"counterpartyId\":\"CP003\",\"notional\":25000000,\"currency\":\"USD\",\"mtm\":1200000,\"tradeDate\":\"2026-01-15\",\"maturityDate\":\"2031-01-15\"}"), "system");
        bookTrade(parseJson("{\"tradeType\":\"FX_FORWARD\",\"counterpartyId\":\"CP003\",\"notional\":10000000,\"currency\":\"EUR\",\"mtm\":-300000,\"tradeDate\":\"2026-06-01\",\"maturityDate\":\"2027-06-01\"}"), "system");
    }

    // =====================================================================
    // Routing
    // =====================================================================
    private void route(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();

            if (!path.startsWith("/api/")) { serveStatic(ex, path); return; }

            // ---- public endpoints ----
            if (path.equals("/api/health") && method.equals("GET")) { send(ex, 200, "{\"status\":\"UP\",\"service\":\"RiskHub\"}"); return; }
            if (path.equals("/api/auth/token") && method.equals("POST")) { login(ex); return; }
            if (path.equals("/api/test/reset") && method.equals("POST")) { reset(ex); return; }

            // ---- everything else needs a valid token ----
            String user = authenticate(ex);
            if (user == null) { send(ex, 401, error("UNAUTHORIZED", "Missing or invalid bearer token")); return; }
            String role = USERS.get(user)[1];

            if (path.equals("/api/marketdata/fx") && method.equals("GET")) { send(ex, 200, fxJson()); return; }
            if (path.equals("/api/counterparties") && method.equals("GET")) { send(ex, 200, counterpartiesJson()); return; }

            if (path.equals("/api/trades") && method.equals("POST")) {
                if (!role.equals("TRADER")) { send(ex, 403, error("FORBIDDEN", "Role " + role + " cannot book trades")); return; }
                handleBook(ex, user); return;
            }
            if (path.equals("/api/trades") && method.equals("GET")) { listTrades(ex); return; }

            Matcher m = Pattern.compile("^/api/trades/([A-Z0-9-]+)$").matcher(path);
            if (m.matches()) {
                String id = m.group(1);
                if (method.equals("GET")) { getTrade(ex, id); return; }
                if (method.equals("DELETE")) {
                    if (!role.equals("TRADER")) { send(ex, 403, error("FORBIDDEN", "Role " + role + " cannot cancel trades")); return; }
                    cancelTrade(ex, id); return;
                }
            }

            if (path.equals("/api/collateral") && method.equals("POST")) {
                if (!role.equals("TRADER")) { send(ex, 403, error("FORBIDDEN", "Role " + role + " cannot post collateral")); return; }
                postCollateral(ex); return;
            }

            m = Pattern.compile("^/api/exposure/([A-Z0-9]+)$").matcher(path);
            if (m.matches() && method.equals("GET")) { exposure(ex, m.group(1)); return; }

            send(ex, 404, error("NOT_FOUND", "No endpoint " + method + " " + path));
        } catch (Exception e) {
            send(ex, 500, error("INTERNAL_ERROR", e.getClass().getSimpleName()));
        }
    }

    // =====================================================================
    // Auth
    // =====================================================================
    private void login(HttpExchange ex) throws IOException {
        Map<String, Object> body = parseJson(readBody(ex));
        String u = str(body.get("username")), p = str(body.get("password"));
        if (u == null || p == null) { send(ex, 400, error("VALIDATION_ERROR", "username and password are required")); return; }
        String[] rec = USERS.get(u);
        if (rec == null || !rec[0].equals(p)) { send(ex, 401, error("UNAUTHORIZED", "Invalid credentials")); return; }
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, u);
        send(ex, 200, "{\"token\":\"" + token + "\",\"tokenType\":\"Bearer\",\"expiresIn\":3600,\"role\":\"" + rec[1] + "\"}");
    }

    private String authenticate(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Authorization");
        if (h == null || !h.startsWith("Bearer ")) return null;
        return tokens.get(h.substring(7).trim());
    }

    // =====================================================================
    // Trades
    // =====================================================================
    private void handleBook(HttpExchange ex, String user) throws IOException {
        Map<String, Object> body = parseJson(readBody(ex));
        String err = validateTrade(body);
        if (err != null) { send(ex, 400, error("VALIDATION_ERROR", err)); return; }
        Map<String, Object> t = bookTrade(body, user);
        send(ex, 201, toJson(t));
    }

    String validateTrade(Map<String, Object> b) {
        for (String f : List.of("tradeType", "counterpartyId", "notional", "currency", "mtm", "tradeDate", "maturityDate"))
            if (b.get(f) == null || b.get(f).toString().isBlank()) return f + " is required";
        if (!TRADE_TYPES.contains(str(b.get("tradeType")))) return "tradeType must be one of " + TRADE_TYPES;
        if (!COUNTERPARTIES.containsKey(str(b.get("counterpartyId")))) return "unknown counterpartyId " + b.get("counterpartyId");
        if (!FX_TO_USD.containsKey(str(b.get("currency")))) return "unsupported currency " + b.get("currency");
        Double notional = num(b.get("notional"));
        if (notional == null) return "notional must be a number";
        if (notional <= 0) return "notional must be greater than 0";
        if (num(b.get("mtm")) == null) return "mtm must be a number";
        try {
            LocalDate td = LocalDate.parse(str(b.get("tradeDate")));
            LocalDate md = LocalDate.parse(str(b.get("maturityDate")));
            if (!md.isAfter(td)) return "maturityDate must be after tradeDate";
        } catch (DateTimeParseException e) { return "dates must be in yyyy-MM-dd format"; }
        return null;
    }

    Map<String, Object> bookTrade(Map<String, Object> b, String user) {
        String id = "TRD-" + tradeSeq.incrementAndGet();
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("tradeId", id);
        t.put("tradeType", str(b.get("tradeType")));
        t.put("counterpartyId", str(b.get("counterpartyId")));
        t.put("notional", num(b.get("notional")));
        t.put("currency", str(b.get("currency")));
        t.put("mtm", num(b.get("mtm")));
        t.put("tradeDate", str(b.get("tradeDate")));
        t.put("maturityDate", str(b.get("maturityDate")));
        t.put("status", "BOOKED");
        t.put("bookedBy", user);
        trades.put(id, t);
        return t;
    }

    private void listTrades(HttpExchange ex) throws IOException {
        String cp = queryParam(ex, "counterpartyId");
        String status = queryParam(ex, "status");
        List<Map<String, Object>> list = new ArrayList<>();
        trades.values().stream()
                .filter(t -> cp == null || cp.equals(t.get("counterpartyId")))
                .filter(t -> status == null || status.equals(t.get("status")))
                .sorted(Comparator.comparing(t -> t.get("tradeId").toString()))
                .forEach(list::add);
        StringBuilder sb = new StringBuilder("{\"count\":" + list.size() + ",\"trades\":[");
        for (int i = 0; i < list.size(); i++) sb.append(i > 0 ? "," : "").append(toJson(list.get(i)));
        send(ex, 200, sb.append("]}").toString());
    }

    private void getTrade(HttpExchange ex, String id) throws IOException {
        Map<String, Object> t = trades.get(id);
        if (t == null) { send(ex, 404, error("NOT_FOUND", "Trade " + id + " not found")); return; }
        send(ex, 200, toJson(t));
    }

    private void cancelTrade(HttpExchange ex, String id) throws IOException {
        Map<String, Object> t = trades.get(id);
        if (t == null) { send(ex, 404, error("NOT_FOUND", "Trade " + id + " not found")); return; }
        if ("CANCELLED".equals(t.get("status"))) { send(ex, 409, error("CONFLICT", "Trade " + id + " is already cancelled")); return; }
        t.put("status", "CANCELLED");
        send(ex, 204, null);
    }

    // =====================================================================
    // Collateral
    // =====================================================================
    private void postCollateral(HttpExchange ex) throws IOException {
        Map<String, Object> b = parseJson(readBody(ex));
        for (String f : List.of("counterpartyId", "assetType", "currency", "marketValue"))
            if (b.get(f) == null) { send(ex, 400, error("VALIDATION_ERROR", f + " is required")); return; }
        String cp = str(b.get("counterpartyId")), asset = str(b.get("assetType")), ccy = str(b.get("currency"));
        Double mv = num(b.get("marketValue"));
        if (!COUNTERPARTIES.containsKey(cp)) { send(ex, 400, error("VALIDATION_ERROR", "unknown counterpartyId " + cp)); return; }
        if (!HAIRCUTS.containsKey(asset)) { send(ex, 400, error("VALIDATION_ERROR", "assetType must be one of " + HAIRCUTS.keySet())); return; }
        if (!FX_TO_USD.containsKey(ccy)) { send(ex, 400, error("VALIDATION_ERROR", "unsupported currency " + ccy)); return; }
        if (mv == null || mv <= 0) { send(ex, 400, error("VALIDATION_ERROR", "marketValue must be greater than 0")); return; }

        double haircut = HAIRCUTS.get(asset);
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("collateralId", "COL-" + collSeq.incrementAndGet());
        c.put("counterpartyId", cp);
        c.put("assetType", asset);
        c.put("currency", ccy);
        c.put("marketValue", mv);
        c.put("haircutPct", round2(haircut * 100));
        c.put("valueAfterHaircut", round2(mv * (1 - haircut)));
        collateral.put(c.get("collateralId").toString(), c);
        send(ex, 201, toJson(c));
    }

    // =====================================================================
    // Exposure  (one netting set per counterparty, reported in USD)
    // =====================================================================
    Map<String, Object> calcExposure(String cp) {
        double gross = 0, net = 0, coll = 0;
        int live = 0;
        for (Map<String, Object> t : trades.values()) {
            if (!cp.equals(t.get("counterpartyId")) || !"BOOKED".equals(t.get("status"))) continue;
            double mtmUsd = (Double) t.get("mtm") * FX_TO_USD.get(t.get("currency").toString());
            if (mtmUsd > 0) gross += mtmUsd;
            net += mtmUsd;
            live++;
        }
        for (Map<String, Object> c : collateral.values()) {
            if (!cp.equals(c.get("counterpartyId"))) continue;
            coll += (Double) c.get("valueAfterHaircut") * FX_TO_USD.get(c.get("currency").toString());
        }
        double netted = Math.max(net, 0);
        double netExposure = Math.max(netted - coll, 0);
        double limit = Double.parseDouble(COUNTERPARTIES.get(cp)[2]);

        Map<String, Object> e = new LinkedHashMap<>();
        e.put("counterpartyId", cp);
        e.put("counterpartyName", COUNTERPARTIES.get(cp)[0]);
        e.put("reportingCurrency", "USD");
        e.put("liveTradeCount", live);
        e.put("grossExposure", round2(gross));
        e.put("nettedExposure", round2(netted));
        e.put("collateralAfterHaircut", round2(coll));
        e.put("netExposure", round2(netExposure));
        e.put("creditLimit", round2(limit));
        e.put("limitUtilisationPct", round2(netExposure / limit * 100));
        e.put("limitBreached", netExposure > limit);
        return e;
    }

    private void exposure(HttpExchange ex, String cp) throws IOException {
        if (!COUNTERPARTIES.containsKey(cp)) { send(ex, 404, error("NOT_FOUND", "Counterparty " + cp + " not found")); return; }
        send(ex, 200, toJson(calcExposure(cp)));
    }

    // =====================================================================
    // Test support: wipe trades + collateral for one counterparty (or all)
    // =====================================================================
    private void reset(HttpExchange ex) throws IOException {
        String cp = queryParam(ex, "counterpartyId");
        trades.values().removeIf(t -> cp == null || cp.equals(t.get("counterpartyId")));
        collateral.values().removeIf(c -> cp == null || cp.equals(c.get("counterpartyId")));
        send(ex, 200, "{\"reset\":\"" + (cp == null ? "ALL" : cp) + "\"}");
    }

    // =====================================================================
    // Reference data JSON
    // =====================================================================
    private String fxJson() {
        StringBuilder sb = new StringBuilder("{\"baseCurrency\":\"USD\",\"asOfDate\":\"" + LocalDate.now() + "\",\"rates\":{");
        int i = 0;
        for (var e : FX_TO_USD.entrySet()) sb.append(i++ > 0 ? "," : "").append("\"").append(e.getKey()).append("\":").append(e.getValue());
        return sb.append("}}").toString();
    }

    private String counterpartiesJson() {
        StringBuilder sb = new StringBuilder("[");
        int i = 0;
        for (var e : COUNTERPARTIES.entrySet()) {
            sb.append(i++ > 0 ? "," : "").append("{\"counterpartyId\":\"").append(e.getKey())
              .append("\",\"name\":\"").append(e.getValue()[0])
              .append("\",\"rating\":\"").append(e.getValue()[1])
              .append("\",\"creditLimit\":").append(e.getValue()[2]).append(".00}");
        }
        return sb.append("]").toString();
    }

    // =====================================================================
    // Static UI
    // =====================================================================
    private void serveStatic(HttpExchange ex, String path) throws IOException {
        if (path.equals("/")) path = "/index.html";
        if (path.contains("..")) { send(ex, 404, "Not found"); return; }
        try (InputStream in = MockRiskServer.class.getResourceAsStream("/web" + path)) {
            if (in == null) { sendRaw(ex, 404, "text/plain", "Not found".getBytes()); return; }
            String type = path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "application/javascript" : "text/html";
            sendRaw(ex, 200, type + "; charset=utf-8", in.readAllBytes());
        }
    }

    // =====================================================================
    // Helpers: tiny JSON reader/writer for flat objects (keeps the mock dependency-free)
    // =====================================================================
    static Map<String, Object> parseJson(String json) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (json == null) return map;
        Matcher m = Pattern.compile("\"(\\w+)\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?|true|false|null)").matcher(json);
        while (m.find()) {
            String key = m.group(1), raw = m.group(2);
            if (m.group(3) != null) map.put(key, m.group(3));
            else if (raw.equals("true") || raw.equals("false")) map.put(key, Boolean.parseBoolean(raw));
            else if (raw.equals("null")) map.put(key, null);
            else map.put(key, Double.parseDouble(raw));
        }
        return map;
    }

    static String toJson(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        int i = 0;
        for (var e : map.entrySet()) {
            sb.append(i++ > 0 ? "," : "").append("\"").append(e.getKey()).append("\":");
            Object v = e.getValue();
            if (v == null) sb.append("null");
            else if (v instanceof Double d) sb.append(new java.math.BigDecimal(d).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
            else if (v instanceof Number || v instanceof Boolean) sb.append(v);
            else sb.append("\"").append(v.toString().replace("\"", "\\\"")).append("\"");
        }
        return sb.append("}").toString();
    }

    static String error(String code, String msg) {
        return "{\"error\":\"" + code + "\",\"message\":\"" + msg.replace("\"", "'") + "\"}";
    }

    static String str(Object o) { return o == null ? null : o.toString(); }

    static Double num(Object o) {
        if (o instanceof Double d) return d;
        if (o == null) return null;
        try { return Double.parseDouble(o.toString()); } catch (NumberFormatException e) { return null; }
    }

    static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    private static String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String queryParam(HttpExchange ex, String name) {
        String q = ex.getRequestURI().getQuery();
        if (q == null) return null;
        for (String p : q.split("&")) {
            String[] kv = p.split("=", 2);
            if (kv[0].equals(name) && kv.length == 2) return kv[1];
        }
        return null;
    }

    private static void send(HttpExchange ex, int status, String json) throws IOException {
        if (json == null) { ex.sendResponseHeaders(status, -1); ex.close(); return; }
        sendRaw(ex, status, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendRaw(HttpExchange ex, int status, String type, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
}
