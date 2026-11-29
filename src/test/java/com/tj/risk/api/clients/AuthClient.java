package com.tj.risk.api.clients;

import com.tj.risk.api.Endpoints;
import com.tj.risk.api.pojo.AuthRequest;
import com.tj.risk.api.specs.SpecFactory;
import io.restassured.response.Response;

import static io.restassured.RestAssured.given;

public final class AuthClient {

    private AuthClient() { }

    public static Response requestToken(AuthRequest body) {
        return given().spec(SpecFactory.base()).body(body)
                .when().post(Endpoints.AUTH_TOKEN);
    }

    /** Logs in and returns the bearer token, failing fast if login does not work. */
    public static String getToken(String username, String password) {
        return requestToken(new AuthRequest(username, password))
                .then().statusCode(200)
                .extract().path("token");
    }
}
