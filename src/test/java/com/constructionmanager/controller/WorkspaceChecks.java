package com.constructionmanager.controller;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.stage.Window;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

public final class WorkspaceChecks {
    public static void pagination() {
        var table=new TableView<Integer>();
        table.getItems().setAll(IntStream.range(0,205).boxed().toList());
        var column=new TableColumn<Integer,Integer>("Number");
        column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        table.getColumns().add(column);
        var pane=TablePages.wrap(table);
        assertEquals(100,table.getItems().size());
        var next=pane.lookupAll(".button").stream().map(Button.class::cast)
            .filter(b -> b.getText().equals("Next")).findFirst().orElseThrow();
        table.getSelectionModel().selectFirst();
        next.fire();
        assertTrue(table.getSelectionModel().isEmpty());
        assertEquals(100,table.getItems().getFirst());
        next.fire();
        assertEquals(5,table.getItems().size());
        assertTrue(next.isDisabled());
        column.setSortType(TableColumn.SortType.DESCENDING);
        table.getSortOrder().add(column);
        assertEquals(204,table.getItems().getFirst());
        assertEquals(205,TablePages.rows(table).size());
        assertEquals(0,TablePages.rows(table).getLast());
    }

    public static void discardAndSave() {
        var dialog=new Dialog<ButtonType>();
        var pane=dialog.getDialogPane();
        var field=new TextField("Original");
        pane.setContent(field);
        pane.getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        EditGuard.protect(dialog,field,ButtonType.OK);
        var prompted=new java.util.concurrent.atomic.AtomicBoolean();
        Platform.runLater(() -> {
            field.setText("Changed");
            Platform.runLater(() -> {
                for (var window:java.util.List.copyOf(Window.getWindows())) {
                    if (window.getScene().getRoot() instanceof DialogPane alert && alert!=pane) {
                        prompted.set(true);
                        ((Button)alert.lookupButton(ButtonType.CANCEL)).fire();
                    }
                }
            });
            ((Button)pane.lookupButton(ButtonType.CANCEL)).fire();
            if (dialog.isShowing()) {
                pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED,"","",KeyCode.S,false,true,false,false));
                if (dialog.isShowing()) dialog.hide();
            }
        });
        assertEquals(ButtonType.OK,dialog.showAndWait().orElse(null));
        assertTrue(prompted.get());
        assertEquals("Changed",field.getText());
    }
}
