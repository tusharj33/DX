package com.tj.risk.listeners;

import com.tj.risk.ui.driver.DriverFactory;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ITestListener;
import org.testng.ITestResult;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Implements TestNG's ITestListener interface: logs results and screenshots UI failures. */
public class TestListener implements ITestListener {

    @Override
    public void onTestStart(ITestResult result) {
        System.out.println("[START] " + name(result));
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        System.out.println("[PASS]  " + name(result));
    }

    @Override
    public void onTestFailure(ITestResult result) {
        System.out.println("[FAIL]  " + name(result) + " -> " + result.getThrowable());
        WebDriver driver = DriverFactory.getDriver();
        if (driver == null) return;                       // API test: no browser
        try {
            File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path dest = Path.of("target", "screenshots", result.getMethod().getMethodName() + "_" + stamp + ".png");
            Files.createDirectories(dest.getParent());
            Files.copy(src.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("        screenshot: " + dest);
        } catch (Exception e) {
            System.out.println("        could not take screenshot: " + e.getMessage());
        }
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        System.out.println("[SKIP]  " + name(result));
    }

    private String name(ITestResult r) {
        return r.getTestClass().getRealClass().getSimpleName() + "." + r.getMethod().getMethodName();
    }
}
