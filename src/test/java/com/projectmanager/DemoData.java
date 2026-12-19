package com.projectmanager;

import com.projectmanager.database.*;
import com.projectmanager.repository.Ledger;
import com.projectmanager.service.FinancialCalculationService;
import com.projectmanager.service.FinancialCalculationService.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;
import static java.math.BigDecimal.valueOf;

/** Development only. Requires a new directory, never resets an existing ledger. */
public final class DemoData {
    public static void main(String[] args) throws Exception {
        Path root = Files.createDirectory(Path.of(args[0]));
        Files.createDirectory(root.resolve("database"));
        var paths = new AppPaths(root);
        var ledger = new Ledger(Database.start(paths), new FinancialCalculationService(2));
        String[] names = {"Garden Villa", "Lake Apartments", "Market Road Shops", "Hill Cottage", "Park Offices"};
        String[] clients = {"Asha", "Ravi", "Kiran", "Meera", "Dev"};
        for (int i = 0; i < names.length; i++) {
            int k = i + 1;
            var date = LocalDate.now().minusMonths(i).minusDays(6);
            long project = ledger.project(new Project(0,"DEMO-00"+k,"Demo "+names[i],"Sample "+clients[i],
                valueOf(1000000*k),valueOf(800000*k),i==3?"On Hold":"In Progress",false));
            ledger.income(project,date,1,valueOf(300000*k),2,"ADV-"+k,"Demo advance");
            var lines = List.of(new Item("Cement",valueOf(100*k),"Bags",valueOf(350)),
                new Item("Sand",valueOf(10*k),"Tons",valueOf(2000)));
            long id = ledger.expense(new Ledger.Invoice(project,date.plusDays(1),1,
                i%2==0?"Demo ABC Traders":"Demo City Supplies","INV-"+k,"Materials",
                valueOf(0),lines,valueOf(35000*k),2));
            ledger.expense(new Ledger.Invoice(project,date.plusDays(2),2,"","","Labor",
                valueOf(45000*k),List.of(),valueOf(45000*k),1));
            if (i%2==1) ledger.pay(id,date.plusDays(4),valueOf(20000*k),2,"Settlement");
        }
        var result = ledger.snapshot();
        if (result.projects().size()!=5 || result.purchases().size()!=10) throw new IllegalStateException();
    }
}
