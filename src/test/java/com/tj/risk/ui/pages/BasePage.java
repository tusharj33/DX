package com.tj.risk.ui.pages;

import com.tj.risk.config.ConfigReader;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/**
 * Abstract parent of all pages (Abstraction + Inheritance).
 * Holds the reusable, wait-safe actions; each page must say how to tell it has loaded.
 */
public abstract class BasePage {

    protected final WebDriver driver;
    protected final WebDriverWait wait;

    protected BasePage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(ConfigReader.getInt("explicit.wait.seconds")));
    }

    /** Every page defines its own "am I ready?" check. */
    public abstract boolean isLoaded();

    protected WebElement waitVisible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected void click(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    protected void type(By locator, String text) {
        WebElement e = waitVisible(locator);
        e.clear();
        e.sendKeys(text);
    }

    protected void type(By locator, double number) {          // overloading
        type(locator, java.math.BigDecimal.valueOf(number).toPlainString());   // 1.5E7 -> "15000000"
    }

    protected String textOf(By locator) {
        return waitVisible(locator).getText().trim();
    }

    /** Dropdown options load asynchronously, so wait for the option before selecting it. */
    protected void selectByValue(By dropdown, String value) {
        wait.until(ExpectedConditions.presenceOfNestedElementLocatedBy(dropdown, By.cssSelector("option[value='" + value + "']")));
        new Select(driver.findElement(dropdown)).selectByValue(value);
    }

    protected void selectByText(By dropdown, String text) {
        new Select(waitVisible(dropdown)).selectByVisibleText(text);
    }

    /** HTML date inputs ignore typed text in some browsers/locales, so set the value with JavaScript. */
    protected void setValueWithJs(By locator, String value) {
        WebElement e = driver.findElement(locator);
        ((JavascriptExecutor) driver).executeScript("arguments[0].value = arguments[1];", e, value);
    }

    protected void waitInvisible(By locator) {
        wait.until(ExpectedConditions.invisibilityOfElementLocated(locator));
    }
}
