package com.tj.risk.ui.driver;

import com.tj.risk.config.ConfigReader;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;

/**
 * Factory pattern + ThreadLocal: creates the browser chosen in config and keeps
 * one WebDriver per thread, so parallel tests never share a browser.
 * Selenium Manager (Selenium 4.6+) downloads the right driver automatically.
 */
public final class DriverFactory {

    private static final ThreadLocal<WebDriver> DRIVER = new ThreadLocal<>();

    private DriverFactory() { }

    public static void initDriver() {
        boolean headless = ConfigReader.getBoolean("headless");
        WebDriver driver = switch (ConfigReader.get("browser").toLowerCase()) {
            case "firefox" -> {
                FirefoxOptions o = new FirefoxOptions();
                if (headless) o.addArguments("-headless");
                yield new FirefoxDriver(o);
            }
            case "edge" -> {
                EdgeOptions o = new EdgeOptions();
                if (headless) o.addArguments("--headless=new");
                yield new EdgeDriver(o);
            }
            default -> {
                ChromeOptions o = new ChromeOptions();
                if (headless) o.addArguments("--headless=new");
                o.addArguments("--window-size=1400,1000", "--no-sandbox");
                yield new ChromeDriver(o);
            }
        };
        DRIVER.set(driver);       // WebDriver driver = new ChromeDriver() -> runtime polymorphism
    }

    public static WebDriver getDriver() { return DRIVER.get(); }

    public static void quitDriver() {
        WebDriver driver = DRIVER.get();
        if (driver != null) {
            driver.quit();
            DRIVER.remove();      // avoid memory leaks between tests
        }
    }
}
