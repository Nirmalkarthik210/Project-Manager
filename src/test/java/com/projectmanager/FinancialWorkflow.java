package com.projectmanager;

import com.projectmanager.controller.Workspace;
import com.projectmanager.database.*;
import com.projectmanager.repository.Ledger;
import com.projectmanager.report.ExcelReport;
import com.projectmanager.report.PdfExport;
import com.projectmanager.service.*;
import com.projectmanager.service.FinancialCalculationService.Entry;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

/** Runs on the existing JavaFX test thread with an independent ledger. */
final class FinancialWorkflow {
    private static Button button(Node parent,String text) {
        return parent.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
            .filter(b -> text.equals(b.getText())).findFirst().orElseThrow(()->new AssertionError(text));
    }

    private static Node field(Node parent,String caption) {
        return parent.lookupAll(".label").stream().filter(Label.class::isInstance).map(Label.class::cast)
            .filter(l -> caption.equals(l.getText()) && l.getLabelFor()!=null).map(Label::getLabelFor)
            .findFirst().orElseThrow(()->new AssertionError(caption));
    }

    private static void enter(Node parent,String caption,String value) {
        Node control=field(parent,caption);
        if (control instanceof ComboBox<?> combo) combo.getEditor().setText(value);
        else ((TextField)control).setText(value);
    }

    private static void await(Parent view,String status) {
        var notice=(Label)view.lookup("#notice");
        if (!status.equals(notice.getText())) {
            var timer=new javafx.animation.AnimationTimer() {
                final long deadline=System.nanoTime()+10_000_000_000L;
                public void handle(long now) {
                    if (status.equals(notice.getText()) || System.nanoTime()>deadline) {
                        stop();
                        Platform.runLater(()->Platform.exitNestedEventLoop(this,null));
                    }
                }
            };
            timer.start();
            Platform.enterNestedEventLoop(timer);
        }
        assertEquals(status,notice.getText());
        view.applyCss();
        view.layout();
    }

    private static void save(Parent view,String action,Consumer<DialogPane> fill) {
        Button open=button(view,action);
        assertFalse(open.isDisabled(),action);
        var result=new CompletableFuture<Void>();
        Platform.runLater(()->{
            Window window=null;
            try {
                window=Window.getWindows().stream().filter(w->w.getScene().getRoot() instanceof DialogPane)
                    .findFirst().orElseThrow();
                var pane=(DialogPane)window.getScene().getRoot();
                pane.applyCss();
                fill.accept(pane);
                ((Button)pane.lookup(".dialog-primary")).fire();
                assertFalse(window.isShowing(),()->((Label)pane.lookup(".validation-message")).getText());
                result.complete(null);
            } catch(Throwable e) {
                result.completeExceptionally(e);
                if (window!=null) window.hide();
            }
        });
        open.fire();
        assertTrue(result.isDone(),action);
        result.join();
        await(view,"Saved");
    }

    private static void item(Node row,String material,String qty,String unit,String rate) {
        enter(row,"Material",material);
        enter(row,"Quantity",qty);
        enter(row,"Unit",unit);
        enter(row,"Unit rate",rate);
    }

    private static void dashboard(Parent view,boolean paid) {
        var values=view.lookupAll(".metric").stream().map(VBox.class::cast)
            .collect(java.util.stream.Collectors.toMap(box->((Label)box.getChildren().getFirst()).getText().split(" ")[0],
                box->((Label)box.getChildren().get(1)).getText()));
        assertEquals("300,000.00",values.get("Income"));
        assertEquals("100,000.00",values.get("Expenses"));
        assertEquals("700,000.00",values.get("Client"));
        assertEquals(paid?"200,000.00":"220,000.00",values.get("Cash"));
        assertEquals(paid?"0.00":"20,000.00",values.get("Unpaid"));
        assertTrue(view.lookupAll(".label").stream().anyMatch(n->n instanceof Label l &&
            "Budget remaining   700,000.00".equals(l.getText())));
    }

    private static Parent open(Stage stage,AppPaths paths,Ledger ledger) throws Exception {
        var loader=new FXMLLoader(FinancialWorkflow.class.getResource("/fxml/workspace.fxml"));
        var workspace=new Workspace(ledger,paths);
        loader.setController(workspace);
        Parent view=loader.load();
        var scene=new Scene(view,1280,700);
        scene.getStylesheets().add(FinancialWorkflow.class.getResource("/css/app.css").toExternalForm());
        stage.setScene(scene);
        stage.show();
        workspace.refresh();
        await(view,"Ready");
        return view;
    }

    private static long renderTime(Parent view,Button action) {
        long start=System.nanoTime();
        action.fire();
        view.applyCss();
        view.layout();
        return (System.nanoTime()-start)/1_000_000;
    }

    static void largeWorkspace(Path root) throws Exception {
        var ledger=LargeLedgerTest.populate(root);
        var stage=new Stage();
        try {
            var view=open(stage,new AppPaths(root),ledger);
            var nav=view.lookup("#nav");
            for (int round=1;round<=3;round++) {
                long expenses=renderTime(view,button(nav,"Expenses"));
                assertEquals(100,((TableView<?>)view.lookup(".table-view")).getItems().size());
                renderTime(view,button(nav,"Reports"));
                long suppliers=renderTime(view,(Button)view.lookup("#report-MATERIAL"));
                assertEquals(20,((Pagination)view.lookup(".pagination")).getPageCount());
                assertEquals(10,view.lookupAll(".titled-pane").size());
                long dashboard=renderTime(view,button(nav,"Dashboard"));
                assertEquals(20,((TableView<?>)view.lookup(".table-view")).getItems().size());
                System.out.printf("JavaFX 40k round %d: expenses %d ms, suppliers %d ms, dashboard %d ms%n",
                    round,expenses,suppliers,dashboard);
            }
            // INV20000 falls outside the 20 most recent rows. Both the invoice and payment match.
            var search=(TextField)view.lookup("#dashboardSearch");
            search.setText("INV20000");
            assertEquals(2,((TableView<?>)view.lookup(".table-view")).getItems().size());
            search.clear();
            assertEquals(20,((TableView<?>)view.lookup(".table-view")).getItems().size());
        } finally { stage.close(); }
    }

    static void run(Path root) throws Exception {
        var paths=new AppPaths(root);
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments/expenses"));
        var calc=new FinancialCalculationService(2);
        var ledger=new Ledger(Database.start(paths),calc);
        var stage=new Stage();
        try {
            var view=open(stage,paths,ledger);
            save(view,"Add project",p->{
                enter(p,"Code *","DEMO");
                enter(p,"Project *","House");
                enter(p,"Client *","Sample Client");
                enter(p,"Contract value *","1000000");
                enter(p,"Budget *","800000");
            });
            save(view,"Add income",p->enter(p,"Amount *","300000"));
            save(view,"Add expense",p->{
                enter(p,"Supplier / Payee","ABC Traders");
                enter(p,"Invoice number","INV-1");
                button(p,"Add item").fire();
                var rows=((VBox)p.lookup(".invoice-items")).getChildren();
                item(rows.get(1),"Cement","100","Bags","350");
                item(rows.get(2),"Sand","10","Tons","2000");
                assertEquals("55000.00",((TextField)field(p,"Amount *")).getText());
                enter(p,"Paid *","35000");
            });
            save(view,"Add expense",p->{
                ((ComboBox<?>)field(p,"Category")).getSelectionModel().select(1);
                enter(p,"Amount *","45000");
                enter(p,"Paid *","45000");
            });
            dashboard(view,false);
            button(view.lookup("#nav"),"Expenses").fire();
            view.applyCss();
            var table=(TableView<?>)view.lookup(".table-view");
            assertEquals(2,table.getItems().size());
            var invoice=table.getItems().stream().map(Entry.class::cast)
                .filter(e->"INV-1".equals(e.reference())).findFirst().orElseThrow();
            table.getSelectionModel().select(table.getItems().indexOf(invoice));
            save(view,"Record payment",p->{
                assertEquals("20000.00",((TextField)field(p,"Payment *")).getText());
                enter(p,"Payment *","20001");
                ((Button)p.lookup(".dialog-primary")).fire();
                assertTrue(((Label)p.lookup(".validation-message")).getText().contains("exceeds"));
                enter(p,"Payment *","20000");
            });
            button(view.lookup("#nav"),"Dashboard").fire();
            dashboard(view,true);
            stage.close();
            Path pdf=root.resolve("INV-1.pdf");
            PdfExport.save(new ExcelReport("Invoice INV-1","ABC Traders",List.of("Material","Amount"),
                List.of(List.of("Cement",FinanceTest.n(35000)),List.of("Sand",FinanceTest.n(20000))),
                invoice.amount(),2),pdf);
            new Attachments(paths,ledger).save(invoice,null,pdf);
            var reopened=new Ledger(Database.start(paths),calc);
            dashboard(open(stage,paths,reopened),true);
            var data=reopened.snapshot();
            assertEquals(2,data.purchases().size());
            FinanceTest.check("55000",calc.invoice(data.purchases().stream().map(p->p.item()).toList()));
            stage.close();
            var archive=new Backups(paths,reopened.source()).create(root.resolve("backups"));
            var fresh=new AppPaths(root.resolve("fresh"));
            Files.createDirectories(fresh.root().resolve("database"));
            Files.createDirectories(fresh.root().resolve("attachments"));
            var copy=new Ledger(Database.start(fresh),calc);
            try (var staged=new Backups(fresh,copy.source()).inspect(archive)) {
                staged.restore();
            }
            var restored=copy.snapshot();
            assertEquals(data,restored);
            var link=restored.attachments().getFirst();
            assertTrue(link.belongsTo(invoice));
            var file=new Attachments(fresh,copy).file(link);
            assertEquals(-1L,Files.mismatch(pdf,file));
            var reader=new com.lowagie.text.pdf.PdfReader(java.nio.file.Files.readAllBytes(file));
            try {
                var text=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
                assertTrue(text.contains("INV-1") && text.contains("55000.00"));
            } finally { reader.close(); }
            dashboard(open(stage,fresh,copy),true);
        } finally { stage.close(); }
    }
}
