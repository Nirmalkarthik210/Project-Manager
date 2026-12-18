package com.constructionmanager.report;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;

public final class PdfExport {
    private PdfExport() {}

    public static void save(ExcelReport data, Path destination) throws IOException {
        var fontPath = Path.of(System.getenv().getOrDefault("WINDIR","C:/Windows"),"Fonts","segoeui.ttf");
        var face = BaseFont.createFont(fontPath.toString(),BaseFont.IDENTITY_H,BaseFont.EMBEDDED);
        int size=data.headings().size()>10?7:9;
        var body = new Font(face,size);
        var heading = new Font(face,size,Font.BOLD,Color.WHITE);
        var page = data.headings().size()>6 ? PageSize.A4.rotate() : PageSize.A4;
        var temp = Files.createTempFile(destination.toAbsolutePath().getParent(),"report-",".pdf");
        try {
            try (var out = Files.newOutputStream(temp)) {
                var doc = new Document(page,32,32,30,42);
                var writer = PdfWriter.getInstance(doc,out);
                writer.setPageEvent(new PdfPageEventHelper() {
                    @Override public void onEndPage(PdfWriter w, Document d) {
                        ColumnText.showTextAligned(w.getDirectContent(),Element.ALIGN_RIGHT,
                            new Phrase("Page "+w.getPageNumber(),body),d.right(),20,0);
                    }
                });
                doc.open();
                try {
                    var profile=data.profile();
                    if (profile!=null) {
                        if (profile.logo()!=null && Files.isRegularFile(profile.logo())) {
                            var image=Image.getInstance(Files.readAllBytes(profile.logo()));
                            image.scaleToFit(105,42);
                            doc.add(image);
                        }
                        if (!profile.company().isBlank()) doc.add(new Paragraph(profile.company(),new Font(face,14,Font.BOLD,new Color(26,79,130))));
                        if (!profile.details().isBlank()) doc.add(new Paragraph(profile.details(),body));
                    }
                    doc.add(new Paragraph(data.title(),new Font(face,18,Font.BOLD)));
                    doc.add(new Paragraph(data.filters()+"   |   "+(profile==null?"Generated "+LocalDate.now():profile.stamp()),body));
                    var table = new PdfPTable(data.headings().size());
                    table.setWidthPercentage(100);
                    table.setSpacingBefore(15);
                    table.setHeaderRows(1);
                    table.setSplitLate(false);
                    for (String name:data.headings()) {
                        var cell = new PdfPCell(new Phrase(name,heading));
                        cell.setBackgroundColor(new Color(15,23,42));
                        cell.setPadding(5);
                        table.addCell(cell);
                    }
                    for (var row:data.rows()) {
                        for (int i=0;i<row.size();i++) {
                            Object value=row.get(i);
                            var cell = new PdfPCell(new Phrase(data.display(data.headings().get(i),value),body));
                            if (value instanceof BigDecimal) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                            cell.setPadding(4);
                            cell.setBorderColor(new Color(215,224,235));
                            table.addCell(cell);
                        }
                    }
                    doc.add(table);
                    for (var group:data.supplierTotals().entrySet())
                        doc.add(new Paragraph(group.getKey()+" subtotal    "+data.display("Amount",group.getValue()),body));
                    for (var group:data.projectTotals().entrySet()) {
                        var line=new java.util.StringJoiner("    ·    ");
                        group.getValue().forEach((key,n) -> line.add(key+" "+data.display(key,n)));
                        doc.add(new Paragraph(group.getKey()+" subtotal    "+line,body));
                    }
                    var sums=FinancialReports.sums(data.headings(),data.rows());
                    if (sums.isEmpty()) sums.put("Total",data.total());
                    doc.add(new Paragraph("Grand total",new Font(face,11,Font.BOLD)));
                    for (var sum:sums.entrySet())
                        doc.add(new Paragraph(sum.getKey()+"    "+data.display(sum.getKey(),sum.getValue()),
                            new Font(face,11,Font.BOLD)));
                } finally { doc.close(); }
            }
            Files.move(temp,destination,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
}
