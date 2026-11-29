package com.tj.risk.ui.pages;

import com.tj.risk.api.pojo.TradeRequest;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DashboardPage extends BasePage {

    // ---- header ----
    private final By welcomeUser = By.id("welcomeUser");
    private final By userRole = By.id("userRole");
    private final By logoutBtn = By.id("logoutBtn");

    // ---- booking ----
    private final By tradeType = By.id("tradeType");
    private final By counterparty = By.id("counterpartyId");
    private final By notional = By.id("notional");
    private final By currency = By.id("currency");
    private final By mtm = By.id("mtm");
    private final By tradeDate = By.id("tradeDate");
    private final By maturityDate = By.id("maturityDate");
    private final By bookBtn = By.id("bookBtn");
    private final By bookMessage = By.id("bookMessage");

    // ---- blotter ----
    private final By blotterCounterparty = By.id("blotterCounterparty");
    private final By refreshBlotterBtn = By.id("refreshBlotterBtn");
    private final By blotterLoader = By.id("blotterLoader");

    // ---- exposure ----
    private final By exposureCounterparty = By.id("exposureCounterparty");
    private final By calcExposureBtn = By.id("calcExposureBtn");
    private final By exposureTable = By.id("exposureTable");

    public DashboardPage(WebDriver driver) { super(driver); }

    @Override
    public boolean isLoaded() {
        wait.until(ExpectedConditions.urlContains("dashboard"));
        return !textOf(welcomeUser).isEmpty();
    }

    public String loggedInUser() { return textOf(welcomeUser); }

    public String loggedInRole() { return textOf(userRole); }

    public LoginPage logout() {
        click(logoutBtn);
        return new LoginPage(driver);
    }

    /** Fills the booking form from the same POJO the API tests use, and returns the on-screen message. */
    public String bookTrade(TradeRequest t) {
        selectByText(tradeType, t.getTradeType());
        selectByValue(counterparty, t.getCounterpartyId());
        type(notional, t.getNotional());
        selectByText(currency, t.getCurrency());
        type(mtm, t.getMtm());
        setValueWithJs(tradeDate, t.getTradeDate());
        setValueWithJs(maturityDate, t.getMaturityDate());
        click(bookBtn);
        return textOf(bookMessage);
    }

    /** Returns one blotter row as column -> value, waiting until the trade is shown. */
    public Map<String, String> blotterRow(String counterpartyId, String tradeId) {
        selectByValue(blotterCounterparty, counterpartyId);
        click(refreshBlotterBtn);
        waitInvisible(blotterLoader);
        By row = By.cssSelector("#tradeTable tbody tr[data-trade-id='" + tradeId + "']");
        List<WebElement> cells = waitVisible(row).findElements(By.tagName("td"));
        String[] headers = {"tradeId", "tradeType", "counterpartyId", "notional", "currency", "mtm", "maturityDate", "status"};
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < headers.length; i++) values.put(headers[i], cells.get(i).getText().trim());
        return values;
    }

    /** Runs the exposure calculation on screen and returns the figures shown. */
    public Map<String, String> exposureFor(String counterpartyId) {
        selectByValue(exposureCounterparty, counterpartyId);
        click(calcExposureBtn);
        waitVisible(exposureTable);
        Map<String, String> values = new LinkedHashMap<>();
        for (String id : List.of("grossExposure", "nettedExposure", "collateralAfterHaircut", "netExposure", "creditLimit", "limitStatus"))
            values.put(id, textOf(By.id(id)));
        return values;
    }
}
