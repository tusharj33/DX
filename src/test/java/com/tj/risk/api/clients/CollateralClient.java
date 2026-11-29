package com.tj.risk.api.clients;

import com.tj.risk.api.Endpoints;
import com.tj.risk.api.pojo.CollateralRequest;
import com.tj.risk.api.pojo.CollateralResponse;
import com.tj.risk.api.specs.SpecFactory;
import io.restassured.response.Response;

import static io.restassured.RestAssured.given;

public class CollateralClient {

    private final String token;

    public CollateralClient(String token) { this.token = token; }

    public Response post(CollateralRequest body) {
        return given().spec(SpecFactory.authenticated(token)).body(body)
                .when().post(Endpoints.COLLATERAL);
    }

    public CollateralResponse postAndGet(CollateralRequest body) {
        return post(body).then().spec(SpecFactory.expect(201)).extract().as(CollateralResponse.class);
    }
}
