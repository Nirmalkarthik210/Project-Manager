package com.constructionmanager;

import atlantafx.base.theme.PrimerLight;
import com.constructionmanager.controller.Workspace;
import com.constructionmanager.database.*;
import com.constructionmanager.repository.Ledger;
import com.constructionmanager.service.FinancialCalculationService;
import javafx.application.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.time.LocalDate;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    private static void checkExpenseDialog(Parent view) {
        var checked=new CompletableFuture<Void>();
        Platform.runLater(() -> {
            javafx.stage.Window popup=null;
            try {
                popup=javafx.stage.Window.getWindows().stream()
                    .filter(w -> w.getScene().getRoot() instanceof DialogPane).findFirst().orElseThrow();
                var pane=(DialogPane)popup.getScene().getRoot();
                pane.applyCss();
                pane.layout();
                assertTrue(pane.getStyleClass().contains("cm-dialog"));
                var scroll=(ScrollPane)pane.lookup(".form-scroll");
                assertTrue(scroll.getContent().getLayoutBounds().getWidth()<=scroll.getViewportBounds().getWidth()+1,
                    "Material fields should fit without horizontal scrolling");
                assertNotNull(pane.lookup(".line-total"));
                assertNotNull(pane.lookup(".remove-item"));
                ((Button)pane.lookup(".dialog-primary")).fire();
                assertTrue(pane.lookup(".validation-message").isManaged());
                checked.complete(null);
            } catch (Throwable e) { checked.completeExceptionally(e); }
            finally { if (popup!=null) popup.hide(); }
        });
        view.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
            .filter(b -> "+ Expense".equals(b.getText())).findFirst().orElseThrow().fire();
        assertTrue(checked.isDone());
        checked.join();
    }

    @Test void openMainWindow(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        var ledger = new Ledger(Database.start(new AppPaths(root)),new FinancialCalculationService(2));
        var amount=java.math.BigDecimal.TEN;
        long projectId=ledger.project(new FinancialCalculationService.Project(0,"P1","House","Client",amount,amount,"Planned",false));
        ledger.project(new FinancialCalculationService.Project(0,"P2","Shop","Client",amount,amount,"Planned",false));
        ledger.income(projectId,LocalDate.now(),1,amount,1,"","Deposit");
        ledger.expense(new Ledger.Invoice(projectId,LocalDate.now().minusDays(1),1,"Supplier","INV","",
            java.math.BigDecimal.ZERO,java.util.List.of(new FinancialCalculationService.Item(
                "Sand",java.math.BigDecimal.valueOf(2),"Tons",amount)),amount,1));
        var ready = new CompletableFuture<Void>();
        Platform.startup(() -> {
            try {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                var loader = new FXMLLoader(getClass().getResource("/fxml/workspace.fxml"));
                var workspace = new Workspace(ledger,new AppPaths(root));
                loader.setController(workspace);
                Parent view = loader.load();
                var scene = new Scene(view,1280,700);
                scene.getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
                var stage = new Stage();
                stage.setScene(scene);
                stage.show();
                assertNotNull(view.lookup("#nav"));
                assertEquals("Project Manager",((Label)view.lookup(".brand")).getText().replace('\n',' '));
                assertTrue(stage.isShowing());
                ((Label)view.lookup("#notice")).textProperty().addListener((obs,old,status) -> {
                    if (!status.equals("Ready")) return;
                    Platform.runLater(() -> {
                        try {
                            var nav = (VBox)view.lookup("#nav");
                            var toggle=(Button)view.lookup("#toggleNav");
                            toggle.fire();
                            assertTrue(workspace.isCollapsed());
                            assertEquals(ContentDisplay.GRAPHIC_ONLY,((Button)nav.getChildren().getFirst()).getContentDisplay());
                            toggle.fire();
                            assertFalse(workspace.isCollapsed());
                            com.constructionmanager.controller.WorkspaceChecks.pagination();
                            com.constructionmanager.controller.WorkspaceChecks.discardAndSave();
                            var from = (DatePicker)view.lookup("#from");
                            from.setValue(LocalDate.of(2026,2,1));
                            ((DatePicker)view.lookup("#to")).setValue(LocalDate.of(2026,1,1));
                            for (String name : new String[]{"Projects","Settings","Expenses","Backup & Restore","Income","Reports","Dashboard"}) {
                                nav.getChildren().stream().map(Button.class::cast)
                                    .filter(b -> name.equals(b.getText())).findFirst().orElseThrow().fire();
                                boolean operational = java.util.Set.of("Projects","Expenses","Income").contains(name);
                                for (String id : new String[]{"#businessHeader","#financeHeader","#filters"}) {
                                    assertEquals(operational,view.lookup(id).isVisible(),name);
                                    assertEquals(operational,view.lookup(id).isManaged(),name);
                                }
                                assertEquals(!operational,view.lookup("#pageHeading").isManaged(),name);
                                assertEquals(name.equals("Dashboard"),view.lookup("#dashboardControls").isManaged(),name);
                                if (name.equals("Settings") || name.equals("Backup & Restore"))
                                    assertFalse(view.lookup("#page").lookupAll(".button").isEmpty(),name);
                            }
                            assertEquals(LocalDate.of(2026,2,1),from.getValue());
                            assertNull(view.lookup("#scopeButton"));
                            var range=(ComboBox<?>)view.lookup("#dashboardPeriod");
                            range.getSelectionModel().select(range.getItems().indexOf("Today"));
                            assertEquals(LocalDate.now(),from.getValue());
                            assertEquals(1,((TableView<?>)view.lookup(".table-view")).getItems().size());
                            var projects=(ComboBox<?>)view.lookup("#dashboardProject");
                            projects.getSelectionModel().select(2);
                            assertTrue(((TableView<?>)view.lookup(".table-view")).getItems().isEmpty());
                            projects.getSelectionModel().selectFirst();
                            var term=(TextField)view.lookup("#dashboardSearch");
                            term.setText("missing");
                            assertTrue(((TableView<?>)view.lookup(".table-view")).getItems().isEmpty());
                            term.clear();
                            ((DatePicker)view.lookup("#dashboardFrom")).setValue(LocalDate.now().minusDays(3));
                            assertEquals("Custom range",range.getValue());
                            range.getSelectionModel().selectFirst();
                            assertNull(from.getValue());
                            assertNull(((DatePicker)view.lookup("#to")).getValue());
                            assertNull(view.lookup("#scopeButton"));
                            view.applyCss();
                            view.layout();
                            var charts=(ComboBox<?>)view.lookup("#dashboardChart");
                            assertEquals(12,((javafx.scene.chart.BarChart<?,?>)view.lookup(".bar-chart")).getData().getFirst().getData().size());
                            charts.getSelectionModel().select(1);
                            view.applyCss();
                            assertTrue(view.lookup("#dashboardPlot").lookupAll(".label").stream()
                                .anyMatch(n -> n instanceof Label l && l.getText().contains("100.0%")));
                            charts.getSelectionModel().select(2);
                            view.applyCss();
                            assertEquals(2,((javafx.scene.chart.BarChart<?,?>)view.lookup(".bar-chart")).getData().getFirst().getData().size());
                            var recent=(TableView<?>)view.lookup(".table-view");
                            assertTrue(recent.getItems().stream().anyMatch(item ->
                                "Partially paid".equals(recent.getColumns().getLast().getCellData(recent.getItems().indexOf(item)))));
                            nav.getChildren().stream().map(Button.class::cast)
                                .filter(b -> "Expenses".equals(b.getText())).findFirst().orElseThrow().fire();
                            view.applyCss();
                            var statuses=(ComboBox<?>)view.lookup("#filter-statuses");
                            statuses.getSelectionModel().select(statuses.getItems().indexOf("Paid"));
                            assertTrue(((TableView<?>)view.lookup(".table-view")).getItems().isEmpty());
                            view.applyCss();
                            statuses=(ComboBox<?>)view.lookup("#filter-statuses");
                            statuses.getSelectionModel().select(statuses.getItems().indexOf("Partially Paid"));
                            assertEquals(1,((TableView<?>)view.lookup(".table-view")).getItems().size());
                            assertNotNull(view.lookup("#filter-suppliers"));
                            checkExpenseDialog(view);
                            Application.setUserAgentStylesheet(new atlantafx.base.theme.PrimerDark().getUserAgentStylesheet());
                            checkExpenseDialog(view);
                            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                            nav.getChildren().stream().map(Button.class::cast)
                                .filter(b -> "Reports".equals(b.getText())).findFirst().orElseThrow().fire();
                            for (var type:com.constructionmanager.report.FinancialReports.Type.values()) {
                                view.applyCss();
                                var card=(Button)view.lookup("#report-"+type.name());
                                assertNotNull(card,type.title);
                                card.fire();
                                view.applyCss();
                                assertFalse(view.lookup("#businessHeader").isVisible());
                                assertNotNull(view.lookup("#scopeButton"),type.title);
                                assertNotNull(view.lookup("#printReport"),type.title);
                                assertNotNull(view.lookup(".table-view"),type.title);
                                view.lookupAll(".button").stream().filter(Button.class::isInstance)
                                    .map(Button.class::cast).filter(b -> "All reports".equals(b.getText()))
                                    .findFirst().orElseThrow().fire();
                            }
                            nav.getChildren().stream().map(Button.class::cast)
                                .filter(b -> "Projects".equals(b.getText())).findFirst().orElseThrow().fire();
                            view.applyCss();
                            var visibility=(ComboBox<?>)view.lookup("#projectVisibility");
                            visibility.getSelectionModel().select(visibility.getItems().indexOf("Archived"));
                            assertTrue(((TableView<?>)view.lookup(".table-view")).getItems().isEmpty());
                            view.applyCss();
                            ((ComboBox<?>)view.lookup("#projectVisibility")).getSelectionModel().selectFirst();
                            view.applyCss();
                            var list=(TableView<?>)view.lookup(".table-view");
                            assertEquals(2,list.getItems().size());
                            list.getSelectionModel().selectFirst();
                            view.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                                .filter(b -> "View details".equals(b.getText())).findFirst().orElseThrow().fire();
                            view.applyCss();
                            var tabs=(TabPane)view.lookup(".tab-pane");
                            assertEquals(5,tabs.getTabs().size());
                            assertEquals(1,((TableView<?>)tabs.getTabs().get(2).getContent()).getItems().size());
                            var overview=tabs.getTabs().getFirst().getContent();
                            assertEquals(1,((ProgressBar)overview.lookup(".progress-bar")).getProgress());
                            assertTrue(((Label)overview.lookup(".validation-message")).getText().startsWith("Over budget by 10"));
                            assertEquals(1,((TableView<?>)tabs.getTabs().get(3).getContent()).getItems().size());
                            assertEquals(1,((TableView<?>)tabs.getTabs().get(4).getContent()).getItems().size());
                            view.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                                .filter(b -> "Back to projects".equals(b.getText())).findFirst().orElseThrow().fire();
                            assertEquals(2,((TableView<?>)view.lookup(".table-view")).getItems().size());
                            ready.complete(null);
                        } catch (Throwable e) { ready.completeExceptionally(e); }
                        finally { stage.close(); }
                    });
                });
                workspace.refresh();
            } catch (Throwable e) { ready.completeExceptionally(e); }
        });
        try { ready.get(30,TimeUnit.SECONDS); }
        finally { Platform.exit(); }
    }
}

