package com.tj.risk.tests.ui;

import com.tj.risk.api.clients.RiskClient;
import com.tj.risk.api.pojo.CollateralRequest;
import com.tj.risk.api.pojo.ExposureResponse;
import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.base.BaseUiTest;
import com.tj.risk.config.ConfigReader;
import com.tj.risk.listeners.RetryAnalyzer;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Locale;
import java.util.Map;

/**
 * Like checking a risk portal against the calculation output:
 * set up data through the API, then confirm the screen shows exactly the backend figures.
 */
public class ExposureReconciliationUiTests extends BaseUiTest {

    private static final String CP = "CP004";              // Delta Energy Corp, limit 10,000,000 USD

    @BeforeMethod(alwaysRun = true)
    public void cleanCounterparty() {
        RiskClient.resetCounterparty(CP);
    }

    private static String money(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    private void assertScreenMatchesApi(Map<String, String> ui, ExposureResponse api) {
        Assert.assertEquals(ui.get("grossExposure"), money(api.getGrossExposure()), "gross");
        Assert.assertEquals(ui.get("nettedExposure"), money(api.getNettedExposure()), "netted");
        Assert.assertEquals(ui.get("collateralAfterHaircut"), money(api.getCollateralAfterHaircut()), "collateral");
        Assert.assertEquals(ui.get("netExposure"), money(api.getNetExposure()), "net");
        Assert.assertEquals(ui.get("creditLimit"), money(api.getCreditLimit()), "limit");
        Assert.assertEquals(ui.get("limitStatus"), api.isLimitBreached() ? "BREACHED" : "WITHIN LIMIT", "limit status");
    }

    @Test(groups = {"smoke", "regression"}, retryAnalyzer = RetryAnalyzer.class)
    public void exposureScreenMatchesBackend() {
        trades.bookAndGet(TradeRequest.validIrs(CP, 6_000_000));
        trades.bookAndGet(TradeRequest.builder().fxForward().counterparty(CP).notional(5_000_000).currency("EUR")
                .mtm(-1_000_000).tradeDate("2026-11-27").maturityDate("2027-11-27").build());
        collateral.postAndGet(new CollateralRequest(CP, "CORP_BOND", "USD", 2_000_000.0));

        ExposureResponse api = risk.exposureOf(CP);
        Map<String, String> ui = loginPage()
                .loginAs(ConfigReader.get("trader.username"), ConfigReader.get("trader.password"))
                .exposureFor(CP);

        assertScreenMatchesApi(ui, api);
        Assert.assertEquals(ui.get("limitStatus"), "WITHIN LIMIT");
    }

    @Test(groups = "regression", retryAnalyzer = RetryAnalyzer.class)
    public void limitBreachIsHighlightedOnScreen() {
        trades.bookAndGet(TradeRequest.validIrs(CP, 12_000_000));   // above the 10m limit

        ExposureResponse api = risk.exposureOf(CP);
        Map<String, String> ui = loginPage()
                .loginAs(ConfigReader.get("viewer.username"), ConfigReader.get("viewer.password"))
                .exposureFor(CP);

        assertScreenMatchesApi(ui, api);
        Assert.assertEquals(ui.get("limitStatus"), "BREACHED");
    }
}
