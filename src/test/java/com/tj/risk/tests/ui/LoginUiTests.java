package com.tj.risk.tests.ui;

import com.tj.risk.base.BaseUiTest;
import com.tj.risk.config.ConfigReader;
import com.tj.risk.listeners.RetryAnalyzer;
import com.tj.risk.ui.pages.DashboardPage;
import com.tj.risk.ui.pages.LoginPage;
import org.testng.Assert;
import org.testng.annotations.Test;

public class LoginUiTests extends BaseUiTest {

    @Test(groups = {"smoke", "regression"}, retryAnalyzer = RetryAnalyzer.class)
    public void traderCanLogIn() {
        DashboardPage dashboard = loginPage().loginAs(ConfigReader.get("trader.username"), ConfigReader.get("trader.password"));
        Assert.assertEquals(dashboard.loggedInUser(), "risk_user");
        Assert.assertEquals(dashboard.loggedInRole(), "TRADER");
    }

    @Test(groups = "regression", retryAnalyzer = RetryAnalyzer.class)
    public void viewerLogsInWithViewerRole() {
        DashboardPage dashboard = loginPage().loginAs(ConfigReader.get("viewer.username"), ConfigReader.get("viewer.password"));
        Assert.assertEquals(dashboard.loggedInRole(), "VIEWER");
    }

    @Test(groups = {"smoke", "regression"}, retryAnalyzer = RetryAnalyzer.class)
    public void wrongPasswordShowsError() {
        String error = loginPage().loginExpectingError("risk_user", "wrong");
        Assert.assertEquals(error, "Invalid credentials");
    }

    @Test(groups = "regression", retryAnalyzer = RetryAnalyzer.class)
    public void logoutReturnsToLoginPage() {
        LoginPage login = loginPage()
                .loginAs(ConfigReader.get("trader.username"), ConfigReader.get("trader.password"))
                .logout();
        Assert.assertTrue(login.isLoaded(), "login page should be shown after logout");
    }
}
