package com.projectmanager.controller;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Shared layout for Projects, Expenses and Income. */
final class RecordsPage {
    @FXML private HBox actions,summary;
    @FXML private FlowPane filters;
    @FXML private StackPane records;

    void show(TableView<?> table,Node... options) {
        records.getChildren().setAll(TablePages.wrap(table));
        filters.getChildren().setAll(options);
    }

    void actions(Button... buttons) { actions.getChildren().addAll(buttons); }

    void totals(String text,Node exports) {
        summary.getChildren().setAll(new Label(text),exports);
        summary.setManaged(true);
        summary.setVisible(true);
    }
}
