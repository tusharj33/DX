package com.tj.risk.api.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Counterparty exposure in USD, as returned by GET /api/exposure/{counterpartyId}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExposureResponse {

    private String counterpartyId;
    private String counterpartyName;
    private String reportingCurrency;
    private int liveTradeCount;
    private double grossExposure;
    private double nettedExposure;
    private double collateralAfterHaircut;
    private double netExposure;
    private double creditLimit;
    private double limitUtilisationPct;
    private boolean limitBreached;

    public String getCounterpartyId() { return counterpartyId; }
    public void setCounterpartyId(String counterpartyId) { this.counterpartyId = counterpartyId; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getReportingCurrency() { return reportingCurrency; }
    public void setReportingCurrency(String reportingCurrency) { this.reportingCurrency = reportingCurrency; }
    public int getLiveTradeCount() { return liveTradeCount; }
    public void setLiveTradeCount(int liveTradeCount) { this.liveTradeCount = liveTradeCount; }
    public double getGrossExposure() { return grossExposure; }
    public void setGrossExposure(double grossExposure) { this.grossExposure = grossExposure; }
    public double getNettedExposure() { return nettedExposure; }
    public void setNettedExposure(double nettedExposure) { this.nettedExposure = nettedExposure; }
    public double getCollateralAfterHaircut() { return collateralAfterHaircut; }
    public void setCollateralAfterHaircut(double collateralAfterHaircut) { this.collateralAfterHaircut = collateralAfterHaircut; }
    public double getNetExposure() { return netExposure; }
    public void setNetExposure(double netExposure) { this.netExposure = netExposure; }
    public double getCreditLimit() { return creditLimit; }
    public void setCreditLimit(double creditLimit) { this.creditLimit = creditLimit; }
    public double getLimitUtilisationPct() { return limitUtilisationPct; }
    public void setLimitUtilisationPct(double limitUtilisationPct) { this.limitUtilisationPct = limitUtilisationPct; }
    public boolean isLimitBreached() { return limitBreached; }
    public void setLimitBreached(boolean limitBreached) { this.limitBreached = limitBreached; }
}
