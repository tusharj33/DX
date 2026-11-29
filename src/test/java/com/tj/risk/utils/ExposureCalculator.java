package com.tj.risk.utils;

import com.tj.risk.api.pojo.CollateralRequest;
import com.tj.risk.api.pojo.CollateralType;
import com.tj.risk.api.pojo.TradeRequest;

import java.util.List;
import java.util.Map;

/**
 * Test oracle: calculates the EXPECTED exposure independently of the application,
 * from the business rules. Tests compare the system's numbers against this.
 *
 *   mtmUsd          = mtm x FX rate to USD
 *   gross exposure  = sum of positive mtmUsd            (no netting)
 *   netted exposure = max(sum of all mtmUsd, 0)         (ISDA netting set)
 *   collateral      = sum of marketValue x (1 - haircut) x FX rate
 *   net exposure    = max(netted - collateral, 0)
 *   breached        = net exposure > credit limit
 */
public final class ExposureCalculator {

    private ExposureCalculator() { }

    public static Expected calculate(List<TradeRequest> liveTrades, List<CollateralRequest> collateral,
                                     Map<String, Double> fxToUsd, double creditLimit) {
        double gross = 0, sum = 0, coll = 0;
        for (TradeRequest t : liveTrades) {
            double mtmUsd = t.getMtm() * fxToUsd.get(t.getCurrency());
            if (mtmUsd > 0) gross += mtmUsd;
            sum += mtmUsd;
        }
        for (CollateralRequest c : collateral) {
            double haircut = CollateralType.valueOf(c.getAssetType()).haircut();
            coll += c.getMarketValue() * (1 - haircut) * fxToUsd.get(c.getCurrency());
        }
        double netted = Math.max(sum, 0);
        double net = Math.max(netted - coll, 0);
        return new Expected(gross, netted, coll, net, net > creditLimit);
    }

    /** Immutable result holder (Java record). */
    public record Expected(double gross, double netted, double collateral, double net, boolean breached) { }
}
