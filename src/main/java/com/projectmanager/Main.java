package com.projectmanager;

import com.projectmanager.database.AppPaths;
import javafx.application.Application;

public class Main {
    public static void main(String[] args) throws Exception {
        var paths = AppPaths.open();
        System.setProperty("projectmanager.logs",paths.root().resolve("logs").toString());
        Application.launch(ProjectManagerApp.class,args);
    }
}
