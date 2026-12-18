package com.constructionmanager.controller;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import javafx.stage.Window;

public final class Dialogs {
    private Dialogs() {}

    static double heightLimit(Dialog<?> dialog) {
        Window owner=dialog.getOwner();
        var screens=owner==null ? java.util.List.<Screen>of() :
            Screen.getScreensForRectangle(owner.getX(),owner.getY(),owner.getWidth(),owner.getHeight());
        var screen=screens.isEmpty()?Screen.getPrimary():screens.getFirst();
        return screen.getVisualBounds().getHeight()-76;
    }

    static void style(Dialog<?> dialog, String heading, Node body, double width) {
        if (dialog.getOwner()==null) {
            Window.getWindows().stream().filter(w -> w instanceof javafx.stage.Stage && w.isFocused())
                .findFirst().ifPresent(dialog::initOwner);
        }
        var pane=dialog.getDialogPane();
        pane.getStylesheets().add(Dialogs.class.getResource("/css/app.css").toExternalForm());
        pane.getStyleClass().add("cm-dialog");
        var title=new Label(heading);
        title.getStyleClass().add("dialog-heading");
        title.setWrapText(true);
        var layout=new VBox(14,title,body);
        layout.getStyleClass().add("dialog-body");
        VBox.setVgrow(body,Priority.ALWAYS);
        pane.setContent(layout);
        pane.setPrefWidth(width);
        pane.setMinWidth(Math.min(430,width));
        dialog.setResizable(true);
        for (var type:pane.getButtonTypes()) {
            var button=pane.lookupButton(type);
            if (type.getButtonData().isDefaultButton() || type==ButtonType.APPLY)
                button.getStyleClass().add("dialog-primary");
        }
    }

    public static Alert alert(Alert.AlertType type,String message) {
        var alert=new Alert(type);
        String title=switch(type) {
            case ERROR -> "Something went wrong";
            case WARNING -> "Check your selection";
            case CONFIRMATION -> "Confirm action";
            default -> "Project Manager";
        };
        alert.setTitle("Project Manager");
        alert.setHeaderText(null);
        alert.setGraphic(null);
        var label=new Label(message);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinHeight(Region.USE_PREF_SIZE);
        style(alert,title,label,460);
        alert.getDialogPane().getStyleClass().add("message-"+type.name().toLowerCase(java.util.Locale.ROOT));
        return alert;
    }
}
