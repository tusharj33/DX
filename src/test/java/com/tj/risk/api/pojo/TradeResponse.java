package com.tj.risk.api.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Response of POST/GET trade. Deserialised from JSON with response.as(TradeResponse.class). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class TradeResponse {

    private String tradeId;
    private String tradeType;
    private String counterpartyId;
    private double notional;
    private String currency;
    private double mtm;
    private String tradeDate;
    private String maturityDate;
    private String status;
    private String bookedBy;

    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }
    public String getTradeType() { return tradeType; }
    public void setTradeType(String tradeType) { this.tradeType = tradeType; }
    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }
    public double getNotional() { return notional; }
    public void setNotional(double notional) { this.notional = notional; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public double getMtm() { return mtm; }
    public void setMtm(double mtm) { this.mtm = mtm; }
    public String getTradeDate() { return tradeDate; }
    public void setTradeDate(String tradeDate) { this.tradeDate = tradeDate; }
    public String getMaturityDate() { return maturityDate; }
    public void setMaturityDate(String maturityDate) { this.maturityDate = maturityDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBookedBy() { return bookedBy; }
    public void setBookedBy(String bookedBy) { this.bookedBy = bookedBy; }
}
