package com.projectmanager.controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.*;

final class PageLoader {
    private PageLoader() {}

    static <T> T mount(VBox parent,String name,T controller) {
        var loader=new FXMLLoader(PageLoader.class.getResource("/fxml/"+name+".fxml"));
        loader.setController(controller);
        try {
            Region content=loader.load();
            VBox.setVgrow(content,Priority.ALWAYS);
            parent.getChildren().add(content);
            return controller;
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot load "+name,failure);
        }
    }
}
