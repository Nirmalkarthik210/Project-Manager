package com.constructionmanager.controller;

import com.constructionmanager.service.FinancialCalculationService.*;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.*;
import javafx.scene.paint.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import static java.math.BigDecimal.ZERO;

record DashboardCharts(List<Project> projects,List<Entry> entries,Period period,Function<BigDecimal,String> money) {
    Node build(int selection) {
        var income=new LinkedHashMap<String,BigDecimal>();
        var expenses=new LinkedHashMap<String,BigDecimal>();
        var names=new HashMap<Long,String>();
        for (var p:projects) names.put(p.id(),p.toString());
        if (selection==0) {
            var last=YearMonth.from(period.to().equals(LocalDate.MAX)?LocalDate.now():period.to());
            for (int i=11;i>=0;i--) {
                var month=last.minusMonths(i);
                if (!month.atEndOfMonth().isBefore(period.from())) income.put(month.toString(),ZERO);
            }
        } else if (selection==2) names.values().stream().sorted().forEach(name -> income.put(name,ZERO));
        for (var entry:entries) {
            if (!names.containsKey(entry.project()) || !period.includes(entry.date()) || entry.kind()==Kind.PAYMENT) continue;
            String key=switch(selection) {
                case 0 -> YearMonth.from(entry.date()).toString();
                case 1 -> entry.category();
                default -> names.get(entry.project());
            };
            if (selection==0 && !income.containsKey(key)) continue;
            (entry.kind()==Kind.EXPENSE?expenses:income).merge(key,entry.amount(),BigDecimal::add);
        }
        if (selection==1) return expenses.isEmpty()?new Label("No expenses in this period."):donut(expenses);
        if (expenses.isEmpty() && income.values().stream().allMatch(n -> n.signum()==0))
            return new Label(selection==0?"No activity in the displayed months.":"No income or expenses in this period.");
        var chart=new BarChart<String,Number>(new CategoryAxis(),new NumberAxis());
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCategoryGap(8);
        chart.setBarGap(2);
        chart.setMinHeight(0);
        var received=new XYChart.Series<String,Number>();
        var billed=new XYChart.Series<String,Number>();
        received.setName("Income");
        billed.setName("Expenses");
        income.forEach((key,value) -> {
            bar(received,key,value);
            bar(billed,key,expenses.getOrDefault(key,ZERO));
        });
        chart.getData().addAll(List.of(received,billed));
        if (selection==0) return chart;
        chart.setMinWidth(145.0*income.size());
        var scroll=new ScrollPane(chart);
        scroll.setFitToHeight(true);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(0);
        return scroll;
    }

    private void bar(XYChart.Series<String,Number> series,String key,BigDecimal value) {
        var point=new XYChart.Data<String,Number>(key,value);
        var bar=new StackPane();
        String text=key+" · "+series.getName()+"   "+money.apply(value);
        bar.setAccessibleText(text);
        Tooltip.install(bar,new Tooltip(text));
        point.setNode(bar);
        series.getData().add(point);
    }

    private Node donut(Map<String,BigDecimal> costs) {
        var total=costs.values().stream().reduce(ZERO,BigDecimal::add);
        var ring=new StackPane();
        ring.setMinSize(115,0);
        ring.setPrefWidth(180);
        var legend=new VBox(6);
        double start=90;
        int i=0;
        for (var item:costs.entrySet().stream().sorted(Map.Entry.<String,BigDecimal>comparingByValue().reversed()).toList()) {
            var percent=item.getValue().movePointRight(2).divide(total,1,RoundingMode.HALF_UP);
            String text=item.getKey()+"    "+percent+"%    "+money.apply(item.getValue());
            var color=Color.hsb((215+i++*137.5)%360,0.72,0.84);
            double sweep=360*item.getValue().doubleValue()/total.doubleValue();
            var slice=new Arc(0,0,1,1,start,-sweep);
            slice.setManaged(false);
            slice.setType(ArcType.OPEN);
            slice.setFill(null);
            slice.setStroke(color);
            slice.centerXProperty().bind(ring.widthProperty().divide(2));
            slice.centerYProperty().bind(ring.heightProperty().divide(2));
            var size=javafx.beans.binding.Bindings.min(ring.widthProperty(),ring.heightProperty());
            slice.radiusXProperty().bind(size.multiply(.36));
            slice.radiusYProperty().bind(size.multiply(.36));
            slice.strokeWidthProperty().bind(size.multiply(.19));
            Tooltip.install(slice,new Tooltip(text));
            ring.getChildren().add(slice);
            legend.getChildren().add(new Label(text,new Circle(5,color)));
            start-=sweep;
        }
        ring.getChildren().add(new Label("Expenses"));
        var scroll=new ScrollPane(legend);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(0);
        HBox.setHgrow(scroll,Priority.ALWAYS);
        return new HBox(16,ring,scroll);
    }
}
