package com.tj.risk.api;

/** All API paths in one place: if a path changes, fix it here only. */
public final class Endpoints {
    private Endpoints() { }

    public static final String HEALTH        = "/api/health";
    public static final String AUTH_TOKEN    = "/api/auth/token";
    public static final String COUNTERPARTIES= "/api/counterparties";
    public static final String FX_RATES      = "/api/marketdata/fx";
    public static final String TRADES        = "/api/trades";
    public static final String TRADE_BY_ID   = "/api/trades/{tradeId}";
    public static final String COLLATERAL    = "/api/collateral";
    public static final String EXPOSURE      = "/api/exposure/{counterpartyId}";
    public static final String RESET         = "/api/test/reset";
}
