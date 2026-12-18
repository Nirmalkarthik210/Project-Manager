package com.constructionmanager.repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public record Settings(DataSource source) {
    public enum Group {
        EXPENSE("Expense categories","expense_categories"), INCOME("Income types","income_types"),
        METHOD("Payment methods","payment_methods"), UNIT("Material units","material_units");
        final String label,table;
        Group(String label,String table) { this.label=label; this.table=table; }
        public String toString() { return label; }
    }
    public record Choice(long id,String name,boolean archived,boolean contract) {
        public String toString() { return name+(archived?" (archived)":""); }
    }
    public record State(Map<String,String> values,Map<Group,List<Choice>> groups) {
        public String get(String key,String fallback) { return values.getOrDefault(key,fallback); }
        public boolean enabled(String key) { return Boolean.parseBoolean(get(key,"false")); }
    }

    public State load() throws SQLException {
        var values=new HashMap<String,String>();
        var groups=new EnumMap<Group,List<Choice>>(Group.class);
        try (var c=source.getConnection();var s=c.createStatement()) {
            try (var r=s.executeQuery("SELECT key,value FROM settings")) {
                while (r.next()) values.put(r.getString(1),r.getString(2));
            }
            for (var group:Group.values()) {
                var choices=new ArrayList<Choice>();
                try (var r=s.executeQuery("SELECT * FROM "+group.table+" ORDER BY archived,name")) {
                    while (r.next()) choices.add(new Choice(r.getLong("id"),r.getString("name"),
                        r.getBoolean("archived"),group==Group.INCOME && r.getBoolean("contract")));
                }
                groups.put(group,List.copyOf(choices));
            }
        }
        return new State(Map.copyOf(values),Map.copyOf(groups));
    }

    public void save(Map<String,String> values) throws SQLException {
        try (var c=source.getConnection()) {
            c.setAutoCommit(false);
            try (var s=c.prepareStatement("INSERT INTO settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value")) {
                if (values.containsKey("scale")) {
                    int scale=Integer.parseInt(values.get("scale"));
                    if (scale<0 || scale>6) throw new IllegalArgumentException("Invalid precision");
                    try (var check=c.prepareStatement("SELECT 1 FROM projects WHERE ?<>(SELECT value FROM settings WHERE key='scale') LIMIT 1")) {
                        check.setString(1,values.get("scale"));
                        try (var r=check.executeQuery()) {
                            if (r.next()) throw new IllegalArgumentException("Precision is locked while projects exist.");
                        }
                    }
                }
                for (var entry:values.entrySet()) {
                    s.setString(1,entry.getKey());
                    s.setString(2,entry.getValue());
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }

    public void update(Group group,Choice item) throws SQLException {
        String name=item.name().strip();
        if (name.isBlank()) throw new IllegalArgumentException("Enter a name.");
        boolean add=item.id()==0, income=group==Group.INCOME;
        String sql=add?"INSERT INTO "+group.table+"(name,archived"+(income?",contract":"")+") VALUES(?,?"+(income?",?":"")+")":
            "UPDATE "+group.table+" SET name=?,archived=?"+(income?",contract=?":"")+" WHERE id=?";
        try (var c=source.getConnection();var s=c.prepareStatement(sql)) {
            if (item.archived()) {
                try (var check=c.prepareStatement("SELECT 1 FROM "+group.table+" WHERE archived=0 AND id<>? LIMIT 1")) {
                    check.setLong(1,item.id());
                    try (var r=check.executeQuery()) {
                        if (!r.next()) throw new IllegalArgumentException("Keep at least one active option.");
                    }
                }
            }
            s.setString(1,name);
            s.setBoolean(2,item.archived());
            if (income) s.setBoolean(3,item.contract());
            if (!add) s.setLong(income?4:3,item.id());
            if (s.executeUpdate()!=1) throw new SQLException("Option no longer exists");
        }
    }
}
