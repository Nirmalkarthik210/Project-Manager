package com.projectmanager;

import com.projectmanager.database.*;
import com.projectmanager.repository.Ledger;
import com.projectmanager.service.FinancialCalculationService;
import com.projectmanager.service.FinancialCalculationService.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import static com.projectmanager.FinanceTest.*;
import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    @Test void rejectsBrokenPaymentHistory(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments"));
        var paths=new AppPaths(root);
        var ledger=new Ledger(Database.start(paths),new FinancialCalculationService(2));
        long project=ledger.project(new Project(0,"A","House","Client",n(1000),n(800),"In Progress",false));
        ledger.expense(new Ledger.Invoice(project,LocalDate.of(2026,3,1),2,"Demo","1","",n(100),
            List.of(),n(50),1));
        var backups=new com.projectmanager.service.Backups(paths,ledger.source());
        var folder=root.resolve("backups");
        backups.create(folder);
        try (var c=ledger.source().getConnection(); var stmt=c.createStatement()) {
            for (String date:List.of("2026-02-28","2026-02-30")) {
                assertEquals(1,stmt.executeUpdate("UPDATE expense_payments SET date='"+date+"'"));
                assertThrows(SQLException.class,()->backups.create(folder));
            }
        }
        assertEquals(1,backups.history(folder).size());
    }

    @Test void customUnitAndIncorrectRate(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments"));
        var paths=new AppPaths(root);
        var ledger=new Ledger(Database.start(paths),new FinancialCalculationService(2));
        long project=ledger.project(new Project(0,"A","House","Client",n(1000),n(800),"In Progress",false));
        ledger.expense(new Ledger.Invoice(project,LocalDate.now(),1,"Demo","1","",n(0),
            List.of(new Item("Stone",n(2),"  Half   Loads ",n(100))),n(0),1));
        assertTrue(new Ledger(Database.start(paths),ledger.calc()).snapshot().units().contains("Half Loads"));
        var backups=new com.projectmanager.service.Backups(paths,ledger.source());
        var folder=root.resolve("backups");
        backups.create(folder);
        try (var c=ledger.source().getConnection(); var stmt=c.createStatement()) {
            stmt.executeUpdate("UPDATE expense_items SET rate='101'");
            Ledger.verifyInvoices(c,null);
        }
        var error=assertThrows(SQLException.class,()->backups.create(folder));
        assertTrue(error.getMessage().contains("Incorrect amount"));
        assertEquals(1,backups.history(folder).size());
    }
    @Test void rejectsInconsistentMaterialTotals(@TempDir Path root) throws Exception {
        Files.createDirectory(root.resolve("database"));
        var ledger=new Ledger(Database.start(new AppPaths(root)),new FinancialCalculationService(2));
        long project=ledger.project(new Project(0,"A","House","Client",n(1000),n(800),"In Progress",false));
        long invoice=ledger.expense(new Ledger.Invoice(project,LocalDate.now(),1,"Test","1","",n(0),
            List.of(new Item("Sand",n(2),"Tons",n(100))),n(0),1));
        try (var c=ledger.source().getConnection(); var stmt=c.createStatement()) {
            Ledger.verifyInvoices(c,null);
            stmt.executeUpdate("UPDATE expense_items SET amount=amount+1");
            assertThrows(SQLException.class,()->Ledger.verifyInvoices(c,invoice));
            stmt.executeUpdate("DELETE FROM expense_items");
            assertThrows(SQLException.class,()->Ledger.verifyInvoices(c,null));
        }
    }

    @Test void previousWorkspaceRemainsUsable(@TempDir Path root) throws Exception {
        var fresh=AppPaths.forUser(root);
        assertEquals(root.resolve("ProjectManager/database/project.db"),fresh.database());
        var old=root.resolve(AppPaths.PREVIOUS_FORMAT.replace("-1",""));
        Files.createDirectories(old.resolve("database"));
        Files.createDirectories(old.resolve("attachments"));
        var original=Files.createFile(old.resolve(AppPaths.PREVIOUS_DB));
        var paths=AppPaths.forUser(root);
        assertEquals(original,paths.database());
        var ledger=new Ledger(Database.start(paths),new FinancialCalculationService(2));
        ledger.project(new Project(0,"P","Existing","Client",n(100),n(50),"Planned",false));
        var backups=new com.projectmanager.service.Backups(paths,ledger.source());
        var archive=backups.create(old.resolve("backups"));
        try (var zip=new java.util.zip.ZipFile(archive.toFile())) {
            assertNotNull(zip.getEntry(AppPaths.DB));
        }
        try (var staged=backups.inspect(archive)) { staged.restore(); }
        assertEquals(original,paths.database());
        assertEquals("Existing",ledger.snapshot().projects().getFirst().name());
    }

    @Test void transactionDetailsAndAttachments(@TempDir Path root) throws Exception {
        for (String dir:List.of("database","attachments/expenses","attachments/income"))
            Files.createDirectories(root.resolve(dir));
        var paths=new AppPaths(root);
        var ledger=new Ledger(Database.start(paths),new FinancialCalculationService(2));
        var files=new com.projectmanager.service.Attachments(paths,ledger);
        long project=ledger.project(new Project(0,"P","Site","Client",n(1000),n(100),"Planned",false));
        var day=LocalDate.of(2026,1,1);
        assertThrows(IllegalArgumentException.class,() -> new Ledger.Invoice(project,day,2,"A","1","",
            n(80),List.of(),n(0),1,day.minusDays(1),""));
        long id=ledger.expense(new Ledger.Invoice(project,day,2,"A","1","",n(80),List.of(),n(0),1,day.plusDays(5),"Bill"));
        ledger.saveIncome(0,project,day,1,n(100),1,"","","Deposit");
        ledger.savePayment(0,id,day,n(10),1,"","Advance");
        var rows=ledger.snapshot().entries();
        var expense=rows.stream().filter(e -> e.kind()==Kind.EXPENSE).findFirst().orElseThrow();
        var income=rows.stream().filter(e -> e.kind()==Kind.CONTRACT).findFirst().orElseThrow();
        assertEquals(day.plusDays(5),expense.dueDate());
        assertEquals("Bill",expense.notes());
        assertEquals("Deposit",income.notes());
        assertEquals("Advance",rows.stream().filter(e -> e.kind()==Kind.PAYMENT).findFirst().orElseThrow().notes());
        var source=Files.writeString(root.resolve("Receipt.PDF"),"original");
        files.save(expense,null,source);
        files.save(income,null,source);
        var saved=ledger.snapshot().attachments();
        assertEquals(2,saved.size());
        assertThrows(IllegalArgumentException.class,() -> files.remove(income,saved.getFirst()));
        var replacement=Files.writeString(root.resolve("new.png"),"replacement");
        files.save(expense,saved.getFirst(),replacement);
        assertFalse(Files.exists(files.file(saved.getFirst())));
        assertEquals("original",Files.readString(files.file(saved.getLast())));
        files.remove(income,saved.getLast());
        assertEquals("original",Files.readString(source));
        assertEquals(1,ledger.snapshot().attachments().size());
        assertEquals("replacement",Files.readString(files.file(ledger.snapshot().attachments().getFirst())));
        ledger.saveExpense(id,new Ledger.Invoice(project,day,2,"A","1","",n(80),List.of(),n(0),1,null,"Updated"));
        var edited=ledger.snapshot().entries().stream().filter(e -> e.kind()==Kind.EXPENSE).findFirst().orElseThrow();
        assertNull(edited.dueDate());
        assertEquals("Updated",edited.notes());
        var last=ledger.snapshot().attachments();
        files.deleteRecord(edited,last);
        assertFalse(Files.exists(files.file(last.getFirst())));
        assertTrue(ledger.snapshot().attachments().isEmpty());
        assertTrue(Files.exists(replacement));
    }
    @Test void projectDetails(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        var ledger = new Ledger(Database.start(new AppPaths(root)),new FinancialCalculationService(2));
        var start = LocalDate.of(2026,1,1);
        var details = new ProjectDetails("+91 0123","A\nB","Site","Build",start,start.plusDays(5),start,"Notes");
        long id = ledger.project(new Project(0,"B","Build","Client",n(1000),n(800),"Completed",false,details));
        assertEquals(details,ledger.snapshot().projects().getFirst().details());
        var edited = new ProjectDetails("0123","C","East","Repair",start,null,null,"");
        ledger.project(new Project(id,"B","Build","Client",n(1000),n(800),"On Hold",true,edited));
        var saved = ledger.snapshot().projects().getFirst();
        assertEquals(edited,saved.details());
        assertTrue(saved.archived());
        assertEquals("On Hold",saved.status());
        assertThrows(IllegalArgumentException.class,() ->
            new ProjectDetails("","","","",start,start.minusDays(1),null,""));
        assertThrows(IllegalArgumentException.class,() ->
            new ProjectDetails("","","","",start,null,start.minusDays(1),""));
    }

    @Test void corrections(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        var ledger = new Ledger(Database.start(new AppPaths(root)),new FinancialCalculationService(2));
        long project = ledger.project(new Project(0,"B","Build","Client",n(1000),n(800),"Planned",false));
        var date = LocalDate.of(2026,1,1);
        var line = new Item("Sand",n(4),"Tons",n(100));
        long invoice = ledger.expense(new Ledger.Invoice(project,date,1,"ABC","1","",n(0),List.of(line),n(300),1));
        assertThrows(SQLException.class,() -> ledger.removeProject(project));
        var original = ledger.snapshot();
        var tooSmall = new Item("Sand",n(1),"Tons",n(100));
        assertThrows(SQLException.class,() -> ledger.saveExpense(invoice,
            new Ledger.Invoice(project,date,1,"ABC","2","",n(0),List.of(tooSmall),n(0),1)));
        assertEquals(original,ledger.snapshot());
        ledger.saveExpense(invoice,new Ledger.Invoice(project,date,1,"ABC","2","",n(0),List.of(line,tooSmall),n(0),1));
        var edited = ledger.snapshot();
        assertEquals(2,edited.purchases().size());
        var payment = edited.entries().stream().filter(e -> e.kind()==Kind.PAYMENT).findFirst().orElseThrow();
        check("300",payment.amount());
        ledger.savePayment(payment.paymentId(),invoice,date,n(450),2,"ref");
        assertThrows(SQLException.class,() -> ledger.savePayment(payment.paymentId(),invoice,date,n(501),1,""));
        ledger.income(project,date,1,n(100),1,"","");
        var income = ledger.snapshot().entries().stream().filter(e -> e.kind()==Kind.CONTRACT).findFirst().orElseThrow();
        ledger.saveIncome(income.id(),project,date,7,n(200),2,"new","other");
        var current = ledger.snapshot();
        var totals = ledger.calc().summarize(current.projects(),current.entries(),new Period(date,date));
        check("50",totals.outstanding());
        check("1000",totals.clientBalance());
        check("-250",totals.cashFlow());
        ledger.remove(payment);
        ledger.remove(income);
        ledger.remove(edited.entries().stream().filter(e -> e.kind()==Kind.EXPENSE).findFirst().orElseThrow());
        assertTrue(ledger.snapshot().purchases().isEmpty());
        ledger.removeProject(project);
        assertTrue(ledger.snapshot().projects().isEmpty());
    }
    private static void verifyReports(Ledger.Snapshot data,FinancialCalculationService calc,LocalDate date,boolean settled) {
        var reports=new com.projectmanager.report.FinancialReports(calc);
        for (var type:com.projectmanager.report.FinancialReports.Type.values()) {
            if (type==com.projectmanager.report.FinancialReports.Type.MATERIAL) {
                check("55000",calc.invoice(data.purchases().stream().map(Purchase::item).toList()));
                assertEquals(2,data.purchases().size());
                continue;
            }
            var result=reports.build(type,data,data.projects(),new Period(date,date),"");
            String expected=switch(type) {
                case PROJECT, MONTHLY, CASH -> settled?"200000":"220000";
                case CLIENT -> "700000";
                case INCOME -> "300000";
                case EXPENSE, CATEGORY -> "100000";
                case COMPARISON -> "200000";
                case OUTSTANDING -> settled?"0":"20000";
                case MATERIAL -> throw new AssertionError();
            };
            check(expected,result.total());
        }
    }

    @Test void reopen(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        var paths = new AppPaths(root);
        var calc = new FinancialCalculationService(2);
        var ledger = new Ledger(Database.start(paths),calc);
        var date = LocalDate.of(2026,1,1);
        long project = ledger.project(new Project(0,"A","House","Client",n(1000000),n(800000),"In Progress",false));
        ledger.income(project,date,1,n(300000),1,"","");
        var lines = List.of(new Item("Cement",n(100),"Bags",n(350)),new Item("Sand",n(10),"Tons",n(2000)));
        long invoice = ledger.expense(new Ledger.Invoice(project,date,1,"ABC Traders","1","",n(0),lines,n(35000),1));
        ledger.expense(new Ledger.Invoice(project,date,2,"","","Labor",n(45000),List.of(),n(45000),1));
        var before = ledger.snapshot();
        verifyReports(before,calc,date,false);
        check("220000",calc.summarize(before.projects(),before.entries(),new Period(date,date)).cashFlow());
        assertThrows(SQLException.class,() -> ledger.pay(invoice,date,n(20001),1,""));
        ledger.pay(invoice,date,n(20000),1,"");
        Files.createDirectories(root.resolve("attachments/expenses"));
        var files=new com.projectmanager.service.Attachments(paths,ledger);
        files.save(before.entries().stream().filter(e -> e.kind()==Kind.EXPENSE).findFirst().orElseThrow(),
            null,Files.writeString(root.resolve("invoice.pdf"),"linked"));
        var after = new Ledger(Database.start(paths),calc).snapshot();
        verifyReports(after,calc,date,true);
        assertEquals(before.purchases(),after.purchases());
        assertEquals(2,after.purchases().size());
        check("55000",calc.invoice(after.purchases().stream().map(Purchase::item).toList()));
        var summary = calc.summarize(after.projects(),after.entries(),new Period(date,date));
        check("100000",summary.expenses());
        check("200000",summary.cashFlow());
        check("0",summary.outstanding());
        Files.createDirectories(root.resolve("attachments/expenses"));
        Files.writeString(root.resolve("attachments/expenses/test.pdf"),"sample");
        var backup = new com.projectmanager.service.Backups(paths,ledger.source());
        for (String dir:List.of("database","database/sub","attachments/expenses")) {
            assertThrows(java.io.IOException.class,() -> backup.create(root.resolve(dir)));
        }
        Path zip = backup.create(root.resolve("backups"));
        assertTrue(zip.getFileName().toString().startsWith("ProjectManager_Backup_"));
        var fresh = new AppPaths(root.resolve("fresh"));
        Files.createDirectories(fresh.root().resolve("database"));
        Files.createDirectories(fresh.root().resolve("attachments"));
        var copy = new Ledger(Database.start(fresh),calc);
        var restore = new com.projectmanager.service.Backups(fresh,copy.source());
        try (var staged = restore.inspect(zip)) {
            assertTrue(Files.exists(staged.restore()));
        }
        assertEquals(after,copy.snapshot());
        verifyReports(copy.snapshot(),calc,date,true);
        assertEquals("linked",Files.readString(new com.projectmanager.service.Attachments(fresh,copy)
            .file(copy.snapshot().attachments().getFirst())));
        assertEquals("sample",Files.readString(fresh.root().resolve("attachments/expenses/test.pdf")));
        Files.writeString(zip,"broken");
        assertThrows(java.io.IOException.class,() -> restore.inspect(zip));
        assertEquals(after,copy.snapshot());
    }
}
