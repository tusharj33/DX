# RiskHub – OTC Derivatives Counterparty Risk Test Automation

A practice replica of a bank's **counterparty credit risk platform**, with a complete
**Selenium + Rest Assured + TestNG** framework around it.

- **RiskHub app** (`src/main`): a small mock system built with the JDK only. It has login with two roles, OTC trade booking and cancellation, collateral with haircuts, FX market data, and counterparty exposure with netting and credit limits, plus a web UI.
- **Test framework** (`src/test`): 50+ API and UI tests that check the business rules, the maths and UI-to-backend reconciliation.

> This is a personal learning project that imitates the *kind* of system used in investment banks.
> It contains no real bank code or data.

---

## 1. Quick start

Requirements: **Java 17+**, **Maven**, **Chrome** (Selenium Manager downloads the driver automatically).

```bash
# Run everything (the framework starts the RiskHub app itself)
mvn clean test

# Smoke tests only
mvn clean test -Dsuite=smoke-testng.xml

# See the browser / use another browser
mvn clean test -Dheadless=false
mvn clean test -Dbrowser=firefox

# Open the app manually: http://localhost:8085
mvn compile exec:java
```

Users: `risk_user / Passw0rd!` (TRADER: can book) and `viewer / View0nly!` (VIEWER: read only).

---

## 2. The business domain in 60 seconds

| Term | Meaning | Where in the app |
|---|---|---|
| OTC trade | Derivative agreed directly between the bank and a client (IRS, FX forward, FX option, CDS) | `POST /api/trades` |
| Counterparty | The client on the other side of the trade | `CP001`–`CP004` |
| MTM | Mark to market: today's value of the trade | `mtm` field |
| FX conversion | All exposure is reported in USD | `/api/marketdata/fx` |
| Gross exposure | Sum of positive MTMs only (no netting) | `grossExposure` |
| Netting | Positive and negative MTMs offset under an ISDA agreement | `nettedExposure = max(sum MTM, 0)` |
| Collateral & haircut | Assets posted by the client, counted at a discount (CASH 0%, GOVT_BOND 2%, CORP_BOND 10%, EQUITY 15%) | `/api/collateral` |
| Net exposure | What the bank could lose if the client defaulted now | `max(netted - collateral, 0)` |
| Credit limit | Maximum exposure the bank allows per counterparty | breach flag + `limitUtilisationPct` |

**Worked example (tested in `ExposureApiTests`)**
- Trades: +10m USD, -5m EUR (-5.4m USD), +2m GBP (+2.54m USD)
- Gross = 12.54m, netted = 7.14m
- Govt bond collateral of 5m counts as 4.9m after the 2% haircut
- **Net exposure = 2.24m USD**

---

## 3. Project structure

```
src/main/java/com/tj/riskapp/MockRiskServer.java   RiskHub mock app (API + UI server)
src/main/resources/web/                            UI pages (login, dashboard)

src/test/java/com/tj/risk/
  config/      ConfigReader            properties file + -D overrides
  base/        BaseTest                starts app, logs in users (once per suite)
               BaseApiTest             ready-made API clients
               BaseUiTest              ThreadLocal browser per test
  api/
    Endpoints                          all paths in one place
    specs/     SpecFactory             reusable request/response specs
    pojo/      TradeRequest (Builder), TradeResponse, CollateralRequest/Response,
               ExposureResponse, AuthRequest, CollateralType (enum)
    clients/   AuthClient, TradeClient, CollateralClient, RiskClient   (service objects)
  ui/
    driver/    DriverFactory           Factory + ThreadLocal
    pages/     BasePage (abstract), LoginPage, DashboardPage
  utils/       ExcelUtils              Excel -> DataProvider
               ExposureCalculator      independent expected-result oracle
  listeners/   TestListener            logging + screenshot on failure
               RetryAnalyzer           one retry for UI tests
  tests/api/   AuthApiTests, TradeBookingApiTests, TradeLifecycleApiTests,
               CollateralApiTests, ExposureApiTests
  tests/ui/    LoginUiTests, TradeBookingUiTests, ExposureReconciliationUiTests

src/test/resources/
  config.properties
  schemas/     trade, exposure, error JSON schemas (draft-04, as used by Rest Assured's validator)
  testdata/    TradeValidation.xlsx    14 booking scenarios
testng.xml, smoke-testng.xml
```

---

## 4. What is tested

**API**
- Authentication (401) vs authorisation (403): a viewer can read exposure but cannot book trades.
- Trade booking rules from Excel: valid trades for all 4 products, plus missing or unknown counterparty, invalid product or currency, zero or negative notional, missing MTM, and bad dates.
- Trade lifecycle by API chaining: book → read → appears in blotter → cancel → cancel again (409).
- Collateral haircuts for each asset type, driven directly from the enum.
- Exposure maths against an independent oracle: netting across currencies, collateral, negative MTM giving zero exposure, cancelled trades excluded, INR conversion, limit breach.
- JSON schema contracts for trade, exposure and error responses, and a response-time SLA on every successful call.

**UI**
- Login, roles and logout.
- A trade booked on screen is stored correctly in the backend (UI → API).
- A trade booked by API appears correctly on the blotter (API → UI).
- The exposure screen shows exactly the backend figures, including **BREACHED** status (reconciliation).
- Validation and permission messages are shown to the user.

---

## 5. OOPs and design patterns used (for interviews)

| Concept | Where |
|---|---|
| **Encapsulation** | Private locators in page classes, private POJO fields with getters and setters |
| **Inheritance** | `BaseTest → BaseApiTest → BaseUiTest → test classes`; `BasePage → LoginPage, DashboardPage` |
| **Abstraction** | Abstract `BasePage` with abstract `isLoaded()`; `WebDriver` interface |
| **Polymorphism** | `WebDriver driver = new ChromeDriver()` (runtime); overloaded `type(By, String)` / `type(By, double)` and `TradeClient.list(...)` (compile time); overridden listener methods |
| **Interfaces** | `ITestListener`, `IRetryAnalyzer` implemented |
| **Builder** | `TradeRequest.builder()...build()` |
| **Factory** | `DriverFactory`, `SpecFactory` |
| **Service object** | API clients: the Page Object Model idea applied to APIs |
| **Test oracle** | `ExposureCalculator` computes expected values from the business rules |
| **ThreadLocal** | Safe parallel UI runs (`parallel="classes"`) |
| **Static / final** | `ConfigReader` static block, `Endpoints` constants, utility classes |

---

## 6. How to explain it in 2 minutes

> "To keep my automation skills sharp, I built a replica of a counterparty credit risk system like
> the one I support at work. It books OTC trades, takes collateral with haircuts, converts to USD
> and calculates netted exposure against credit limits.
>
> The framework is Java, TestNG, Rest Assured and Selenium. On the API side I use service-object
> clients, POJOs with a builder, reusable specs and JSON schema validation. Booking rules are
> data-driven from Excel. The key design choice is a **test oracle**: an independent calculator
> that works out expected exposure from the business rules, so I'm testing the maths, not just
> status codes.
>
> On the UI side I use Page Object Model with an abstract BasePage, explicit waits and a
> ThreadLocal driver for parallel runs. The most valuable tests are **reconciliation tests**: data
> set up by API must show identically on the screen, which is exactly how we validate a risk
> portal against calculation output in real projects."

---

## 7. Next steps (ideas to extend)

- Jenkinsfile with parameters for browser and suite, plus published reports
- Extent or Allure reporting
- Docker + Selenium Grid for cross-browser runs
- PFE: simulate future MTM paths and test a percentile
- Batch-file testing: export trades as a feed with header/trailer and validate record counts
