package com.projectmanager.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.HALF_UP;

public record FinancialCalculationService(int scale) {
    public FinancialCalculationService {
        if (scale < 0 || scale > 6) throw new IllegalArgumentException("Unsupported currency precision");
    }

    public long minor(BigDecimal value) {
        if (value.signum() < 0) throw new IllegalArgumentException("Enter a non-negative amount");
        return value.setScale(scale, RoundingMode.UNNECESSARY).movePointRight(scale).longValueExact();
    }

    public BigDecimal money(long minor) { return BigDecimal.valueOf(minor, scale); }

    public static String clean(String text) { return text.strip().replaceAll("(?U)\\s+", " "); }

    public record Item(String material, BigDecimal quantity, String unit, BigDecimal rate) {
        public Item {
            material = clean(material);
            unit = clean(unit);
            if (material.isEmpty() || unit.isEmpty() || quantity.signum() <= 0 || rate.signum() <= 0)
                throw new IllegalArgumentException("Each item needs a name, unit, positive quantity and rate");
        }
    }

    public BigDecimal line(Item item) {
        var value = item.quantity.multiply(item.rate).setScale(scale, HALF_UP);
        if (minor(value) == 0) throw new IllegalArgumentException("Line amount rounds to zero");
        return value;
    }

    public BigDecimal invoice(List<Item> items) {
        if (items.isEmpty()) throw new IllegalArgumentException("Add at least one material");
        return items.stream().map(this::line).reduce(ZERO, BigDecimal::add);
    }

    public enum ProjectStatus {
        PLANNED("Planned"), IN_PROGRESS("In Progress"), ON_HOLD("On Hold"),
        COMPLETED("Completed"), CANCELLED("Cancelled");
        private final String label;
        ProjectStatus(String label) { this.label=label; }
        @Override public String toString() { return label; }
        public static ProjectStatus parse(String label) {
            for (var value:values()) if (value.label.equals(label)) return value;
            throw new IllegalArgumentException("Unknown project status: "+label);
        }
    }

    public enum PaymentStatus {
        PAID("Paid"), PARTIAL("Partially Paid"), UNPAID("Unpaid");
        private final String label;
        PaymentStatus(String label) { this.label=label; }
        @Override public String toString() { return label; }
        public String sentenceCase() { return this==PARTIAL?"Partially paid":label; }
        public static PaymentStatus of(BigDecimal total,BigDecimal paid) {
            if (paid.signum()<0 || paid.compareTo(total)>0) throw new IllegalArgumentException("Invalid payment balance");
            return paid.compareTo(total)==0?PAID:paid.signum()==0?UNPAID:PARTIAL;
        }
    }

    public long invoiceTotal(boolean material,String supplier,String number,List<Item> items,
                             BigDecimal amount,BigDecimal paid,boolean editing) {
        if (material && (supplier.isBlank() || number.isBlank()))
            throw new IllegalArgumentException("Enter supplier and invoice number");
        if (!material && !items.isEmpty()) throw new IllegalArgumentException("Select Materials");
        long total=minor(material?invoice(items):amount);
        if (total==0 || minor(paid)>total) throw new IllegalArgumentException("Check invoice amount and payment");
        if (editing && paid.signum()!=0) throw new IllegalArgumentException("Use payment history to change payments");
        return total;
    }

    public enum Kind { CONTRACT, OTHER, EXPENSE, PAYMENT }
    public record Entry(long id, long project, LocalDate date, Kind kind, String category,
                        String party, String reference, String description, BigDecimal amount,
                        long categoryId, long methodId, long paymentId,LocalDate dueDate,String notes) {
        public Entry(long id,long project,LocalDate date,Kind kind,String category,String party,
                     String reference,String description,BigDecimal amount,long categoryId,long methodId,long paymentId) {
            this(id,project,date,kind,category,party,reference,description,amount,categoryId,methodId,paymentId,null,"");
        }
        public Entry(long id,long project,LocalDate date,Kind kind,String category,String party,
                     String reference,String description,BigDecimal amount) {
            this(id,project,date,kind,category,party,reference,description,amount,0,0,0);
        }
    }
    public record Project(long id, String code, String name, String client, BigDecimal contract,
                          BigDecimal budget, ProjectStatus state, boolean archived, ProjectDetails details) {
        public Project(long id,String code,String name,String client,BigDecimal contract,BigDecimal budget,
                       String status,boolean archived,ProjectDetails details) {
            this(id,code,name,client,contract,budget,ProjectStatus.parse(status),archived,details);
        }
        public String status() { return state.toString(); }
        public Project(long id,String code,String name,String client,BigDecimal contract,BigDecimal budget,
                       String status,boolean archived) {
            this(id,code,name,client,contract,budget,status,archived,ProjectDetails.EMPTY);
        }
        @Override public String toString() { return code + "  " + name; }
    }
    public record ProjectDetails(String phone,String address,String site,String description,
                                 LocalDate start,LocalDate expected,LocalDate completed,String notes) {
        public static final ProjectDetails EMPTY = new ProjectDetails("","","","",null,null,null,"");
        public ProjectDetails {
            phone = phone==null?"":phone;
            address = address==null?"":address;
            site = site==null?"":site;
            description = description==null?"":description;
            notes = notes==null?"":notes;
            if (start!=null && expected!=null && expected.isBefore(start))
                throw new IllegalArgumentException("Expected completion cannot precede the start date.");
            if (start!=null && completed!=null && completed.isBefore(start))
                throw new IllegalArgumentException("Actual completion cannot precede the start date.");
        }
    }
    public record Period(LocalDate from, LocalDate to) {
        public Period {
            if (from.isAfter(to)) throw new IllegalArgumentException("Check the date range");
        }
        public boolean includes(LocalDate date) { return !date.isBefore(from) && !date.isAfter(to); }
    }
    public record Summary(BigDecimal income, BigDecimal expenses, BigDecimal paid,
                          BigDecimal outstanding, BigDecimal clientBalance, BigDecimal remaining,
                          BigDecimal utilization, BigDecimal margin, BigDecimal estimatedProfit, BigDecimal credit) {
        public BigDecimal cashFlow() { return income.subtract(paid); }
    }

    // Flows use both dates. Balances include opening activity before the period.
    public Summary summarize(List<Project> projects, List<Entry> entries, Period period) {
        var ids = new HashSet<Long>();
        BigDecimal contract = ZERO, budget = ZERO;
        for (Project p : projects) {
            if (!ids.add(p.id)) continue;
            contract = contract.add(p.contract);
            budget = budget.add(p.budget);
        }
        BigDecimal income = ZERO, expenses = ZERO, paid = ZERO;
        BigDecimal billed = ZERO, settled = ZERO;
        var balances = new HashMap<Long,BigDecimal>();
        for (var project:projects) balances.put(project.id,project.contract);
        for (var e : entries) {
            if (!ids.contains(e.project) || e.date.isAfter(period.to)) continue;
            boolean current = period.includes(e.date);
            switch (e.kind) {
                case CONTRACT, OTHER -> {
                    if (current) income = income.add(e.amount);
                    if (e.kind == Kind.CONTRACT) balances.merge(e.project,e.amount.negate(),BigDecimal::add);
                }
                case EXPENSE -> {
                    billed = billed.add(e.amount);
                    if (current) expenses = expenses.add(e.amount);
                }
                case PAYMENT -> {
                    settled = settled.add(e.amount);
                    if (current) paid = paid.add(e.amount);
                }
            }
        }
        BigDecimal due=ZERO, credit=ZERO;
        for (var balance:balances.values()) {
            if (balance.signum()<0) credit=credit.subtract(balance);
            else due=due.add(balance);
        }
        return new Summary(income, expenses, paid, billed.subtract(settled), due,
            budget.subtract(billed), budget.signum() == 0 ? null : billed.movePointRight(2).divide(budget, 2, HALF_UP),
            contract.subtract(billed), contract.subtract(budget),credit);
    }

    public record Purchase(long project, LocalDate date, String supplier, String invoice, Item item,long expenseId) {
        public Purchase(long project,LocalDate date,String supplier,String invoice,Item item) {
            this(project,date,supplier,invoice,item,0);
        }
    }
    public record Group(String supplier, String material, String unit) {}
    public record Aggregate(BigDecimal quantity, BigDecimal amount) {
        public BigDecimal average(int scale) { return amount.divide(quantity, scale, HALF_UP); }
    }

    public Map<Group, Aggregate> group(List<Purchase> purchases) {
        var totals = new LinkedHashMap<Group, Aggregate>();
        var suppliers = new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
        var materials = new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
        var units = new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
        for (var p : purchases) {
            var i = p.item;
            var key = new Group(suppliers.computeIfAbsent(clean(p.supplier), s -> s),
                materials.computeIfAbsent(i.material, s -> s), units.computeIfAbsent(i.unit, s -> s));
            totals.merge(key, new Aggregate(i.quantity, line(i)), (a,b) ->
                new Aggregate(a.quantity.add(b.quantity), a.amount.add(b.amount)));
        }
        return totals;
    }
}
