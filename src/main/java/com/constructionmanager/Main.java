package com.constructionmanager;

import com.constructionmanager.database.AppPaths;
import javafx.application.Application;

public class Main {
    public static void main(String[] args) throws Exception {
        var paths = AppPaths.open();
        System.setProperty("construction.logs",paths.root().resolve("logs").toString());
        Application.launch(ProjectManagerApp.class,args);
    }
}
