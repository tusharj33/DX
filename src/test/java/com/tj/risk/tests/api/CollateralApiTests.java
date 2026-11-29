package com.tj.risk.tests.api;

import com.tj.risk.api.pojo.CollateralRequest;
import com.tj.risk.api.pojo.CollateralResponse;
import com.tj.risk.api.pojo.CollateralType;
import com.tj.risk.base.BaseApiTest;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.Arrays;

import static org.hamcrest.Matchers.equalTo;

/** Collateral haircuts as agreed in the CSA. */
public class CollateralApiTests extends BaseApiTest {

    private static final String CP = "CP003";
    private static final double MARKET_VALUE = 1_000_000;

    /** Data comes straight from the enum: add a new asset type there and it is tested automatically. */
    @DataProvider(name = "collateralTypes")
    public Object[][] collateralTypes() {
        return Arrays.stream(CollateralType.values()).map(t -> new Object[]{t}).toArray(Object[][]::new);
    }

    @Test(dataProvider = "collateralTypes", groups = {"smoke", "regression"})
    public void haircutIsAppliedPerAssetType(CollateralType type) {
        CollateralResponse posted = collateral.postAndGet(new CollateralRequest(CP, type.name(), "USD", MARKET_VALUE));

        Assert.assertEquals(posted.getHaircutPct(), type.haircut() * 100, 0.001, "haircut %");
        Assert.assertEquals(posted.getValueAfterHaircut(), MARKET_VALUE * (1 - type.haircut()), 0.01, "value after haircut");
        Assert.assertTrue(posted.getCollateralId().startsWith("COL-"));
    }

    @Test(groups = "regression")
    public void ineligibleAssetTypeIsRejected() {
        collateral.post(new CollateralRequest(CP, "CRYPTO", "USD", MARKET_VALUE))
                .then().statusCode(400)
                .body("message", equalTo("assetType must be one of [CASH, GOVT_BOND, CORP_BOND, EQUITY]"));
    }

    @Test(groups = "regression")
    public void zeroMarketValueIsRejected() {
        collateral.post(new CollateralRequest(CP, "CASH", "USD", 0.0))
                .then().statusCode(400)
                .body("message", equalTo("marketValue must be greater than 0"));
    }
}
