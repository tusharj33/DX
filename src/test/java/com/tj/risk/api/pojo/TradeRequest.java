package com.tj.risk.api.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Request payload for booking an OTC trade.
 * Encapsulation: private fields with getters/setters.
 * Builder pattern: readable test data, e.g. TradeRequest.builder().irs().counterparty("CP001").mtm(250000).build()
 * NON_NULL: fields left null are not sent at all, which lets negative tests check "x is required".
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TradeRequest {

    private String tradeType;
    private String counterpartyId;
    private Double notional;
    private String currency;
    private Double mtm;
    private String tradeDate;
    private String maturityDate;

    public TradeRequest() { }

    public static Builder builder() { return new Builder(); }

    /** A valid 5-year USD interest rate swap: a sensible default to change one field at a time. */
    public static TradeRequest validIrs(String counterpartyId, double mtm) {
        return builder().tradeType("IRS").counterparty(counterpartyId).notional(10_000_000).currency("USD")
                .mtm(mtm).tradeDate("2026-11-27").maturityDate("2031-11-27").build();
    }

    // ----- getters / setters -----
    public String getTradeType() { return tradeType; }
    public void setTradeType(String tradeType) { this.tradeType = tradeType; }
    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }
    public Double getNotional() { return notional; }
    public void setNotional(Double notional) { this.notional = notional; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Double getMtm() { return mtm; }
    public void setMtm(Double mtm) { this.mtm = mtm; }
    public String getTradeDate() { return tradeDate; }
    public void setTradeDate(String tradeDate) { this.tradeDate = tradeDate; }
    public String getMaturityDate() { return maturityDate; }
    public void setMaturityDate(String maturityDate) { this.maturityDate = maturityDate; }

    @Override
    public String toString() {
        return tradeType + " " + counterpartyId + " " + currency + " notional=" + notional + " mtm=" + mtm;
    }

    // ----- Builder -----
    public static class Builder {
        private final TradeRequest t = new TradeRequest();

        public Builder tradeType(String v)    { t.tradeType = v; return this; }
        public Builder irs()                  { return tradeType("IRS"); }
        public Builder fxForward()            { return tradeType("FX_FORWARD"); }
        public Builder counterparty(String v) { t.counterpartyId = v; return this; }
        public Builder notional(Double v)     { t.notional = v; return this; }
        public Builder notional(double v)     { t.notional = v; return this; }
        public Builder currency(String v)     { t.currency = v; return this; }
        public Builder mtm(Double v)          { t.mtm = v; return this; }
        public Builder mtm(double v)          { t.mtm = v; return this; }
        public Builder tradeDate(String v)    { t.tradeDate = v; return this; }
        public Builder maturityDate(String v) { t.maturityDate = v; return this; }
        public TradeRequest build()           { return t; }
    }
}
