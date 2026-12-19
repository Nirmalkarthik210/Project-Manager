package com.projectmanager.controller;

import com.projectmanager.service.FinancialCalculationService.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.javafx.FontIcon;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.*;

final class DashboardPage {
    @FXML private GridPane grid;
    @FXML private FlowPane toolbar;
    @FXML private Button project,expense,income,reports;
    @FXML private HBox chartBar;
    @FXML private ComboBox<String> dashboardChart;
    @FXML private StackPane dashboardPlot,recent;
    @FXML private Label heading;

    void actions(Runnable create,Runnable spend,Runnable receive,Runnable browse) {
        project.setOnAction(e -> create.run());
        expense.setOnAction(e -> spend.run());
        income.setOnAction(e -> receive.run());
        reports.setOnAction(e -> browse.run());
    }

    private void metric(GridPane grid,int i,String name,String value,String color) {
        var label = new Label(value);
        label.getStyleClass().addAll("value",color);
        var icon=org.kordamp.ikonli.feather.Feather.valueOf(List.of("BRIEFCASE","ACTIVITY","FILE_TEXT","ARROW_DOWN_LEFT",
            "ARROW_UP_RIGHT","TRENDING_UP","USERS","CLOCK").get(i));
        var caption=new Label(name,FontIcon.of(icon,14,Color.DODGERBLUE));
        var hint=new Label(List.of("Including archived","In progress","Selected projects","Contract and other",
            "Invoices issued","Income less payments","Due through end date","Due through end date").get(i));
        hint.getStyleClass().add("metric-hint");
        label.setTooltip(new Tooltip(name+"   "+value));
        var box = new VBox(2,caption,label,hint);
        box.setMinWidth(0);
        box.getStyleClass().add("metric");
        grid.add(box,i%4,i/4);
    }
    void show(List<Project> projects,Summary totals,TableView<Entry> table,Function<BigDecimal,String> format) {
        metric(grid,0,"Projects",""+projects.size(),"neutral");
        metric(grid,1,"Active",""+projects.stream().filter(p -> !p.archived() && p.state()==ProjectStatus.IN_PROGRESS).count(),"neutral");
        metric(grid,2,"Contract value",format.apply(projects.stream().map(Project::contract).reduce(BigDecimal.ZERO,BigDecimal::add)),"neutral");
        metric(grid,3,"Income · period",format.apply(totals.income()),"positive");
        metric(grid,4,"Expenses · period",format.apply(totals.expenses()),"negative");
        metric(grid,5,"Cash flow · period",format.apply(totals.cashFlow()),totals.cashFlow().signum()<0?"negative":"positive");
        metric(grid,6,"Client balance",format.apply(totals.clientBalance()),"pending");
        metric(grid,7,"Unpaid expenses",format.apply(totals.outstanding()),"pending");
        toolbar.getChildren().add(new Label("Budget remaining   "+format.apply(totals.remaining())));
        if (totals.credit().signum()>0) toolbar.getChildren().add(new Label("Client credit   "+format.apply(totals.credit())));
        heading.setText(projects.isEmpty()?"Add a project to start recording transactions.":"Recent transactions · selected period");
        recent.getChildren().setAll(table);
    }

    void charts(List<Project> projects,List<Entry> activity,Period period,Function<BigDecimal,String> format,
                int initial,IntConsumer selected) {
        for (var node:List.of(chartBar,dashboardPlot)) {
            node.setVisible(!projects.isEmpty());
            node.setManaged(!projects.isEmpty());
        }
        if (!projects.isEmpty()) {
            var chooser=dashboardChart;
            chooser.getItems().addAll("Monthly · up to 12 months","Expense breakdown","Project comparison");
            chooser.getSelectionModel().select(initial);
            var key=new Label("Income",new javafx.scene.shape.Circle(5,Color.web("#16a34a")));
            var cost=new Label("Expenses",new javafx.scene.shape.Circle(5,Color.web("#dc2626")));
            var legend=new HBox(14,key,cost);
            legend.visibleProperty().bind(chooser.getSelectionModel().selectedIndexProperty().isNotEqualTo(1));
            var charts=new DashboardCharts(projects,activity,period,format);
            chartBar.getChildren().add(legend);
            dashboardPlot.getChildren().setAll(charts.build(initial));
            chooser.setOnAction(e -> {
                int chartSelection=chooser.getSelectionModel().getSelectedIndex();
                selected.accept(chartSelection);
                dashboardPlot.getChildren().setAll(charts.build(chartSelection));
            });
        }
    }
}
