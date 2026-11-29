package com.tj.risk.api.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CollateralResponse {

    private String collateralId;
    private String counterpartyId;
    private String assetType;
    private String currency;
    private double marketValue;
    private double haircutPct;
    private double valueAfterHaircut;

    public String getCollateralId() { return collateralId; }
    public void setCollateralId(String collateralId) { this.collateralId = collateralId; }
    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public double getMarketValue() { return marketValue; }
    public void setMarketValue(double marketValue) { this.marketValue = marketValue; }
    public double getHaircutPct() { return haircutPct; }
    public void setHaircutPct(double haircutPct) { this.haircutPct = haircutPct; }
    public double getValueAfterHaircut() { return valueAfterHaircut; }
    public void setValueAfterHaircut(double valueAfterHaircut) { this.valueAfterHaircut = valueAfterHaircut; }
}
