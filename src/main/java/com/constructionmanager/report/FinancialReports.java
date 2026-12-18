package com.constructionmanager.report;

import com.constructionmanager.service.FinancialCalculationService;
import com.constructionmanager.service.FinancialCalculationService.*;
import com.constructionmanager.repository.Ledger.Snapshot;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import static java.math.BigDecimal.ZERO;

public record FinancialReports(FinancialCalculationService calc) {
    public enum Type {
        PROJECT("Project financial summary","Contracts, costs and remaining budgets","briefcase"),
        INCOME("Income report","Receipts by client and payment method","arrow-down-left"),
        EXPENSE("Expense report","Invoices, settlements and balances","arrow-up-right"),
        COMPARISON("Income vs expenses","Compare billed costs with receipts","bar-chart-2"),
        CATEGORY("Category-wise expenses","Spending grouped by category","pie-chart"),
        MATERIAL("Supplier-wise materials","Purchases, quantities and weighted rates","package"),
        OUTSTANDING("Outstanding expenses","Unpaid invoices at the end date","clock"),
        CLIENT("Client balances","Outstanding amounts and client credits","users"),
        MONTHLY("Monthly financial summary","Monthly receipts, expenses and cash flow","calendar"),
        CASH("Cash flow","Receipts and actual payment dates","activity");

        public final String title, description, icon;
        Type(String title,String description,String icon) {
            this.title=title;
            this.description=description;
            this.icon=icon;
        }
        public boolean cumulative() { return this==OUTSTANDING || this==CLIENT; }
    }

    public record Result(List<String> columns,List<List<Object>> rows,String primary) {
        public BigDecimal total() { return totals().getOrDefault(primary,ZERO); }
        public Map<String,BigDecimal> totals() { return sums(columns,rows); }
    }

    public static Map<String,BigDecimal> sums(List<String> columns,List<List<Object>> rows) {
        var totals=new LinkedHashMap<String,BigDecimal>();
        for (int i=0;i<columns.size();i++) {
            String name=columns.get(i);
            if (Set.of("Quantity","Rate","Weighted rate").contains(name)) continue;
            for (var row:rows) if (row.get(i) instanceof BigDecimal value)
                totals.merge(name,value,BigDecimal::add);
        }
        return totals;
    }

    private static boolean matches(String term,Object... fields) {
        return Arrays.stream(fields).anyMatch(v -> Objects.toString(v,"").toLowerCase(Locale.ROOT).contains(term));
    }
    private static String text(String s) { return Objects.toString(s,""); }

    public Result build(Type type,Snapshot data,List<Project> projects,Period period,String search) {
        String term=search.strip().toLowerCase(Locale.ROOT);
        var rows=new ArrayList<List<Object>>();
        var names=new HashMap<Long,Project>();
        projects.forEach(p -> names.put(p.id(),p));
        var methods=new HashMap<Long,String>();
        data.methods().forEach(o -> methods.put(o.id(),o.name()));
        var entries=data.entries().stream().filter(e -> names.containsKey(e.project()) && !e.date().isAfter(period.to())).toList();
        var current=entries.stream().filter(e -> period.includes(e.date())).toList();
        switch (type) {
            case PROJECT, CLIENT, COMPARISON -> {
                var grouped=entries.stream().collect(Collectors.groupingBy(Entry::project));
                for (var p:projects) {
                    if (!matches(term,p,p.client())) continue;
                    var s=calc.summarize(List.of(p),grouped.getOrDefault(p.id(),List.of()),period);
                    if (type==Type.CLIENT)
                        rows.add(List.of(p.toString(),p.client(),p.contract(),p.contract().subtract(s.clientBalance()).add(s.credit()),
                            s.clientBalance(),s.credit()));
                    else if (type==Type.COMPARISON)
                        rows.add(List.of(p.toString(),s.income(),s.expenses(),s.income().subtract(s.expenses())));
                    else rows.add(List.of(p.toString(),p.contract(),p.budget(),s.income(),s.expenses(),s.paid(),
                        s.remaining(),s.margin(),s.estimatedProfit(),s.cashFlow()));
                }
                if (type==Type.CLIENT) return new Result(List.of("Project","Client","Contract","Received","Due","Credit"),rows,"Due");
                if (type==Type.COMPARISON) return new Result(List.of("Project","Income","Expenses","Difference"),rows,"Difference");
                return new Result(List.of("Project","Contract","Budget","Income","Expenses","Paid","Budget left","Margin","Est. profit","Cash flow"),rows,"Cash flow");
            }
            case EXPENSE, OUTSTANDING -> {
                var paid=new HashMap<Long,BigDecimal>();
                for (var e:entries) if (e.kind()==Kind.PAYMENT) paid.merge(e.id(),e.amount(),BigDecimal::add);
                for (var e:type.cumulative()?entries:current) {
                    if (e.kind()!=Kind.EXPENSE) continue;
                    var settled=paid.getOrDefault(e.id(),ZERO);
                    var due=e.amount().subtract(settled);
                    if (type.cumulative() && due.signum()<=0) continue;
                    var status=due.signum()==0?"Paid":settled.signum()==0?"Unpaid":"Partially paid";
                    var project=names.get(e.project()).toString();
                    if (matches(term,project,e.category(),e.party(),e.reference(),e.description(),status))
                        rows.add(List.of(e.date(),project,e.category(),text(e.party()),text(e.reference()),e.amount(),settled,due,status));
                }
                return new Result(List.of("Date","Project","Category","Supplier","Invoice","Amount","Paid","Due","Status"),
                    rows,type.cumulative()?"Due":"Amount");
            }
            case CATEGORY -> {
                var totals=new TreeMap<String,BigDecimal>();
                for (var e:current) if (e.kind()==Kind.EXPENSE && matches(term,e.category()))
                    totals.merge(e.category(),e.amount(),BigDecimal::add);
                totals.forEach((name,total) -> rows.add(List.of(name,total)));
                return new Result(List.of("Category","Amount"),rows,"Amount");
            }
            case MONTHLY -> {
                var months=current.stream().collect(Collectors.groupingBy(e -> YearMonth.from(e.date()),TreeMap::new,Collectors.toList()));
                months.forEach((month,activity) -> {
                    if (!matches(term,month)) return;
                    var s=calc.summarize(projects,activity,period);
                    rows.add(List.of(month.toString(),s.income(),s.expenses(),s.paid(),s.cashFlow()));
                });
                return new Result(List.of("Month","Income","Expenses","Paid","Cash flow"),rows,"Cash flow");
            }
            case CASH, INCOME -> {
                for (var e:current) {
                    boolean payment=e.kind()==Kind.PAYMENT;
                    if (e.kind()==Kind.EXPENSE || (payment && type==Type.INCOME)) continue;
                    String project=names.get(e.project()).toString();
                    String method=methods.getOrDefault(e.methodId(),"");
                    if (!matches(term,project,e.party(),e.category(),e.reference(),method,e.description())) continue;
                    if (type==Type.CASH)
                        rows.add(List.of(e.date(),project,text(e.party()),method,text(e.reference()),payment?ZERO:e.amount(),
                            payment?e.amount():ZERO,payment?e.amount().negate():e.amount()));
                    else rows.add(List.of(e.date(),project,text(e.party()),e.category(),method,text(e.reference()),text(e.description()),e.amount()));
                }
                if (type==Type.CASH) return new Result(List.of("Date","Project","Party","Method","Reference","Inflow","Outflow","Cash flow"),rows,"Cash flow");
                return new Result(List.of("Date","Project","Client","Income type","Method","Reference","Description","Amount"),rows,"Amount");
            }
            case MATERIAL -> throw new IllegalArgumentException("Use the material detail or weighted summary view");
        }
        throw new IllegalStateException("Unknown report");
    }
}
