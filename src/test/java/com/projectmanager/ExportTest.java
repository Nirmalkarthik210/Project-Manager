package com.projectmanager;

import com.projectmanager.report.ExcelReport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.nio.file.*;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ExportTest {
    @Test void wideReportRepeatsHeadings(@TempDir Path dir) throws Exception {
        var rows=new java.util.ArrayList<List<Object>>();
        for (int i=1;i<=96;i++) rows.add(List.of(LocalDate.of(2026,1,1),"Site","Labor","Supplier",
            "Invoice "+i,new BigDecimal("10.00"),new BigDecimal("2.00"),new BigDecimal("8.00"),"Partially paid"));
        var report=new ExcelReport("Outstanding","All projects",
            List.of("Date","Project","Category","Supplier","Invoice","Amount","Paid","Due","Status"),
            rows,new BigDecimal("768.00"),2);
        var file=dir.resolve("wide.pdf");
        com.projectmanager.report.PdfExport.save(report,file);
        var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(file));
        try {
            assertTrue(reader.getNumberOfPages()>1);
            var extractor=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
            var text=new StringBuilder();
            for (int page=1;page<=reader.getNumberOfPages();page++) {
                var size=reader.getPageSizeWithRotation(page);
                assertTrue(size.getWidth()>size.getHeight());
                String content=extractor.getTextFromPage(page);
                if (content.contains("Partially")) assertTrue(content.contains("Category"));
                assertTrue(content.contains("Page "+page));
                text.append(content);
            }
            assertTrue(text.toString().contains("Invoice 96"));
            assertTrue(text.toString().contains("768.00"));
        } finally { reader.close(); }
    }
    @Test void brandedOutputs(@TempDir Path dir) throws Exception {
        var logo=dir.resolve("logo.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(24,12,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",logo.toFile());
        var profile=new com.projectmanager.report.ReportProfile("Example Builders","Tax ID 456",logo,
            "USD","1,234.56","dd/MM/yyyy",java.time.LocalDateTime.of(2026,2,1,10,15));
        var day=LocalDate.of(2026,1,23);
        var total=new BigDecimal("1350.75");
        var report=new ExcelReport("Receipts","January",List.of("Date","Project","Amount"),
            List.of(List.of(day,"House",new BigDecimal("1230.25")),List.of(day,"Shop",new BigDecimal("120.50"))),total,2,profile);
        assertEquals(2,report.projectTotals().size());
        var excel=dir.resolve("branded.xlsx");
        report.save(excel);
        try (var book=new XSSFWorkbook(excel.toFile())) {
            var sheet=book.getSheetAt(0);
            assertEquals("Example Builders",sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Generated 01/02/2026 10:15",sheet.getRow(2).getCell(0).getStringCellValue());
            var footer=sheet.getRow(sheet.getLastRowNum()).getCell(2);
            assertEquals(total,new BigDecimal(footer.getRawValue()));
            assertTrue(footer.getCellStyle().getDataFormatString().contains("USD"));
            assertEquals(6,sheet.getPaneInformation().getHorizontalSplitPosition());
        }
        var pdf=dir.resolve("branded.pdf");
        com.projectmanager.report.PdfExport.save(report,pdf);
        var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(pdf));
        try {
            String text=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
            for (String expected:List.of("Example Builders","Tax ID 456","23/01/2026","House subtotal","USD 1,350.75","Grand total"))
                assertTrue(text.contains(expected),text);
        } finally { reader.close(); }
    }
    @Test void pdf(@TempDir Path dir) throws Exception {
        var file = dir.resolve("report.pdf");
        var value = new BigDecimal("55000.36");
        var report = new ExcelReport("Materials","All",List.of("Supplier","Amount"),
            List.of(List.of("ABC Traders",value)),value,2);
        com.projectmanager.report.PdfExport.save(report,file);
        var reader = new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(file));
        try {
            var text = new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("55000.36"));
            assertTrue(text.contains("ABC Traders"));
        } finally { reader.close(); }
    }
    @Test void readBack(@TempDir Path dir) throws Exception {
        var file = dir.resolve("report.xlsx");
        var value = new BigDecimal("55000.36");
        var date = LocalDate.of(2026,1,1);
        new ExcelReport("Materials","All",List.of("Supplier","Date","Amount"),
            List.of(List.of("=1+1",date,value)),value,2).save(file);
        try (var in = Files.newInputStream(file); var book = new XSSFWorkbook(in)) {
            var sheet = book.getSheetAt(0);
            assertEquals(CellType.STRING,sheet.getRow(3).getCell(0).getCellType());
            assertEquals(date,sheet.getRow(3).getCell(1).getLocalDateTimeCellValue().toLocalDate());
            assertEquals(CellType.NUMERIC,sheet.getRow(3).getCell(2).getCellType());
            assertEquals(value,new BigDecimal(sheet.getRow(4).getCell(2).getRawValue()));
        }
    }
}
