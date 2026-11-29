package com.tj.risk.api.pojo;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class CollateralRequest {

    private String counterpartyId;
    private String assetType;
    private String currency;
    private Double marketValue;

    public CollateralRequest() { }

    public CollateralRequest(String counterpartyId, String assetType, String currency, Double marketValue) {
        this.counterpartyId = counterpartyId;
        this.assetType = assetType;
        this.currency = currency;
        this.marketValue = marketValue;
    }

    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Double getMarketValue() { return marketValue; }
    public void setMarketValue(Double marketValue) { this.marketValue = marketValue; }
}
