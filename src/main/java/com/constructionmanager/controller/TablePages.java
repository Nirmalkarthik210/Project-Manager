package com.constructionmanager.controller;

import java.util.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Keeps the filtered dataset available for sorting and exporting across pages. */
final class TablePages<T> {
    static final int SIZE=100;
    private final TableView<T> table;
    private final List<T> source;
    private List<T> ordered;
    private final Label range=new Label();
    private final Button previous=new Button("Previous");
    private final Button next=new Button("Next");
    private int index;

    private TablePages(TableView<T> table) {
        this.table=table;
        source=List.copyOf(table.getItems());
        ordered=source;
        table.getProperties().put(TablePages.class,this);
        table.setSortPolicy(t -> {
            ordered=t.getComparator()==null?source:source.stream().sorted(t.getComparator()).toList();
            show(0);
            return true;
        });
        previous.setOnAction(e -> show(index-1));
        next.setOnAction(e -> show(index+1));
        show(0);
    }

    private void show(int page) {
        index=page;
        int start=page*SIZE,end=Math.min(start+SIZE,ordered.size());
        table.getSelectionModel().clearSelection();
        table.getItems().setAll(ordered.subList(start,end));
        table.scrollTo(0);
        previous.setDisable(start==0);
        next.setDisable(end==ordered.size());
        range.setText((start+1)+"–"+end+" of "+ordered.size());
    }

    static <T> Node wrap(TableView<T> table) {
        if (table.getItems().size()<=SIZE) return table;
        var pages=new TablePages<>(table);
        var bar=new HBox(12,pages.previous,pages.range,pages.next);
        bar.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        var pane=new VBox(6,table,bar);
        VBox.setVgrow(table,Priority.ALWAYS);
        VBox.setVgrow(pane,Priority.ALWAYS);
        pane.setMinHeight(0);
        table.setMinHeight(0);
        return pane;
    }

    @SuppressWarnings("unchecked")
    static <T> List<T> rows(TableView<T> table) {
        var pages=(TablePages<T>)table.getProperties().get(TablePages.class);
        return pages==null?table.getItems():pages.ordered;
    }
}
