package com.tj.risk.ui.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public class LoginPage extends BasePage {

    // Encapsulation: locators are private, tests only see business actions
    private final By username = By.id("username");
    private final By password = By.id("password");
    private final By loginBtn = By.id("loginBtn");
    private final By errorMsg = By.id("errorMsg");

    public LoginPage(WebDriver driver) { super(driver); }

    @Override
    public boolean isLoaded() { return waitVisible(loginBtn).isDisplayed(); }

    public DashboardPage loginAs(String user, String pwd) {
        submit(user, pwd);
        DashboardPage dashboard = new DashboardPage(driver);
        dashboard.isLoaded();
        return dashboard;            // page chaining: an action returns the next page
    }

    public String loginExpectingError(String user, String pwd) {
        submit(user, pwd);
        return textOf(errorMsg);
    }

    private void submit(String user, String pwd) {
        type(username, user);
        type(password, pwd);
        click(loginBtn);
    }
}
