package com.tj.risk.tests.api;

import com.tj.risk.api.Endpoints;
import com.tj.risk.api.clients.AuthClient;
import com.tj.risk.api.clients.RiskClient;
import com.tj.risk.api.clients.TradeClient;
import com.tj.risk.api.pojo.AuthRequest;
import com.tj.risk.api.pojo.TradeRequest;
import com.tj.risk.api.specs.SpecFactory;
import com.tj.risk.base.BaseApiTest;
import com.tj.risk.config.ConfigReader;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/** Authentication (who are you?) vs authorisation (what may you do?). */
public class AuthApiTests extends BaseApiTest {

    @Test(groups = {"smoke", "regression"}, description = "Valid trader login returns a bearer token")
    public void traderLoginReturnsToken() {
        AuthClient.requestToken(new AuthRequest(ConfigReader.get("trader.username"), ConfigReader.get("trader.password")))
                .then().spec(SpecFactory.expect(200))
                .body("token", not(emptyOrNullString()))
                .body("tokenType", equalTo("Bearer"))
                .body("role", equalTo("TRADER"))
                .body("expiresIn", greaterThan(0));
    }

    @Test(groups = "regression", description = "Wrong password -> 401")
    public void wrongPasswordIsRejected() {
        AuthClient.requestToken(new AuthRequest("risk_user", "wrong"))
                .then().statusCode(401)
                .body("error", equalTo("UNAUTHORIZED"))
                .body("message", equalTo("Invalid credentials"));
    }

    @Test(groups = "regression", description = "Missing password -> 400")
    public void missingPasswordIsBadRequest() {
        AuthClient.requestToken(new AuthRequest("risk_user", null))
                .then().statusCode(400)
                .body("message", equalTo("username and password are required"));
    }

    @Test(groups = {"smoke", "regression"}, description = "No token -> 401")
    public void callWithoutTokenIsUnauthorised() {
        given().spec(SpecFactory.base())
                .when().get(Endpoints.COUNTERPARTIES)
                .then().statusCode(401)
                .body("error", equalTo("UNAUTHORIZED"));
    }

    @Test(groups = "regression", description = "Fake token -> 401")
    public void invalidTokenIsUnauthorised() {
        new RiskClient("not-a-real-token").exposure("CP003")
                .then().statusCode(401);
    }

    @Test(groups = {"smoke", "regression"}, description = "Viewer is authenticated but not authorised to book -> 403")
    public void viewerCannotBookTrades() {
        new TradeClient(viewerToken).book(TradeRequest.validIrs("CP003", 100_000))
                .then().statusCode(403)
                .body("error", equalTo("FORBIDDEN"))
                .body("message", equalTo("Role VIEWER cannot book trades"));
    }

    @Test(groups = "regression", description = "Viewer can still read exposure -> 200")
    public void viewerCanReadExposure() {
        new RiskClient(viewerToken).exposure("CP003")
                .then().statusCode(200)
                .body("counterpartyId", equalTo("CP003"));
    }
}
