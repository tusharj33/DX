package com.tj.risk.tests.api;

import com.tj.risk.api.clients.RiskClient;
import com.tj.risk.api.pojo.CollateralRequest;
import com.tj.risk.api.pojo.ExposureResponse;
import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.base.BaseApiTest;
import com.tj.risk.utils.ExposureCalculator;
import com.tj.risk.utils.ExposureCalculator.Expected;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;

/**
 * Counterparty credit risk calculations: netting, FX conversion, collateral haircuts, limits.
 * Every number is checked against an independent oracle (ExposureCalculator) built from the rules.
 */
public class ExposureApiTests extends BaseApiTest {

    private static final String CP = "CP001";               // Alpha Capital Fund, limit 50,000,000 USD
    private static final double CP_LIMIT = 50_000_000;
    private static final double DELTA = 0.01;

    private final List<TradeRequest> liveTrades = new ArrayList<>();
    private final List<CollateralRequest> postedCollateral = new ArrayList<>();
    private Map<String, Double> fx;

    @BeforeMethod(alwaysRun = true)
    public void cleanCounterparty() {
        RiskClient.resetCounterparty(CP);                   // test independence
        liveTrades.clear();
        postedCollateral.clear();
        fx = risk.fxRates();                                // use the same market data as the system
    }

    // ---------- helpers ----------
    private String book(String type, String ccy, double mtm) {
        TradeRequest t = TradeRequest.builder().tradeType(type).counterparty(CP).notional(10_000_000)
                .currency(ccy).mtm(mtm).tradeDate("2026-11-27").maturityDate("2030-11-27").build();
        liveTrades.add(t);
        return trades.bookAndGet(t).getTradeId();
    }

    private void post(String assetType, String ccy, double marketValue) {
        CollateralRequest c = new CollateralRequest(CP, assetType, ccy, marketValue);
        postedCollateral.add(c);
        collateral.postAndGet(c);
    }

    private void assertMatchesOracle(ExposureResponse actual) {
        Expected e = ExposureCalculator.calculate(liveTrades, postedCollateral, fx, CP_LIMIT);
        Assert.assertEquals(actual.getGrossExposure(), e.gross(), DELTA, "gross exposure");
        Assert.assertEquals(actual.getNettedExposure(), e.netted(), DELTA, "netted exposure");
        Assert.assertEquals(actual.getCollateralAfterHaircut(), e.collateral(), DELTA, "collateral after haircut");
        Assert.assertEquals(actual.getNetExposure(), e.net(), DELTA, "net exposure");
        Assert.assertEquals(actual.isLimitBreached(), e.breached(), "limit breach flag");
        Assert.assertEquals(actual.getLiveTradeCount(), liveTrades.size(), "live trade count");
    }

    // ---------- tests ----------
    @Test(groups = {"smoke", "regression"}, description = "Netting across USD, EUR and GBP trades")
    public void nettingAcrossCurrencies() {
        book("IRS", "USD", 10_000_000);        // +10.00m USD
        book("FX_FORWARD", "EUR", -5_000_000); //  -5.40m USD at 1.08
        book("CDS", "GBP", 2_000_000);         //  +2.54m USD at 1.27

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertEquals(exp.getGrossExposure(), 12_540_000, DELTA, "gross = 10m + 2.54m");
        Assert.assertEquals(exp.getNettedExposure(), 7_140_000, DELTA, "netted = 10m - 5.4m + 2.54m");
        Assert.assertEquals(exp.getReportingCurrency(), "USD");
    }

    @Test(groups = {"smoke", "regression"}, description = "Government bond collateral reduces exposure after a 2% haircut")
    public void collateralReducesExposureAfterHaircut() {
        book("IRS", "USD", 10_000_000);
        book("FX_FORWARD", "EUR", -5_000_000);
        book("CDS", "GBP", 2_000_000);
        post("GOVT_BOND", "USD", 5_000_000);   // counts as 4.9m

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertEquals(exp.getNetExposure(), 2_240_000, DELTA, "7.14m - 4.9m");
    }

    @Test(groups = "regression", description = "If the bank owes the counterparty, exposure is zero, not negative")
    public void negativeNetMtmGivesZeroExposure() {
        book("IRS", "USD", -3_000_000);
        book("IRS", "USD", 1_000_000);

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertEquals(exp.getGrossExposure(), 1_000_000, DELTA);
        Assert.assertEquals(exp.getNettedExposure(), 0.0, DELTA);
    }

    @Test(groups = "regression", description = "Cancelled trades drop out of exposure")
    public void cancelledTradeIsExcluded() {
        book("IRS", "USD", 4_000_000);
        String toCancel = book("IRS", "USD", 6_000_000);

        trades.cancel(toCancel).then().statusCode(204);
        liveTrades.remove(1);

        assertMatchesOracle(risk.exposureOf(CP));
    }

    @Test(groups = {"smoke", "regression"}, description = "Exposure above the credit limit is flagged")
    public void creditLimitBreachIsFlagged() {
        book("IRS", "USD", 60_000_000);

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertTrue(exp.isLimitBreached(), "60m against a 50m limit must breach");
        Assert.assertEquals(exp.getLimitUtilisationPct(), 120.0, DELTA);
    }

    @Test(groups = "regression", description = "Collateral larger than exposure gives zero, not negative")
    public void overCollateralisedGivesZero() {
        book("IRS", "USD", 1_000_000);
        post("CASH", "USD", 2_000_000);

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertEquals(exp.getNetExposure(), 0.0, DELTA);
    }

    @Test(groups = "regression", description = "INR trade converted with the INR rate")
    public void inrTradeIsConvertedToUsd() {
        book("IRS", "INR", 100_000_000);       // 100m INR = 1.2m USD at 0.012

        ExposureResponse exp = risk.exposureOf(CP);

        assertMatchesOracle(exp);
        Assert.assertEquals(exp.getNettedExposure(), 1_200_000, DELTA);
    }

    @Test(groups = "regression", description = "Exposure response matches its JSON contract")
    public void exposureResponseMatchesSchema() {
        book("IRS", "USD", 500_000);
        risk.exposure(CP).then().statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/exposure-schema.json"));
    }

    @Test(groups = "regression")
    public void unknownCounterpartyReturns404() {
        risk.exposure("CP999").then().statusCode(404)
                .body("message", equalTo("Counterparty CP999 not found"));
    }
}
