package com.tj.risk.listeners;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.testng.IReporter;
import org.testng.ISuite;
import org.testng.ISuiteResult;
import org.testng.ITestContext;
import org.testng.ITestResult;
import org.testng.xml.XmlSuite;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Writes an Excel test report after the whole suite finishes:
 *   target/reports/RiskHub_TestReport_yyyyMMdd_HHmmss.xlsx
 *
 * Sheets: Summary (totals + per test block), Results (every test run, filterable), Failures.
 * Implements TestNG's IReporter interface, which is called once at the very end,
 * so it is safe with parallel runs.
 */
public class ExcelReporter implements IReporter {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void generateReport(List<XmlSuite> xmlSuites, List<ISuite> suites, String outputDirectory) {
        List<ITestResult> all = new ArrayList<>();
        Map<String, List<ITestResult>> byBlock = new LinkedHashMap<>();
        String suiteName = suites.isEmpty() ? "Suite" : suites.get(0).getName();

        for (ISuite suite : suites) {
            for (ISuiteResult sr : suite.getResults().values()) {
                ITestContext ctx = sr.getTestContext();
                List<ITestResult> block = new ArrayList<>();
                block.addAll(ctx.getPassedTests().getAllResults());
                block.addAll(ctx.getFailedTests().getAllResults());
                block.addAll(ctx.getSkippedTests().getAllResults());
                block.addAll(ctx.getFailedButWithinSuccessPercentageTests().getAllResults());
                byBlock.computeIfAbsent(ctx.getName(), k -> new ArrayList<>()).addAll(block);
                all.addAll(block);
            }
        }
        all.sort(Comparator.comparingLong(ITestResult::getStartMillis));

        try (Workbook wb = new XSSFWorkbook()) {
            Styles s = new Styles(wb);
            writeSummary(wb, s, suiteName, all, byBlock);
            writeResults(wb.createSheet("Results"), s, all);
            writeResults(wb.createSheet("Failures"), s,
                    all.stream().filter(r -> r.getStatus() == ITestResult.FAILURE).collect(Collectors.toList()));

            Path dir = Path.of("target", "reports");
            Files.createDirectories(dir);
            Path file = dir.resolve("RiskHub_TestReport_" + LocalDateTime.now().format(STAMP) + ".xlsx");
            try (FileOutputStream out = new FileOutputStream(file.toFile())) {
                wb.write(out);
            }
            System.out.println("[REPORT] Excel report: " + file.toAbsolutePath());
        } catch (Exception e) {
            System.out.println("[REPORT] Could not write Excel report: " + e.getMessage());
        }
    }

    // =====================================================================
    // Summary sheet
    // =====================================================================
    private void writeSummary(Workbook wb, Styles s, String suiteName, List<ITestResult> all,
                              Map<String, List<ITestResult>> byBlock) {
        Sheet sh = wb.createSheet("Summary");
        int r = 0;

        Row title = sh.createRow(r++);
        cell(title, 0, "RiskHub Test Execution Report", s.title);
        sh.addMergedRegion(new CellRangeAddress(0, 0, 0, 5));
        r++;

        long start = all.stream().mapToLong(ITestResult::getStartMillis).min().orElse(System.currentTimeMillis());
        long end = all.stream().mapToLong(ITestResult::getEndMillis).max().orElse(start);
        Counts total = Counts.of(all);

        String[][] info = {
                {"Suite", suiteName},
                {"Run started", fmt(start)},
                {"Run finished", fmt(end)},
                {"Duration (sec)", String.format(Locale.ROOT, "%.1f", (end - start) / 1000.0)},
                {"Browser", System.getProperty("browser", "from config.properties")},
        };
        for (String[] kv : info) {
            Row row = sh.createRow(r++);
            cell(row, 0, kv[0], s.label);
            cell(row, 1, kv[1], s.text);
        }
        r++;

        Row h = sh.createRow(r++);
        String[] headers = {"Test block", "Total", "Passed", "Failed", "Skipped", "Pass %"};
        for (int i = 0; i < headers.length; i++) cell(h, i, headers[i], s.header);

        for (var e : byBlock.entrySet()) countsRow(sh.createRow(r++), e.getKey(), Counts.of(e.getValue()), s, s.text);
        countsRow(sh.createRow(r++), "TOTAL", total, s, s.label);

        r++;
        Row status = sh.createRow(r);
        cell(status, 0, "Overall status", s.label);
        cell(status, 1, total.failed == 0 ? "PASS" : "FAIL", total.failed == 0 ? s.pass : s.fail);

        sh.setColumnWidth(0, 45 * 256);
        for (int i = 1; i <= 5; i++) sh.setColumnWidth(i, 14 * 256);
    }

    private void countsRow(Row row, String name, Counts c, Styles s, CellStyle nameStyle) {
        cell(row, 0, name, nameStyle);
        num(row, 1, c.total, s.number);
        num(row, 2, c.passed, s.number);
        num(row, 3, c.failed, s.number);
        num(row, 4, c.skipped, s.number);
        num(row, 5, c.total == 0 ? 0 : Math.round(c.passed * 1000.0 / c.total) / 10.0, s.number);
    }

    // =====================================================================
    // Results / Failures sheets
    // =====================================================================
    private void writeResults(Sheet sh, Styles s, List<ITestResult> results) {
        String[] headers = {"#", "Test block", "Class", "Test method", "Description", "Test data",
                "Groups", "Status", "Duration (ms)", "Start time", "Error message", "Screenshot"};
        Row h = sh.createRow(0);
        for (int i = 0; i < headers.length; i++) cell(h, i, headers[i], s.header);

        int r = 1;
        for (ITestResult res : results) {
            Row row = sh.createRow(r);
            num(row, 0, r, s.number);
            cell(row, 1, res.getTestContext().getName(), s.text);
            cell(row, 2, res.getTestClass().getRealClass().getSimpleName(), s.text);
            cell(row, 3, res.getMethod().getMethodName(), s.text);
            cell(row, 4, nvl(res.getMethod().getDescription()), s.wrap);
            cell(row, 5, params(res.getParameters()), s.wrap);
            cell(row, 6, String.join(", ", res.getMethod().getGroups()), s.text);

            String st = statusOf(res);
            cell(row, 7, st, st.equals("PASS") ? s.pass : st.equals("FAIL") ? s.fail : s.skip);

            num(row, 8, res.getEndMillis() - res.getStartMillis(), s.number);
            cell(row, 9, fmt(res.getStartMillis()), s.text);
            cell(row, 10, error(res.getThrowable()), s.wrap);
            Object shot = res.getAttribute("screenshot");
            cell(row, 11, shot == null ? "" : shot.toString(), s.text);
            r++;
        }

        int[] widths = {5, 30, 30, 36, 45, 40, 18, 10, 13, 20, 70, 45};
        for (int i = 0; i < widths.length; i++) sh.setColumnWidth(i, widths[i] * 256);
        sh.createFreezePane(0, 1);
        if (r > 1) sh.setAutoFilter(new CellRangeAddress(0, r - 1, 0, headers.length - 1));
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    private static String statusOf(ITestResult r) {
        if (r.wasRetried()) return "RETRIED";          // an attempt that was retried by RetryAnalyzer
        return switch (r.getStatus()) {
            case ITestResult.SUCCESS -> "PASS";
            case ITestResult.FAILURE -> "FAIL";
            case ITestResult.SKIP -> "SKIP";
            default -> "OTHER";
        };
    }

    private static String params(Object[] p) {
        if (p == null || p.length == 0) return "";
        String joined = Arrays.stream(p).map(String::valueOf).collect(Collectors.joining(" | "));
        return joined.length() > 300 ? joined.substring(0, 300) + "..." : joined;
    }

    private static String error(Throwable t) {
        if (t == null) return "";
        String msg = t.getClass().getSimpleName() + ": " + nvl(t.getMessage());
        return msg.length() > 1000 ? msg.substring(0, 1000) + "..." : msg;
    }

    private static String nvl(String s) { return s == null ? "" : s; }

    private static String fmt(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).format(TIME);
    }

    private static void cell(Row row, int col, String value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        c.setCellStyle(style);
    }

    private static void num(Row row, int col, double value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        c.setCellStyle(style);
    }

    /** Pass/fail/skip counts for a list of results. */
    private static final class Counts {
        int total, passed, failed, skipped;

        static Counts of(List<ITestResult> results) {
            Counts c = new Counts();
            for (ITestResult r : results) {
                if (r.wasRetried()) continue;               // count only the final attempt
                c.total++;
                switch (r.getStatus()) {
                    case ITestResult.SUCCESS -> c.passed++;
                    case ITestResult.FAILURE -> c.failed++;
                    default -> c.skipped++;
                }
            }
            return c;
        }
    }

    /** All cell styles in one place. */
    private static final class Styles {
        final CellStyle title, header, label, text, wrap, number, pass, fail, skip;

        Styles(Workbook wb) {
            Font bold = wb.createFont();
            bold.setBold(true);
            Font white = wb.createFont();
            white.setBold(true);
            white.setColor(IndexedColors.WHITE.getIndex());
            Font big = wb.createFont();
            big.setBold(true);
            big.setFontHeightInPoints((short) 16);

            title = wb.createCellStyle();
            title.setFont(big);

            header = filled(wb, IndexedColors.DARK_BLUE);
            header.setFont(white);
            header.setWrapText(true);

            label = bordered(wb);
            label.setFont(bold);
            text = bordered(wb);
            wrap = bordered(wb);
            wrap.setWrapText(true);
            number = bordered(wb);
            number.setAlignment(HorizontalAlignment.RIGHT);

            pass = filled(wb, IndexedColors.LIGHT_GREEN);
            pass.setFont(bold);
            fail = filled(wb, IndexedColors.ROSE);
            fail.setFont(bold);
            skip = filled(wb, IndexedColors.LIGHT_YELLOW);
            skip.setFont(bold);
        }

        private static CellStyle bordered(Workbook wb) {
            CellStyle st = wb.createCellStyle();
            st.setBorderBottom(BorderStyle.THIN);
            st.setBorderTop(BorderStyle.THIN);
            st.setBorderLeft(BorderStyle.THIN);
            st.setBorderRight(BorderStyle.THIN);
            st.setVerticalAlignment(VerticalAlignment.TOP);
            return st;
        }

        private static CellStyle filled(Workbook wb, IndexedColors color) {
            CellStyle st = bordered(wb);
            st.setFillForegroundColor(color.getIndex());
            st.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            return st;
        }
    }
}
