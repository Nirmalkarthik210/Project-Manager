package com.projectmanager.controller;

import com.projectmanager.service.FinancialCalculationService;
import java.util.*;
import javafx.geometry.Side;
import javafx.scene.control.*;
import javafx.scene.input.*;

/** Search without changing the selection until the user chooses a match. */
final class Suggestions {
    private Suggestions() {}

    static String normalized(String value) {
        return FinancialCalculationService.clean(value).toLowerCase(Locale.ROOT);
    }

    static <T> void enable(ComboBox<T> box) {
        var popup=new ContextMenu();
        var typed=new StringBuilder();
        Runnable clear=()->{ typed.setLength(0); popup.hide(); };
        box.showingProperty().addListener((o,a,b)->clear.run());
        box.sceneProperty().addListener((o,a,b)->clear.run());
        box.valueProperty().addListener((o,a,b)->clear.run());
        Runnable update=()->{
            String query=normalized(box.isEditable()?box.getEditor().getText():typed.toString());
            popup.hide();
            if (query.isEmpty() || box.getScene()==null || box.isShowing()) return;
            popup.getItems().clear();
            for (T item:box.getItems()) {
                String label=item.toString();
                if (!normalized(label).contains(query)) continue;
                var option=new MenuItem(label);
                option.setMnemonicParsing(false);
                option.setOnAction(e->{
                    clear.run();
                    box.getSelectionModel().select(item);
                    if (box.isEditable()) {
                        box.getEditor().setText(label);
                        box.getEditor().positionCaret(label.length());
                    }
                });
                popup.getItems().add(option);
                if (popup.getItems().size()==8) break;
            }
            if (popup.getItems().isEmpty() && !box.isEditable()) {
                var empty=new MenuItem("No matches for "+typed);
                empty.setDisable(true);
                popup.getItems().add(empty);
            }
            if (!popup.getItems().isEmpty()) popup.show(box,Side.BOTTOM,0,0);
        };
        if (box.isEditable()) {
            box.getEditor().textProperty().addListener((o,a,b)->{
                if (box.isFocused() && !Objects.equals(b,box.getValue())) update.run();
                else popup.hide();
            });
        } else {
            box.setAccessibleHelp("Type to find a match. Press Escape to clear.");
            box.addEventFilter(KeyEvent.KEY_TYPED,e->{
                String text=e.getCharacter();
                if (box.isShowing() || e.isShortcutDown() || e.isAltDown() || text.isEmpty()
                        || Character.isISOControl(text.charAt(0))) return;
                typed.append(text);
                update.run();
                e.consume();
            });
        }
        box.focusedProperty().addListener((o,a,b)->{ if (!b) clear.run(); });
        box.addEventFilter(KeyEvent.KEY_PRESSED,e->{
            if (e.getCode()==KeyCode.ESCAPE && (popup.isShowing() || !typed.isEmpty())) {
                clear.run();
                e.consume();
            } else if (e.getCode()==KeyCode.BACK_SPACE && !typed.isEmpty()) {
                typed.deleteCharAt(typed.length()-1);
                update.run();
                e.consume();
            } else if (e.getCode()==KeyCode.ENTER && popup.isShowing() && !box.isEditable()
                    && !popup.getItems().getFirst().isDisable()) {
                popup.getItems().getFirst().fire();
                e.consume();
            }
        });
    }
}
