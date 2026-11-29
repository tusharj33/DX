package com.tj.risk.api.clients;

import com.tj.risk.api.Endpoints;
import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.api.pojo.TradeResponse;
import com.tj.risk.api.specs.SpecFactory;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/**
 * Service object for the Trade API. Tests call business methods (book, cancel)
 * and never build HTTP calls themselves: the API equivalent of Page Object Model.
 */
public class TradeClient {

    private final String token;

    public TradeClient(String token) { this.token = token; }

    private RequestSpecification req() { return given().spec(SpecFactory.authenticated(token)); }

    public Response book(TradeRequest trade) {
        return req().body(trade).when().post(Endpoints.TRADES);
    }

    /** Books a trade and returns it as a POJO, asserting 201 on the way. */
    public TradeResponse bookAndGet(TradeRequest trade) {
        return book(trade).then().spec(SpecFactory.expect(201)).extract().as(TradeResponse.class);
    }

    public Response get(String tradeId) {
        return req().pathParam("tradeId", tradeId).when().get(Endpoints.TRADE_BY_ID);
    }

    public Response list(String counterpartyId) {
        return req().queryParam("counterpartyId", counterpartyId).when().get(Endpoints.TRADES);
    }

    public Response list(String counterpartyId, String status) {      // overloading
        return req().queryParam("counterpartyId", counterpartyId).queryParam("status", status)
                .when().get(Endpoints.TRADES);
    }

    public Response cancel(String tradeId) {
        return req().pathParam("tradeId", tradeId).when().delete(Endpoints.TRADE_BY_ID);
    }
}
