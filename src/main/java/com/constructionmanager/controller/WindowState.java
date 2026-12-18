package com.constructionmanager.controller;

import java.nio.file.*;
import java.util.Properties;
import javafx.stage.*;
import javafx.geometry.Rectangle2D;
import org.slf4j.LoggerFactory;

/** Monitor coordinates belong to this device, outside restorable ledger data. */
public final class WindowState {
    private Rectangle2D normal;

    public void attach(Stage stage,Workspace workspace,Path root) {
        var file=root.resolve("config/window.properties");
        stage.setMinWidth(1024);
        stage.setMinHeight(640);
        boolean maximize=true;
        if (Files.isRegularFile(file)) {
            try (var in=Files.newInputStream(file)) {
                var p=new Properties();
                p.load(in);
                double x=Double.parseDouble(p.getProperty("x")), y=Double.parseDouble(p.getProperty("y"));
                double w=Double.parseDouble(p.getProperty("width")),h=Double.parseDouble(p.getProperty("height"));
                if (Double.isFinite(w) && Double.isFinite(h) && w>=1024 && h>=640) {
                    var screen=Screen.getScreensForRectangle(x,y,1,1).stream().findFirst().orElse(Screen.getPrimary());
                    var bounds=screen.getVisualBounds();
                    w=Math.min(w,bounds.getWidth());
                    h=Math.min(h,bounds.getHeight());
                    stage.setWidth(w);
                    stage.setHeight(h);
                    stage.setX(Math.clamp(x,bounds.getMinX(),bounds.getMaxX()-w));
                    stage.setY(Math.clamp(y,bounds.getMinY(),bounds.getMaxY()-h));
                    normal=new Rectangle2D(stage.getX(),stage.getY(),w,h);
                }
                workspace.setCollapsed(Boolean.parseBoolean(p.getProperty("collapsed")));
                maximize=Boolean.parseBoolean(p.getProperty("maximized"));
            } catch (Exception ex) { LoggerFactory.getLogger(getClass()).warn("Ignoring invalid window settings",ex); }
        }
        stage.setMaximized(maximize);
        javafx.beans.InvalidationListener capture=o -> {
            if (stage.isShowing() && !stage.isMaximized() && !stage.isIconified() && !stage.isFullScreen()
                    && stage.getWidth()>=1024 && stage.getHeight()>=640)
                normal=new Rectangle2D(stage.getX(),stage.getY(),stage.getWidth(),stage.getHeight());
        };
        stage.xProperty().addListener(capture);
        stage.yProperty().addListener(capture);
        stage.widthProperty().addListener(capture);
        stage.heightProperty().addListener(capture);
        stage.setOnCloseRequest(e -> {
            if (!workspace.allowLeave()) { e.consume(); return; }
            capture.invalidated(null);
            var bounds=normal==null?new Rectangle2D(0,0,1280,700):normal;
            var p=new Properties();
            p.setProperty("x",Double.toString(bounds.getMinX()));
            p.setProperty("y",Double.toString(bounds.getMinY()));
            p.setProperty("width",Double.toString(bounds.getWidth()));
            p.setProperty("height",Double.toString(bounds.getHeight()));
            p.setProperty("maximized",Boolean.toString(stage.isMaximized()));
            p.setProperty("collapsed",Boolean.toString(workspace.isCollapsed()));
            try (var out=Files.newOutputStream(file)) { p.store(out,"Window preferences"); }
            catch (Exception ex) { LoggerFactory.getLogger(getClass()).warn("Could not save window settings",ex); }
        });
    }
}
