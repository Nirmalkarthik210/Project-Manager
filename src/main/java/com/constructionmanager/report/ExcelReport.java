package com.constructionmanager.report;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;

public record ExcelReport(String title, String filters, List<String> headings, List<List<Object>> rows,
                          BigDecimal total, int scale,ReportProfile profile) {
    public ExcelReport(String title,String filters,List<String> headings,List<List<Object>> rows,BigDecimal total,int scale) {
        this(title,filters,headings,rows,total,scale,null);
    }

    public String display(String column,Object value) {
        if (value==null) return "";
        if (value instanceof LocalDate date && profile!=null) return profile.date(date);
        if (value instanceof BigDecimal n) {
            if (List.of("Quantity","Rate","Weighted rate").contains(column)) return n.toPlainString();
            return profile==null?n.setScale(scale).toPlainString():profile.money(n,scale);
        }
        return value.toString();
    }

    private void banner(XSSFSheet sheet,int row,String text,CellStyle style) {
        var line=sheet.createRow(row);
        var cell=line.createCell(0);
        cell.setCellValue(text);
        cell.setCellStyle(style);
        line.setHeightInPoints(20*(1+text.length()/Math.max(1,18*headings.size())));
        if (headings.size()>1) sheet.addMergedRegion(new CellRangeAddress(row,row,0,headings.size()-1));
    }
    public java.util.Map<String,BigDecimal> supplierTotals() {
        var subtotals=new java.util.TreeMap<String,BigDecimal>(String.CASE_INSENSITIVE_ORDER);
        int supplier=headings.indexOf("Supplier"), amount=headings.indexOf("Amount");
        if (supplier<0 || amount<0 || !headings.contains("Material")) return subtotals;
        for (var row:rows) subtotals.merge(row.get(supplier).toString(),(BigDecimal)row.get(amount),BigDecimal::add);
        return subtotals;
    }

    public java.util.Map<String,java.util.Map<String,BigDecimal>> projectTotals() {
        int index=headings.indexOf("Project");
        if (index<0 || !headings.contains("Date") || headings.contains("Material")) return java.util.Map.of();
        var groups=rows.stream().collect(java.util.stream.Collectors.groupingBy(
            row -> row.get(index).toString(),java.util.TreeMap::new,java.util.stream.Collectors.toList()));
        var totals=new java.util.LinkedHashMap<String,java.util.Map<String,BigDecimal>>();
        if (groups.size()>1) groups.forEach((project,values) -> totals.put(project,FinancialReports.sums(headings,values)));
        return totals;
    }

    public void save(Path file) throws IOException {
        Path temp = Files.createTempFile(file.toAbsolutePath().getParent(),"export-",".xlsx");
        try {
            try (var book = new XSSFWorkbook(); var out = Files.newOutputStream(temp)) {
                var sheet = book.createSheet("Report");
                var heading = book.createCellStyle();
                heading.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
                heading.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                var font = book.createFont();
                font.setBold(true);
                font.setColor(IndexedColors.WHITE.getIndex());
                heading.setFont(font);
                var date = book.createCellStyle();
                date.setDataFormat(book.createDataFormat().getFormat(profile==null?"yyyy-mm-dd":profile.datePattern().toLowerCase(java.util.Locale.ROOT)));
                var money = book.createCellStyle();
                String prefix=profile==null || profile.symbol().isBlank()?"":"\""+profile.symbol().replace("\"","")+" \"";
                money.setDataFormat(book.createDataFormat().getFormat(prefix+"#,##0"+(scale==0?"":"."+"0".repeat(scale))));
                var info=book.createCellStyle();
                info.setWrapText(true);
                int top=0;
                if (profile!=null) {
                    if (!profile.company().isBlank()) banner(sheet,top++,profile.company(),heading);
                    if (!profile.details().isBlank()) banner(sheet,top++,profile.details(),info);
                    banner(sheet,top++,profile.stamp(),info);
                }
                banner(sheet,top++,title,heading);
                banner(sheet,top++,filters,info);
                var header = sheet.createRow(top);
                for (int i=0;i<headings.size();i++) {
                    var cell = header.createCell(i);
                    cell.setCellStyle(heading);
                    cell.setCellValue(headings.get(i));
                    sheet.setColumnWidth(i,22*256);
                }
                int index = top+1;
                for (var values : rows) {
                    var row = sheet.createRow(index++);
                    for (int i=0;i<values.size();i++) {
                        var cell = row.createCell(i);
                        switch (values.get(i)) {
                            case LocalDate d -> { cell.setCellValue(d); cell.setCellStyle(date); }
                            case BigDecimal n -> decimal(cell,n,List.of("Quantity","Rate","Weighted rate").contains(headings.get(i)) ? null : money);
                            case null -> cell.setBlank();
                            default -> cell.setCellValue(values.get(i).toString());
                        }
                    }
                }
                sheet.createFreezePane(0,top+1);
                sheet.setAutoFilter(new CellRangeAddress(top,index-1,0,headings.size()-1));
                for (var group:supplierTotals().entrySet()) {
                    var subtotal=sheet.createRow(index++);
                    subtotal.createCell(0).setCellValue(group.getKey()+" subtotal");
                    decimal(subtotal.createCell(headings.indexOf("Amount")),group.getValue(),money);
                }
                for (var group:projectTotals().entrySet()) {
                    var subtotal=sheet.createRow(index++);
                    subtotal.createCell(0).setCellValue(group.getKey()+" subtotal");
                    for (var sum:group.getValue().entrySet())
                        decimal(subtotal.createCell(headings.indexOf(sum.getKey())),sum.getValue(),money);
                }
                var footer = sheet.createRow(index);
                footer.createCell(0).setCellValue("Grand total");
                for (var sum:FinancialReports.sums(headings,rows).entrySet())
                    decimal(footer.createCell(headings.indexOf(sum.getKey())),sum.getValue(),money);
                if (rows.isEmpty() && headings.contains("Amount"))
                    decimal(footer.createCell(headings.indexOf("Amount")),total,money);
                book.write(out);
            }
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    private static void decimal(XSSFCell cell, BigDecimal n, CellStyle style) throws IOException {
        if (n.stripTrailingZeros().precision()>15)
            throw new IOException("Value exceeds Excel numeric precision");
        cell.setCellValue(0);
        cell.getCTCell().setV(n.toPlainString());
        if (style!=null) cell.setCellStyle(style);
    }
}
