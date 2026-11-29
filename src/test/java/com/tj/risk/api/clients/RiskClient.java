package com.tj.risk.api.clients;

import com.tj.risk.api.Endpoints;
import com.tj.risk.api.pojo.ExposureResponse;
import com.tj.risk.api.specs.SpecFactory;
import io.restassured.path.json.config.JsonPathConfig;
import io.restassured.response.Response;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Exposure, market data and test-data housekeeping. */
public class RiskClient {

    private final String token;

    public RiskClient(String token) { this.token = token; }

    public Response exposure(String counterpartyId) {
        return given().spec(SpecFactory.authenticated(token)).pathParam("counterpartyId", counterpartyId)
                .when().get(Endpoints.EXPOSURE);
    }

    public ExposureResponse exposureOf(String counterpartyId) {
        return exposure(counterpartyId).then().spec(SpecFactory.expect(200)).extract().as(ExposureResponse.class);
    }

    /** FX rates to USD, e.g. {USD=1.0, EUR=1.08, GBP=1.27, INR=0.012}. */
    public Map<String, Double> fxRates() {
        return given().spec(SpecFactory.authenticated(token)).when().get(Endpoints.FX_RATES)
                .then().statusCode(200)
                .extract().jsonPath(JsonPathConfig.jsonPathConfig().numberReturnType(JsonPathConfig.NumberReturnType.DOUBLE))
                .getMap("rates", String.class, Double.class);
    }

    /** Removes all trades and collateral of one counterparty, so each test starts clean. */
    public static void resetCounterparty(String counterpartyId) {
        given().spec(SpecFactory.base()).queryParam("counterpartyId", counterpartyId)
                .when().post(Endpoints.RESET)
                .then().statusCode(200);
    }
}
