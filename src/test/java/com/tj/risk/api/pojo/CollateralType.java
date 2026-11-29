package com.tj.risk.api.pojo;

/**
 * Eligible collateral and the haircut the business has agreed for each (as in a CSA).
 * Used by tests as the independent source of expected haircuts.
 */
public enum CollateralType {
    CASH(0.00),
    GOVT_BOND(0.02),
    CORP_BOND(0.10),
    EQUITY(0.15);

    private final double haircut;

    CollateralType(double haircut) { this.haircut = haircut; }

    public double haircut() { return haircut; }
}
