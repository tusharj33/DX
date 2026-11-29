package com.tj.risk.base;

import com.tj.risk.api.clients.CollateralClient;
import com.tj.risk.api.clients.RiskClient;
import com.tj.risk.api.clients.TradeClient;
import org.testng.annotations.BeforeClass;

/** Gives every API test ready-made clients logged in as the TRADER. */
public abstract class BaseApiTest extends BaseTest {

    protected TradeClient trades;
    protected CollateralClient collateral;
    protected RiskClient risk;

    @BeforeClass(alwaysRun = true)
    public void initClients() {
        trades = new TradeClient(traderToken);
        collateral = new CollateralClient(traderToken);
        risk = new RiskClient(traderToken);
    }
}
