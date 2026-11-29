package com.tj.risk.base;

import com.tj.risk.api.clients.AuthClient;
import com.tj.risk.config.ConfigReader;
import com.tj.riskapp.MockRiskServer;
import io.restassured.RestAssured;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import java.io.IOException;

/**
 * Root of all tests (Inheritance). Runs ONCE per suite:
 * starts the RiskHub app if embedded mode is on, and logs in both users.
 */
public abstract class BaseTest {

    private static MockRiskServer server;
    protected static String traderToken;
    protected static String viewerToken;

    @BeforeSuite(alwaysRun = true)
    public void setUpEnvironment() throws IOException {
        if (ConfigReader.getBoolean("embedded.server")) {
            server = new MockRiskServer(ConfigReader.getInt("server.port"));
            server.start();
        }
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        traderToken = AuthClient.getToken(ConfigReader.get("trader.username"), ConfigReader.get("trader.password"));
        viewerToken = AuthClient.getToken(ConfigReader.get("viewer.username"), ConfigReader.get("viewer.password"));
    }

    @AfterSuite(alwaysRun = true)
    public void tearDownEnvironment() {
        if (server != null) server.stop();
    }
}
