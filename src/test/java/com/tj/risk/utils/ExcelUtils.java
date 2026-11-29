package com.tj.risk.utils;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileInputStream;

/** Reads an Excel sheet into Object[][] for a TestNG DataProvider (header row skipped). */
public final class ExcelUtils {

    private ExcelUtils() { }

    public static Object[][] readSheet(String filePath, String sheetName) {
        try (FileInputStream fis = new FileInputStream(filePath);
             Workbook workbook = new XSSFWorkbook(fis)) {

            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) throw new IllegalArgumentException("Sheet not found: " + sheetName);

            int rows = sheet.getLastRowNum();                       // excludes header
            int cols = sheet.getRow(0).getLastCellNum();
            DataFormatter formatter = new DataFormatter();          // any cell type -> String
            Object[][] data = new Object[rows][cols];

            for (int i = 1; i <= rows; i++) {
                Row row = sheet.getRow(i);
                for (int j = 0; j < cols; j++) {
                    Cell cell = row == null ? null : row.getCell(j);
                    String value = cell == null ? "" : formatter.formatCellValue(cell).trim();
                    data[i - 1][j] = value;
                }
            }
            return data;
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Excel " + filePath + " / " + sheetName, e);
        }
    }

    /** Blank Excel cell -> null, so the field is left out of the JSON request. */
    public static String blankToNull(String s) { return (s == null || s.isBlank()) ? null : s; }

    public static Double toDouble(String s) { return blankToNull(s) == null ? null : Double.valueOf(s); }
}
