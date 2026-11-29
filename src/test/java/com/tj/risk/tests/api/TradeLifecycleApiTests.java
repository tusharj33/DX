package com.tj.risk.tests.api;

import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.base.BaseApiTest;
import org.testng.annotations.Test;

import static org.hamcrest.Matchers.*;

/**
 * End-to-end trade lifecycle with API chaining:
 * book -> read back -> appears in blotter -> cancel -> cancel again (409).
 * dependsOnMethods skips later steps if an earlier one fails, instead of showing misleading failures.
 */
public class TradeLifecycleApiTests extends BaseApiTest {

    private static final String CP = "CP003";
    private String tradeId;

    @Test(priority = 1, groups = {"smoke", "regression"})
    public void bookTrade() {
        tradeId = trades.book(TradeRequest.validIrs(CP, 875_000))
                .then().statusCode(201)
                .extract().path("tradeId");               // chain: keep the id for the next calls
    }

    @Test(priority = 2, dependsOnMethods = "bookTrade", groups = "regression")
    public void readBackTradeById() {
        trades.get(tradeId)
                .then().statusCode(200)
                .body("tradeId", equalTo(tradeId))
                .body("status", equalTo("BOOKED"))
                .body("mtm", equalTo(875000.0));
    }

    @Test(priority = 3, dependsOnMethods = "bookTrade", groups = "regression")
    public void tradeAppearsInCounterpartyBlotter() {
        trades.list(CP, "BOOKED")
                .then().statusCode(200)
                .body("trades.tradeId", hasItem(tradeId))
                .body("trades.counterpartyId", everyItem(equalTo(CP)))
                .body("trades.status", everyItem(equalTo("BOOKED")));
    }

    @Test(priority = 4, dependsOnMethods = "readBackTradeById", groups = "regression")
    public void cancelTrade() {
        trades.cancel(tradeId).then().statusCode(204);
        trades.get(tradeId).then().statusCode(200).body("status", equalTo("CANCELLED"));
    }

    @Test(priority = 5, dependsOnMethods = "cancelTrade", groups = "regression")
    public void cancellingTwiceIsAConflict() {
        trades.cancel(tradeId)
                .then().statusCode(409)
                .body("message", equalTo("Trade " + tradeId + " is already cancelled"));
    }

    @Test(groups = "regression")
    public void unknownTradeReturns404() {
        trades.get("TRD-999999").then().statusCode(404).body("error", equalTo("NOT_FOUND"));
    }
}
