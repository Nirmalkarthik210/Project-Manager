package com.projectmanager.controller;

import com.projectmanager.report.FinancialReports.Type;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.javafx.FontIcon;

final class ReportCatalog {
    @FXML private GridPane grid;
    @FXML private Label empty;
    @FXML private TextField search;
    private final Consumer<Type> choose;

    ReportCatalog(Consumer<Type> choose) { this.choose=choose; }

    TextField search() { return search; }

    @FXML private void initialize() {
        search.textProperty().addListener((o,a,b) -> fill());
        fill();
    }

    private void fill() {
        grid.getChildren().clear();
        int index=0;
        for (var type:Type.values()) {
            if (!(type.title+" "+type.description).toLowerCase(Locale.ROOT)
                .contains(search.getText().strip().toLowerCase(Locale.ROOT))) continue;
            var button=new Button(type.title);
            button.setOnAction(e -> choose.accept(type));
            button.setId("report-"+type.name());
            var icon=FontIcon.of(org.kordamp.ikonli.feather.Feather.valueOf(type.icon.toUpperCase(Locale.ROOT).replace('-','_')),20,Color.DODGERBLUE);
            var heading=new Label(type.title);
            heading.getStyleClass().add("report-heading");
            var description=new Label(type.description);
            button.setPrefHeight(78);
            button.setMinHeight(78);
            button.setAccessibleText(type.title);
            button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            var labels=new VBox(3,heading,description);
            labels.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            var body=new HBox(14,icon,labels);
            body.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            button.setGraphic(body);
            button.setMaxWidth(Double.MAX_VALUE);
            button.getStyleClass().add("report-card");
            grid.add(button,index%2,index/2);
            index++;
        }
        empty.setVisible(index==0);
        empty.setManaged(index==0);
    }
}
