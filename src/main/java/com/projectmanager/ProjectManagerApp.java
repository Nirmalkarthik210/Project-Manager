package com.projectmanager;

import atlantafx.base.theme.PrimerLight;
import com.projectmanager.database.*;
import com.projectmanager.repository.Ledger;
import com.projectmanager.controller.Workspace;
import com.projectmanager.controller.Dialogs;
import com.projectmanager.service.FinancialCalculationService;
import javafx.application.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.LoggerFactory;

public class ProjectManagerApp extends Application {
    private Ledger ledger;
    private Exception failure;
    private java.nio.channels.FileChannel lock;

    @Override public void init() {
        try {
            var paths = AppPaths.open();
            lock = java.nio.channels.FileChannel.open(paths.root().resolve("workspace.lock"),
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
            if (lock.tryLock()==null) throw new IllegalStateException("Workspace already open");
            com.projectmanager.service.Backups.recover(paths);
            var source = Database.start(paths);
            try (var c = source.getConnection(); var s = c.prepareStatement("SELECT value FROM settings WHERE key='scale'");
                 var r = s.executeQuery()) {
                if (!r.next()) throw new IllegalStateException("Missing currency precision");
                ledger = new Ledger(source,new FinancialCalculationService(r.getInt(1)));
            }
        } catch (Exception ex) {
            failure = ex;
        }
    }

    @Override public void start(Stage stage) {
        Thread.setDefaultUncaughtExceptionHandler((t,e) -> Platform.runLater(() -> error(e)));
        try {
            if (failure!=null) throw failure;
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            var loader = new FXMLLoader(getClass().getResource("/fxml/workspace.fxml"));
            var controller = new Workspace(ledger,AppPaths.open());
            loader.setController(controller);
            Parent root = loader.load();
            var scene = new Scene(root,1280,700);
            scene.getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            stage.setTitle("Project Manager");
            stage.getIcons().add(new javafx.scene.image.Image(getClass().getResource("/icons/project.png").toExternalForm()));
            stage.setScene(scene);
            new com.projectmanager.controller.WindowState().attach(stage,controller,AppPaths.open().root());
            stage.show();
            controller.open();
            LoggerFactory.getLogger(getClass()).info("Workspace opened");
        } catch (Exception e) {
            error(e);
            Platform.exit();
        }
    }

    @Override public void stop() throws Exception {
        if (lock!=null) lock.close();
    }

    private void error(Throwable e) {
        LoggerFactory.getLogger(getClass()).error("Application failure",e);
        Dialogs.alert(Alert.AlertType.ERROR,"Project Manager encountered an error. Check the application logs.").showAndWait();
    }
}
