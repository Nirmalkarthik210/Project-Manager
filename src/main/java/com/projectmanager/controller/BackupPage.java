package com.projectmanager.controller;

import com.projectmanager.service.Backups;
import java.nio.file.Path;
import java.util.List;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

final class BackupPage {
    @FXML private Label locationLabel,last;
    @FXML private ListView<String> history;
    @FXML private Button create,open,restore;
    @FXML private VBox preferences;

    void configure(Backups backups,Path location,Node controls,Runnable save,Runnable load) {
        preferences.getChildren().add(controls);
        locationLabel.setText("Current backup folder    "+location);
        create.setOnAction(e -> save.run());
        restore.setOnAction(e -> load.run());
        open.setOnAction(e -> {
            try { java.awt.Desktop.getDesktop().open(location.toFile()); }
            catch (Exception ex) { Dialogs.alert(Alert.AlertType.WARNING,"Cannot open the backup folder.").showAndWait(); }
        });
        var task=new Task<List<Backups.History>>() {
            @Override protected List<Backups.History> call() throws Exception {
                return backups.history(location);
            }
        };
        task.setOnSucceeded(e -> {
            var rows=task.getValue();
            last.setText(rows.isEmpty()?"No backups in this folder":"Last backup    "+rows.getFirst().created().withNano(0).toString().replace('T',' '));
            for (var row:rows) history.getItems().add((row.automatic()?"Automatic":"Manual")+"    "+row.file().getFileName());
        });
        task.setOnFailed(e -> last.setText("Backup folder unavailable"));
        Thread.ofVirtual().start(task);
    }
}
