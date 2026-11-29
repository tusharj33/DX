package com.tj.risk.tests.ui;

import com.tj.risk.api.clients.RiskClient;
import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.api.pojo.TradeResponse;
import com.tj.risk.base.BaseUiTest;
import com.tj.risk.config.ConfigReader;
import com.tj.risk.listeners.RetryAnalyzer;
import com.tj.risk.ui.pages.DashboardPage;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.equalTo;

/**
 * UI <-> API reconciliation: what the user does on screen must be what the backend stores,
 * and what the backend stores must be what the user sees.
 */
public class TradeBookingUiTests extends BaseUiTest {

    private static final String CP = "CP002";

    @BeforeMethod(alwaysRun = true)
    public void cleanCounterparty() {
        RiskClient.resetCounterparty(CP);
    }

    private DashboardPage loginAsTrader() {
        return loginPage().loginAs(ConfigReader.get("trader.username"), ConfigReader.get("trader.password"));
    }

    private static String money(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    @Test(groups = {"smoke", "regression"}, retryAnalyzer = RetryAnalyzer.class,
          description = "Trade booked on UI is saved correctly in the backend")
    public void uiBookedTradeIsStoredInBackend() {
        TradeRequest t = TradeRequest.builder().irs().counterparty(CP).notional(15_000_000).currency("USD")
                .mtm(750_000).tradeDate("2026-11-27").maturityDate("2031-11-27").build();

        String message = loginAsTrader().bookTrade(t);

        Matcher m = Pattern.compile("Trade (TRD-\\d+) booked").matcher(message);
        Assert.assertTrue(m.matches(), "Unexpected message: " + message);
        String tradeId = m.group(1);

        trades.get(tradeId).then().statusCode(200)
                .body("counterpartyId", equalTo(CP))
                .body("notional", equalTo(15_000_000.0))
                .body("mtm", equalTo(750_000.0))
                .body("bookedBy", equalTo("risk_user"));
    }

    @Test(groups = {"smoke", "regression"}, retryAnalyzer = RetryAnalyzer.class,
          description = "Trade booked through the API shows correctly on the blotter")
    public void apiBookedTradeAppearsOnBlotter() {
        TradeResponse booked = trades.bookAndGet(TradeRequest.builder().fxForward().counterparty(CP)
                .notional(8_000_000).currency("GBP").mtm(-125_000)
                .tradeDate("2026-11-27").maturityDate("2027-05-27").build());

        Map<String, String> row = loginAsTrader().blotterRow(CP, booked.getTradeId());

        Assert.assertEquals(row.get("tradeType"), "FX_FORWARD");
        Assert.assertEquals(row.get("notional"), money(booked.getNotional()));
        Assert.assertEquals(row.get("currency"), "GBP");
        Assert.assertEquals(row.get("mtm"), money(booked.getMtm()));
        Assert.assertEquals(row.get("maturityDate"), "2027-05-27");
        Assert.assertEquals(row.get("status"), "BOOKED");
    }

    @Test(groups = "regression", retryAnalyzer = RetryAnalyzer.class,
          description = "Business validation message is shown to the user")
    public void negativeNotionalShowsValidationError() {
        TradeRequest t = TradeRequest.validIrs(CP, 100_000);
        t.setNotional(-1_000_000.0);

        Assert.assertEquals(loginAsTrader().bookTrade(t), "notional must be greater than 0");
    }

    @Test(groups = "regression", retryAnalyzer = RetryAnalyzer.class,
          description = "Viewer role cannot book from the UI either")
    public void viewerCannotBookFromUi() {
        DashboardPage dashboard = loginPage().loginAs(ConfigReader.get("viewer.username"), ConfigReader.get("viewer.password"));

        Assert.assertEquals(dashboard.bookTrade(TradeRequest.validIrs(CP, 100_000)), "Role VIEWER cannot book trades");
    }
}
