package com.projectmanager.repository;

import com.projectmanager.service.FinancialCalculationService;
import com.projectmanager.service.FinancialCalculationService.*;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public record Ledger(DataSource source, FinancialCalculationService calc) {
    public record Option(long id, String name,boolean contract,boolean archived) {
        public Option(long id,String name,boolean contract) { this(id,name,contract,false); }
        public Option(long id,String name) { this(id,name,false); }
        @Override public String toString() { return name; }
    }
    public record Snapshot(List<Project> projects, List<Entry> entries, List<Purchase> purchases,
                           List<Option> categories, List<Option> types, List<Option> methods, List<String> units,
                           List<Attachment> attachments) {
        public Snapshot(List<Project> projects,List<Entry> entries,List<Purchase> purchases,List<Option> categories,
                        List<Option> types,List<Option> methods,List<String> units) {
            this(projects,entries,purchases,categories,types,methods,units,List.of());
        }
    }

    public record Attachment(long id,long owner,boolean expense,String path,String name) {
        public boolean belongsTo(Entry entry) {
            return entry.kind()!=Kind.PAYMENT && owner==entry.id() && expense==(entry.kind()==Kind.EXPENSE);
        }
        @Override public String toString() { return name; }
    }

    public void saveAttachment(Entry entry,Attachment old,String path,String name) throws SQLException {
        if (entry.kind()==Kind.PAYMENT || old!=null && !old.belongsTo(entry))
            throw new IllegalArgumentException("Invalid attachment owner");
        transaction(c -> {
            String column=entry.kind()==Kind.EXPENSE?"expense_id":"income_id";
            if (old!=null) write(c,"DELETE FROM attachments WHERE id=? AND path=? AND "+column+"=?",
                old.id(),old.path(),entry.id());
            if (path!=null) write(c,"INSERT INTO attachments("+column+",path,original_name) VALUES(?,?,?)",
                entry.id(),path,name);
            return null;
        });
    }

    @FunctionalInterface private interface Work<T> { T run(Connection c) throws SQLException; }
    @FunctionalInterface private interface Mapper<T> { T map(ResultSet rs) throws SQLException; }

    private <T> T transaction(Work<T> action) throws SQLException {
        try (var c = source.getConnection()) {
            c.setAutoCommit(false);
            try {
                T value = action.run(c);
                c.commit();
                return value;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    private static <T> List<T> query(Connection c, String sql, Mapper<T> map, Object... args) throws SQLException {
        try (var stmt = c.prepareStatement(sql)) {
            bind(stmt,args);
            try (var rs = stmt.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) result.add(map.map(rs));
                return List.copyOf(result);
            }
        }
    }

    private static void bind(PreparedStatement stmt, Object[] args) throws SQLException {
        for (int i=0; i<args.length; i++)
            stmt.setObject(i+1, args[i] instanceof LocalDate date ? date.toString() : args[i]);
    }

    private static void write(Connection c, String sql, Object... args) throws SQLException {
        try (var stmt = c.prepareStatement(sql)) {
            bind(stmt,args);
            if (stmt.executeUpdate()!=1) throw new SQLException("Expected one changed record");
        }
    }

    private static long inserted(Connection c) throws SQLException {
        return query(c,"SELECT last_insert_rowid()", r -> r.getLong(1)).getFirst();
    }

    private static LocalDate optionalDate(String value) {
        return value==null || value.isBlank()?null:LocalDate.parse(value);
    }

    public long project(Project p) throws SQLException {
        var d = p.details();
        return transaction(c -> {
            if (p.id()==0) {
                write(c,"""
                    INSERT INTO projects(code,name,client,contract,budget,status,archived,phone,address,site,
                        description,start_date,expected_date,completed_date,notes) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """,p.code().strip(),p.name().strip(),p.client().strip(),calc.minor(p.contract()),calc.minor(p.budget()),
                    p.status(),p.archived()?1:0,d.phone(),d.address(),d.site(),d.description(),d.start(),d.expected(),
                    d.completed(),d.notes());
                return inserted(c);
            }
            write(c,"""
                UPDATE projects SET code=?,name=?,client=?,contract=?,budget=?,status=?,archived=?,
                    phone=?,address=?,site=?,description=?,start_date=?,expected_date=?,completed_date=?,notes=?,
                    updated_at=CURRENT_TIMESTAMP WHERE id=?
                """,p.code().strip(),p.name().strip(),p.client().strip(),calc.minor(p.contract()),calc.minor(p.budget()),
                p.status(),p.archived()?1:0,d.phone(),d.address(),d.site(),d.description(),d.start(),d.expected(),
                d.completed(),d.notes(),p.id());
            return p.id();
        });
    }

    public void income(long project, LocalDate date, long type, BigDecimal amount, long method,
                       String reference, String description) throws SQLException {
        saveIncome(0,project,date,type,amount,method,reference,description);
    }

    public void saveIncome(long id,long project, LocalDate date, long type, BigDecimal amount, long method,
                       String reference, String description) throws SQLException {
        saveIncome(id,project,date,type,amount,method,reference,description,"");
    }

    public void saveIncome(long id,long project, LocalDate date, long type, BigDecimal amount, long method,
                       String reference, String description,String notes) throws SQLException {
        transaction(c -> {
            if (id!=0) write(c,"""
                UPDATE income SET project_id=?,date=?,type_id=?,contract=CASE WHEN type_id=? THEN contract
                    ELSE (SELECT contract FROM income_types WHERE id=?) END,
                    amount=?,method_id=?,reference=?,description=?,notes=?,updated_at=CURRENT_TIMESTAMP WHERE id=?
                """,project,date,type,type,type,calc.minor(amount),method,reference,description,notes,id);
            else write(c,"""
                INSERT INTO income(project_id,date,type_id,contract,amount,method_id,reference,description,notes)
                SELECT ?,?,id,contract,?,?,?,?,? FROM income_types WHERE id=? AND archived=0
                """,project,date,calc.minor(amount),method,reference,description,notes,type);
            return null;
        });
    }

    public record Invoice(long project, LocalDate date, long category, String supplier, String number,
                          String description, BigDecimal amount, List<Item> items, BigDecimal paid, long method,
                          LocalDate dueDate,String notes) {
        public Invoice(long project,LocalDate date,long category,String supplier,String number,String description,
                       BigDecimal amount,List<Item> items,BigDecimal paid,long method) {
            this(project,date,category,supplier,number,description,amount,items,paid,method,null,"");
        }
        public Invoice {
            items = List.copyOf(items);
            if (dueDate!=null && dueDate.isBefore(date))
                throw new IllegalArgumentException("Due date cannot precede the invoice date.");
        }
    }

    public long expense(Invoice inv) throws SQLException {
        return saveExpense(0,inv);
    }

    public long saveExpense(long existing,Invoice inv) throws SQLException {
        boolean material = inv.category==1;
        long total=calc.invoiceTotal(material,inv.supplier,inv.number,inv.items,inv.amount,inv.paid,existing!=0);
        long paid=calc.minor(inv.paid);
        return transaction(c -> {
            long id;
            if (existing!=0) {
                id=existing;
                if (!query(c,"SELECT id FROM expense_payments WHERE expense_id=? AND date<?",r -> r.getLong(1),id,inv.date).isEmpty())
                    throw new IllegalArgumentException("Invoice date cannot follow a payment");
                write(c,"""
                    UPDATE expenses SET project_id=?,date=?,category_id=?,supplier=?,invoice=?,description=?,amount=?,
                        due_date=?,notes=?,updated_at=CURRENT_TIMESTAMP WHERE id=?
                    """,inv.project,inv.date,inv.category,FinancialCalculationService.clean(inv.supplier),
                    inv.number.strip(),inv.description,total,inv.dueDate,inv.notes,id);
                try (var s=c.prepareStatement("DELETE FROM expense_items WHERE expense_id=?")) {
                    s.setLong(1,id);
                    s.executeUpdate();
                }
            } else {
                write(c,"""
                INSERT INTO expenses(project_id,date,category_id,supplier,invoice,description,amount,due_date,notes)
                VALUES(?,?,?,?,?,?,?,?,?)
                """, inv.project,inv.date,inv.category,FinancialCalculationService.clean(inv.supplier),
                inv.number.strip(),inv.description,total,inv.dueDate,inv.notes);
                id = inserted(c);
            }
            for (var i : inv.items)
                write(c,"INSERT INTO expense_items(expense_id,material,quantity,unit,rate,amount) VALUES(?,?,?,?,?,?)",
                    id,i.material(),i.quantity().toPlainString(),i.unit(),i.rate().toPlainString(),calc.minor(calc.line(i)));
            verifyInvoices(c, id);
            if (paid>0) addPayment(c,id,inv.date,paid,inv.method,"","");
            return id;
        });
    }

    public static void verifyInvoices(Connection c, Long invoice) throws SQLException {
        String sql = """
            SELECT e.id FROM expenses e LEFT JOIN expense_items i ON i.expense_id=e.id
            """ + (invoice == null ? "" : " WHERE e.id=? ") + """
            GROUP BY e.id
            HAVING (e.category_id=1 AND e.amount<>coalesce(sum(i.amount),0))
                OR (e.category_id<>1 AND count(i.id)>0)
            LIMIT 1
            """;
        try (var stmt=c.prepareStatement(sql)) {
            if (invoice!=null) stmt.setLong(1,invoice);
            try (var row=stmt.executeQuery()) {
                if (row.next()) throw new SQLException("Material total mismatch for expense "+row.getLong(1));
            }
        }
    }

    private static void addPayment(Connection c,long invoice,LocalDate date,long amount,long method,String ref,String notes) throws SQLException {
        write(c,"INSERT INTO expense_payments(expense_id,date,amount,method_id,reference,notes) VALUES(?,?,?,?,?,?)",
            invoice,date,amount,method,ref,notes);
    }

    public void pay(long invoice, LocalDate date, BigDecimal amount, long method, String ref) throws SQLException {
        savePayment(0,invoice,date,amount,method,ref);
    }

    public void savePayment(long payment,long invoice, LocalDate date, BigDecimal amount, long method, String ref) throws SQLException {
        savePayment(payment,invoice,date,amount,method,ref,"");
    }

    public void savePayment(long payment,long invoice, LocalDate date, BigDecimal amount, long method, String ref,String notes) throws SQLException {
        transaction(c -> {
            var issued = query(c,"SELECT date FROM expenses WHERE id=?",r -> LocalDate.parse(r.getString(1)),invoice);
            if (issued.isEmpty() || date.isBefore(issued.getFirst()))
                throw new IllegalArgumentException("Select a payment date on or after the invoice date");
            if (payment==0) addPayment(c,invoice,date,calc.minor(amount),method,ref,notes);
            else write(c,"UPDATE expense_payments SET date=?,amount=?,method_id=?,reference=?,notes=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND expense_id=?",
                date,calc.minor(amount),method,ref,notes,payment,invoice);
            return null;
        });
    }

    public void remove(Entry entry) throws SQLException {
        transaction(c -> {
            switch (entry.kind()) {
                case PAYMENT -> write(c,"DELETE FROM expense_payments WHERE id=? AND expense_id=?",entry.paymentId(),entry.id());
                case EXPENSE -> write(c,"DELETE FROM expenses WHERE id=?",entry.id());
                case CONTRACT, OTHER -> write(c,"DELETE FROM income WHERE id=?",entry.id());
            }
            return null;
        });
    }

    public void removeProject(long id) throws SQLException {
        transaction(c -> { write(c,"DELETE FROM projects WHERE id=?",id); return null; });
    }

    private static final String ACTIVITY = """
        SELECT i.id,i.project_id,i.date,CASE i.contract WHEN 1 THEN 'CONTRACT' ELSE 'OTHER' END kind,
               t.name category,p.client party,i.reference,i.description,i.amount,i.type_id,i.method_id,0,NULL,i.notes
          FROM income i JOIN income_types t ON i.type_id=t.id JOIN projects p ON p.id=i.project_id
        UNION ALL
        SELECT e.id,e.project_id,e.date,'EXPENSE',c.name,e.supplier,e.invoice,e.description,e.amount,e.category_id,0,0,e.due_date,e.notes
          FROM expenses e JOIN expense_categories c ON c.id=e.category_id
        UNION ALL
        SELECT e.id,e.project_id,p.date,'PAYMENT',m.name,e.supplier,p.reference,e.invoice,p.amount,0,p.method_id,p.id,NULL,p.notes
          FROM expense_payments p JOIN expenses e ON p.expense_id=e.id JOIN payment_methods m ON m.id=p.method_id
        ORDER BY date DESC
        """;

    public Snapshot snapshot() throws SQLException {
        Mapper<Option> option = r -> new Option(r.getLong(1),r.getString(2),false,r.getBoolean(3));
        return transaction(c -> new Snapshot(
            query(c,"SELECT * FROM projects ORDER BY name", r -> new Project(r.getLong("id"),r.getString("code"),
                r.getString("name"),r.getString("client"),calc.money(r.getLong("contract")),calc.money(r.getLong("budget")),
                r.getString("status"),r.getBoolean("archived"),new ProjectDetails(
                    r.getString("phone"),r.getString("address"),r.getString("site"),r.getString("description"),
                    optionalDate(r.getString("start_date")),optionalDate(r.getString("expected_date")),
                    optionalDate(r.getString("completed_date")),r.getString("notes")))),
            query(c,ACTIVITY,r -> new Entry(r.getLong(1),r.getLong(2),LocalDate.parse(r.getString(3)),
                Kind.valueOf(r.getString(4)),r.getString(5),r.getString(6),r.getString(7),r.getString(8),calc.money(r.getLong(9)),
                r.getLong(10),r.getLong(11),r.getLong(12),optionalDate(r.getString(13)),Objects.toString(r.getString(14),""))),
            query(c,"""
                SELECT e.project_id,e.date,e.supplier,e.invoice,i.material,i.quantity,i.unit,i.rate,e.id
                FROM expenses e JOIN expense_items i ON i.expense_id=e.id ORDER BY e.supplier COLLATE NOCASE,e.date
                """,r -> new Purchase(r.getLong(1),LocalDate.parse(r.getString(2)),r.getString(3),r.getString(4),
                    new Item(r.getString(5),new BigDecimal(r.getString(6)),r.getString(7),new BigDecimal(r.getString(8))),r.getLong(9))),
            query(c,"SELECT id,name,archived FROM expense_categories",option),
            query(c,"SELECT id,name,contract,archived FROM income_types",
                r -> new Option(r.getLong(1),r.getString(2),r.getBoolean(3),r.getBoolean(4))),
            query(c,"SELECT id,name,archived FROM payment_methods",option),
            query(c,"""
                SELECT name FROM material_units WHERE archived=0
                UNION ALL
                SELECT DISTINCT unit FROM expense_items i
                WHERE NOT EXISTS (SELECT 1 FROM material_units u WHERE u.name=i.unit)
                ORDER BY 1
                """,r -> r.getString(1)),
            query(c,"SELECT id,coalesce(expense_id,income_id),expense_id IS NOT NULL,path,original_name FROM attachments ORDER BY id",
                r -> new Attachment(r.getLong(1),r.getLong(2),r.getBoolean(3),r.getString(4),r.getString(5)))));
    }
}
