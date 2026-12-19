package com.projectmanager;

import com.projectmanager.report.*;
import com.projectmanager.report.FinancialReports.Type;
import com.projectmanager.repository.Ledger;
import com.projectmanager.service.FinancialCalculationService;
import com.projectmanager.service.FinancialCalculationService.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static com.projectmanager.FinanceTest.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportsTest {
    @Test void filteredExportParity(@TempDir Path dir) throws Exception {
        var profile=new ReportProfile("Sample Builders","Demo ledger",null,"₹","1,234.56","dd/MM/yyyy",
            java.time.LocalDateTime.of(2026,2,1,10,15));
        for (Type type:Type.values()) {
            if (type==Type.MATERIAL) continue; // covered by largeSupplierSummary
            var result=build(type,jan);
            var export=new ExcelReport(type.title,"House | 01/01/2026 - 01/02/2026",
                result.columns(),result.rows(),result.total(),2,profile);
            var xlsx=dir.resolve(type.name()+".xlsx");
            var pdf=dir.resolve(type.name()+".pdf");
            export.save(xlsx);
            PdfExport.save(export,pdf);
            try (var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(xlsx.toFile())) {
                var sheet=book.getSheetAt(0);
                var last=sheet.getRow(sheet.getLastRowNum());
                for (var sum:result.totals().entrySet()) {
                    var cell=last.getCell(result.columns().indexOf(sum.getKey()));
                    assertEquals(0,sum.getValue().compareTo(new java.math.BigDecimal(cell.getRawValue())),type.title);
                    assertTrue(cell.getCellStyle().getDataFormatString().contains("₹"));
                }
            }
            var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(pdf));
            try {
                var extractor=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
                var text=new StringBuilder();
                for (int i=1;i<=reader.getNumberOfPages();i++) text.append(extractor.getTextFromPage(i));
                var footer=text.substring(text.lastIndexOf("Grand total")).replaceAll("\\s+"," ");
                for (var sum:result.totals().entrySet())
                    assertTrue(footer.contains(sum.getKey()+" "+profile.money(sum.getValue(),2)),type.title+" "+footer);
            } finally { reader.close(); }
        }
    }

    @Test void largeSupplierSummary(@TempDir Path dir) throws Exception {
        var calc=new FinancialCalculationService(2);
        var purchases=new ArrayList<Purchase>();
        var activity=new ArrayList<Entry>();
        for (int i=0;i<20000;i++) {
            String supplier="Supplier-"+(1000+i%200);
            boolean bulk=i/200%2==0;
            var item=new Item("Cement",n(bulk?3:1),"Bags",n(bulk?300:400));
            purchases.add(new Purchase(1,jan,supplier,"INV-"+i,item,i+1));
            activity.add(new Entry(i+1,1,jan,Kind.EXPENSE,"Materials",supplier,"","",calc.line(item)));
            activity.add(new Entry(i+1,1,feb,Kind.PAYMENT,"Cash",supplier,"","",n(100)));
        }
        var snapshot=new Ledger.Snapshot(projects,activity,purchases,List.of(),List.of(),List.of(),List.of());
        long start=System.nanoTime();
        var outstanding=new FinancialReports(calc).build(Type.OUTSTANDING,snapshot,projects,new Period(jan,feb),"");
        check("11000000",outstanding.total());
        long groupedAt=System.nanoTime();
        var groups=calc.group(purchases);
        long end=System.nanoTime();
        System.out.printf("40k entries outstanding: %d ms, 20k purchases grouped: %d ms%n",
            (groupedAt-start)/1000000,(end-groupedAt)/1000000);
        assertEquals(200,groups.size());
        var rows=new ArrayList<List<Object>>();
        groups.forEach((key,value)->{
            check("325",value.average(2));
            check("65000",value.amount());
            rows.add(List.of(key.supplier(),key.material(),value.quantity(),key.unit(),value.average(2),value.amount()));
        });
        var report=new ExcelReport("Supplier summary","All",
            List.of("Supplier","Material","Quantity","Unit","Weighted rate","Amount"),rows,n(13000000),2);
        assertEquals(200,report.supplierTotals().size());
        var file=dir.resolve("summary.xlsx");
        report.save(file);
        try (var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(file.toFile())) {
            var sheet=book.getSheetAt(0);
            int last=sheet.getLastRowNum();
            assertEquals(13000000,sheet.getRow(last).getCell(5).getNumericCellValue());
            assertEquals(65000,sheet.getRow(last-1).getCell(5).getNumericCellValue());
            assertEquals("Supplier-1199 subtotal",sheet.getRow(last-1).getCell(0).getStringCellValue());
        }
        var pdf=dir.resolve("summary.pdf");
        PdfExport.save(report,pdf);
        var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(pdf));
        try {
            var extractor=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
            var text=new StringBuilder();
            for(int i=1;i<=reader.getNumberOfPages();i++) text.append(extractor.getTextFromPage(i));
            assertTrue(text.toString().contains("Supplier-1199 subtotal"));
            assertTrue(text.toString().contains("13000000.00"));
        } finally { reader.close(); }
    }
    private final LocalDate jan=LocalDate.of(2026,1,1), feb=jan.plusMonths(1);
    private final List<Project> projects=List.of(new Project(1,"A","House","Client",n(1000),n(800),"Planned",false));
    private final Ledger.Snapshot data=new Ledger.Snapshot(projects,List.of(
        new Entry(1,1,jan,Kind.EXPENSE,"Labor","Crew","L1","Wall",n(500)),
        new Entry(1,1,feb,Kind.PAYMENT,"Cash","Crew","","L1",n(200)),
        new Entry(2,1,feb,Kind.CONTRACT,"Advance","Client","","",n(600)),
        new Entry(3,1,feb,Kind.OTHER,"Other","Client","","",n(50)),
        new Entry(1,1,feb.plusDays(1),Kind.PAYMENT,"Cash","Crew","","L1",n(300))),
        List.of(),List.of(),List.of(),List.of(),List.of());
    private FinancialReports.Result build(Type type,LocalDate start) {
        return new FinancialReports(new FinancialCalculationService(2)).build(type,data,projects,new Period(start,feb),"");
    }

    @Test void balancesAndFlows() {
        check("300",build(Type.OUTSTANDING,feb).total());
        check("400",build(Type.CLIENT,feb).total());
        check("450",build(Type.CASH,feb).total());
        check("0",build(Type.EXPENSE,feb).total());
        check("650",build(Type.INCOME,feb).total());
        check("150",build(Type.COMPARISON,jan).total());
        check("500",build(Type.CATEGORY,jan).total());
        check("300",build(Type.PROJECT,feb).totals().get("Budget left"));
        var monthly=build(Type.MONTHLY,jan);
        assertEquals(2,monthly.rows().size());
        check("450",monthly.total());
        check("500",monthly.totals().get("Expenses"));
    }

    @Test void supplierSubtotalsDoNotInflateTotals(@TempDir Path root) throws Exception {
        var report=new ExcelReport("Materials","All",List.of("Supplier","Material","Quantity","Amount"),
            List.of(List.of("ABC","Sand",n(2),n(20)),List.of("abc","Cement",n(1),n(15)),
                List.of("XYZ","Blocks",n(4),n(40))),n(75),2);
        assertEquals(2,report.supplierTotals().size());
        check("35",report.supplierTotals().get("ABC"));
        Path file=root.resolve("suppliers.xlsx");
        report.save(file);
        try (var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(file.toFile())) {
            var sheet=book.getSheetAt(0);
            assertEquals("35",sheet.getRow(6).getCell(3).getRawValue());
            assertEquals("75",sheet.getRow(8).getCell(3).getRawValue());
            assertNull(sheet.getRow(8).getCell(2));
        }
    }

    @Test void multiColumnExport(@TempDir Path root) throws Exception {
        var result=build(Type.CASH,feb);
        var report=new ExcelReport("Cash flow","February",result.columns(),result.rows(),result.total(),2);
        var file=root.resolve("cash.xlsx");
        report.save(file);
        try (var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(file.toFile())) {
            var sheet=book.getSheetAt(0);
            var footer=sheet.getRow(sheet.getLastRowNum());
            assertEquals("450",footer.getCell(7).getRawValue());
            assertEquals("200",footer.getCell(6).getRawValue());
        }
        var pdf=root.resolve("cash.pdf");
        PdfExport.save(report,pdf);
        var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(pdf));
        try {
            var text=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("450.00"));
        } finally { reader.close(); }
    }
}
