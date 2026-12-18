package com.constructionmanager;

import com.constructionmanager.report.*;
import com.constructionmanager.report.FinancialReports.Type;
import com.constructionmanager.repository.Ledger;
import com.constructionmanager.service.FinancialCalculationService;
import com.constructionmanager.service.FinancialCalculationService.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static com.constructionmanager.FinanceTest.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportsTest {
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
        var reader=new com.lowagie.text.pdf.PdfReader(pdf.toString());
        try {
            var text=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("450.00"));
        } finally { reader.close(); }
    }
}
