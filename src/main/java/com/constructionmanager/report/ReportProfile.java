package com.constructionmanager.report;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public record ReportProfile(String company,String details,Path logo,String symbol,String numbers,
                            String datePattern,LocalDateTime generated) {
    public static ReportProfile from(Map<String,String> settings,Path root) {
        String name=settings.getOrDefault("logo","");
        Path logo=name.matches("[a-f0-9-]{36}[.]png")?root.resolve("attachments/company").resolve(name):null;
        var details=List.of("address","phone","email","tax").stream()
            .filter(k -> !settings.getOrDefault(k,"").isBlank())
            .map(k -> (k.equals("tax")?"Tax ID ":"")+settings.get(k)).collect(Collectors.joining("   ·   "));
        String symbol=settings.getOrDefault("symbol","");
        return new ReportProfile(settings.getOrDefault("company",""),details,logo,
            symbol.isBlank()?settings.getOrDefault("currency",""):symbol,settings.getOrDefault("numbers","1,234.56"),
            settings.getOrDefault("dateFormat","yyyy-MM-dd"),LocalDateTime.now());
    }

    public String date(LocalDate d) { return d.format(DateTimeFormatter.ofPattern(datePattern)); }
    public String stamp() { return "Generated "+date(generated.toLocalDate())+" "+generated.format(DateTimeFormatter.ofPattern("HH:mm")); }
    public String money(BigDecimal value,int scale) {
        Locale locale=switch(numbers) {
            case "1.234,56" -> Locale.GERMANY;
            case "1 234,56" -> Locale.FRANCE;
            default -> Locale.US;
        };
        return (symbol.isBlank()?"":symbol+" ")+String.format(locale,"%,."+scale+"f",value);
    }
}
