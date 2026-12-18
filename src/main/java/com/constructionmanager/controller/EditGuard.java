package com.constructionmanager.controller;

import java.util.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.*;
import javafx.scene.layout.Pane;

/** Compare field values, including editable text and dynamically added invoice lines. */
final class EditGuard {
    private final Node content;
    private final List<Object> original;
    EditGuard(Node content) {
        this.content=content;
        original=values(content);
    }
    private static List<Object> values(Node node) {
        var result=new ArrayList<Object>();
        switch(node) {
            case TextInputControl text -> result.add(text.getText());
            case DatePicker date -> result.add(date.getEditor().getText());
            case ComboBox<?> box -> result.add(box.isEditable()?box.getEditor().getText():box.getValue());
            case CheckBox box -> result.add(box.isSelected());
            case Spinner<?> spinner -> result.add(spinner.getValue());
            case ImageView view -> result.add(view.getImage());
            case ScrollPane scroll -> result.addAll(values(scroll.getContent()));
            case Pane pane -> pane.getChildren().forEach(child -> result.addAll(values(child)));
            default -> { }
        }
        return result;
    }
    boolean allowDiscard() {
        if (content.getProperties().get(EditGuard.class) instanceof java.util.function.BooleanSupplier dirty)
            return !dirty.getAsBoolean() || confirm();
        return original.equals(values(content)) || confirm();
    }
    static boolean confirm() {
        return Dialogs.alert(Alert.AlertType.CONFIRMATION,"Discard unsaved changes?")
            .showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK;
    }

    static void protect(Dialog<ButtonType> dialog,Node fields,ButtonType save) {
        var pane=dialog.getDialogPane();
        var button=(Button)pane.lookupButton(save);
        dialog.setOnShown(e -> {
            var guard=new EditGuard(fields);
            dialog.setOnCloseRequest(event -> {
                if (dialog.getResult()!=save && !guard.allowDiscard()) event.consume();
            });
        });
        pane.addEventFilter(KeyEvent.KEY_PRESSED,e -> {
            if (e.isControlDown() && e.getCode()==KeyCode.S) {
                e.consume();
                if (pane.getScene().getFocusOwner() instanceof TextField) button.requestFocus();
                button.fire();
            }
        });
    }
}
