package com.tj.risk.tests.api;

import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.api.pojo.TradeResponse;
import com.tj.risk.base.BaseApiTest;
import com.tj.risk.config.ConfigReader;
import com.tj.risk.utils.ExcelUtils;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static com.tj.risk.utils.ExcelUtils.blankToNull;
import static com.tj.risk.utils.ExcelUtils.toDouble;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.*;

/** Trade capture: positive and negative booking rules, driven from Excel. */
public class TradeBookingApiTests extends BaseApiTest {

    @DataProvider(name = "tradeValidation")
    public Object[][] tradeValidation() {
        return ExcelUtils.readSheet(ConfigReader.get("testdata.excel"), "TradeValidation");
    }

    @Test(dataProvider = "tradeValidation", groups = "regression",
          description = "Each Excel row = one booking scenario with expected status and message")
    public void tradeBookingRules(String scenario, String tradeType, String counterpartyId, String notional,
                                  String currency, String mtm, String tradeDate, String maturityDate,
                                  String expectedStatus, String expectedMessage) {
        TradeRequest request = TradeRequest.builder()
                .tradeType(blankToNull(tradeType))
                .counterparty(blankToNull(counterpartyId))
                .notional(toDouble(notional))
                .currency(blankToNull(currency))
                .mtm(toDouble(mtm))
                .tradeDate(blankToNull(tradeDate))
                .maturityDate(blankToNull(maturityDate))
                .build();

        Response response = trades.book(request);
        int expected = Integer.parseInt(expectedStatus);
        response.then().statusCode(expected);

        if (expected == 201) {
            response.then()
                    .body(matchesJsonSchemaInClasspath("schemas/trade-schema.json"))
                    .body("tradeId", startsWith("TRD-"))
                    .body("status", equalTo("BOOKED"));
        } else {
            response.then()
                    .body(matchesJsonSchemaInClasspath("schemas/error-schema.json"))
                    .body("error", equalTo("VALIDATION_ERROR"))
                    .body("message", equalTo(expectedMessage));
        }
    }

    @Test(groups = {"smoke", "regression"}, description = "Booked trade echoes every field of the request (POJO round trip)")
    public void bookedTradeMatchesRequest() {
        TradeRequest request = TradeRequest.builder().fxForward().counterparty("CP003")
                .notional(25_000_000).currency("EUR").mtm(-420_000)
                .tradeDate("2026-11-27").maturityDate("2027-11-27").build();

        TradeResponse booked = trades.bookAndGet(request);      // serialise request, deserialise response

        Assert.assertTrue(booked.getTradeId().matches("TRD-\\d{6}"), "tradeId format");
        Assert.assertEquals(booked.getTradeType(), request.getTradeType());
        Assert.assertEquals(booked.getCounterpartyId(), request.getCounterpartyId());
        Assert.assertEquals(booked.getNotional(), request.getNotional(), 0.001);
        Assert.assertEquals(booked.getCurrency(), request.getCurrency());
        Assert.assertEquals(booked.getMtm(), request.getMtm(), 0.001);
        Assert.assertEquals(booked.getMaturityDate(), request.getMaturityDate());
        Assert.assertEquals(booked.getStatus(), "BOOKED");
        Assert.assertEquals(booked.getBookedBy(), ConfigReader.get("trader.username"), "audit: who booked it");
    }
}
