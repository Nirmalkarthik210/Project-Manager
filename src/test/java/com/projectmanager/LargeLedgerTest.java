package com.projectmanager;

import com.projectmanager.database.*;
import com.projectmanager.repository.Ledger;
import com.projectmanager.service.*;
import com.projectmanager.service.FinancialCalculationService.Period;
import java.nio.file.*;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static com.projectmanager.FinanceTest.check;
import static org.junit.jupiter.api.Assertions.*;

class LargeLedgerTest {
    static Ledger populate(Path root) throws Exception {
        var paths=new AppPaths(root);
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments"));
        var calc=new FinancialCalculationService(2);
        var ledger=new Ledger(Database.start(paths),calc);
        try (var c=ledger.source().getConnection(); var s=c.createStatement()) {
            c.setAutoCommit(false);
            s.executeUpdate("""
                WITH RECURSIVE ids(n) AS (VALUES(1) UNION ALL SELECT n+1 FROM ids WHERE n<100)
                INSERT INTO projects(id,code,name,client,contract,budget,status)
                SELECT n,'P'||n,'Project '||n,'Client '||n,100000000,80000000,'In Progress' FROM ids
                """);
            s.executeUpdate("""
                WITH RECURSIVE ids(n) AS (VALUES(1) UNION ALL SELECT n+1 FROM ids WHERE n<20000)
                INSERT INTO expenses(id,project_id,date,category_id,supplier,invoice,amount)
                SELECT n,1+n%100,date('2026-01-01','+'||(n%300)||' days'),1,'Supplier '||(n%200),'INV'||n,70000 FROM ids
                """);
            s.executeUpdate("""
                INSERT INTO expense_items(expense_id,material,quantity,unit,rate,amount)
                SELECT id,'Cement','2','Bags','350',70000 FROM expenses
                """);
            s.executeUpdate("""
                INSERT INTO expense_payments(expense_id,date,amount,method_id)
                SELECT id,date,35000,1 FROM expenses
                """);
            c.commit();
        }
        return ledger;
    }

    @Test void sqliteRoundTrip(@TempDir Path root) throws Exception {
        var paths=new AppPaths(root);
        var ledger=populate(root);
        var calc=ledger.calc();
        long start=System.nanoTime();
        var data=ledger.snapshot();
        long loaded=System.nanoTime();
        assertEquals(40000,data.entries().size());
        assertEquals(20000,data.purchases().size());
        assertEquals(200,calc.group(data.purchases()).size());
        var totals=calc.summarize(data.projects(),data.entries(),
            new Period(LocalDate.of(2026,1,1),LocalDate.of(2026,12,31)));
        check("14000000",totals.expenses());
        check("7000000",totals.outstanding());
        long beginBackup=System.nanoTime();
        var archive=new Backups(paths,ledger.source()).create(root.resolve("backups"));
        long saved=System.nanoTime();
        var fresh=new AppPaths(root.resolve("fresh"));
        Files.createDirectories(fresh.root().resolve("database"));
        Files.createDirectories(fresh.root().resolve("attachments"));
        var copy=new Ledger(Database.start(fresh),calc);
        long restoring=System.nanoTime();
        try (var staged=new Backups(fresh,copy.source()).inspect(archive)) {
            staged.restore();
        }
        long restored=System.nanoTime();
        assertEquals(data,copy.snapshot());
        System.out.printf("SQLite 40k: load %d ms, verified backup %d ms, inspect and restore %d ms%n",
            (loaded-start)/1000000,(saved-beginBackup)/1000000,(restored-restoring)/1000000);
    }
}
