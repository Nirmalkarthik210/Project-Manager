package com.projectmanager.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;

final class SettingsPage {
    @FXML private TabPane tabs;
    @FXML private Button backup;

    TabPane configure(SettingsView view,Runnable showBackups) {
        view.populate(tabs);
        backup.setOnAction(e -> showBackups.run());
        return tabs;
    }
}
