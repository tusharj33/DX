package com.tj.risk.base;

import com.tj.risk.config.ConfigReader;
import com.tj.risk.ui.driver.DriverFactory;
import com.tj.risk.ui.pages.LoginPage;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

/** One fresh browser per test method; ThreadLocal keeps parallel tests apart. */
public abstract class BaseUiTest extends BaseApiTest {

    @BeforeMethod(alwaysRun = true)
    public void openBrowser() {
        DriverFactory.initDriver();
        driver().get(ConfigReader.get("base.url"));
    }

    @AfterMethod(alwaysRun = true)
    public void closeBrowser() {
        DriverFactory.quitDriver();
    }

    protected WebDriver driver() { return DriverFactory.getDriver(); }

    protected LoginPage loginPage() { return new LoginPage(driver()); }
}
