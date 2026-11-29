package com.tj.risk.listeners;

import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/** Retries a failed UI test once. Kept low on purpose so real flakiness is not hidden. */
public class RetryAnalyzer implements IRetryAnalyzer {

    private static final int MAX_RETRIES = 1;
    private int count = 0;

    @Override
    public boolean retry(ITestResult result) {
        if (count < MAX_RETRIES) {
            count++;
            System.out.println("[RETRY] " + result.getMethod().getMethodName() + " attempt " + (count + 1));
            return true;
        }
        return false;
    }
}
