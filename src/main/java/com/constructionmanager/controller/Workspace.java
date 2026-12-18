package com.constructionmanager.controller;

import com.constructionmanager.repository.Ledger;
import com.constructionmanager.repository.Settings;
import com.constructionmanager.service.FinancialCalculationService;
import com.constructionmanager.database.AppPaths;
import com.constructionmanager.service.Backups;
import java.nio.file.Path;
import com.constructionmanager.report.ExcelReport;
import com.constructionmanager.report.ReportProfile;
import com.constructionmanager.report.FinancialReports;
import com.constructionmanager.report.FinancialReports.Type;
import javafx.stage.FileChooser;
import com.constructionmanager.service.FinancialCalculationService.*;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.chart.*;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.javafx.FontIcon;
import org.slf4j.LoggerFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.*;

public final class Workspace {
    @FXML private BorderPane root;
    @FXML private VBox nav, page;
    @FXML private VBox sidebar;
    @FXML private Button toggleNav;
    @FXML private Label footer;
    @FXML private ProgressIndicator busy;
    private EditGuard edits;
    private boolean collapsed;
    private javafx.scene.Node settingsFields;
    @FXML private HBox businessHeader, financeHeader, filters, dashboardControls;
    @FXML private Label title, pageHeading, today, notice,brand;
    @FXML private TextField search, dashboardSearch;
    @FXML private DatePicker from, to, dashboardFrom, dashboardTo;
    @FXML private ComboBox<Project> filter, dashboardProject;
    @FXML private ComboBox<String> dashboardPeriod;
    private Ledger ledger;
    private final Settings settingsStore;
    private Settings.State preferences;
    private boolean opening;
    private int settingsTab;
    private Ledger.Snapshot data;
    private final Project all = new Project(0,"","All Projects","",BigDecimal.ZERO,BigDecimal.ZERO,"",false);
    private Forms forms;
    private boolean updating;
    private boolean summary;
    private Type reportType;
    private ReportProfile profile;
    private Button printButton;
    private final Map<String,String> reportFilters=new LinkedHashMap<>();
    private String supplierFilter, materialFilter;
    private String projectStatus, visibility;
    private final Map<String,String> transactionFilters=new LinkedHashMap<>();
    private Long previousProject;
    private int detailTab;
    private TextField reportSearch;
    private static final Set<String> OPERATIONS=Set.of("Projects","Expenses","Income");

    private final AppPaths paths;
    private final Backups backups;
    private final com.constructionmanager.service.Attachments attachments;
    private Path folder;
    public Workspace(Ledger ledger,AppPaths paths) {
        this.paths = paths;
        settingsStore=new Settings(ledger.source());
        folder = paths.root().resolve("backups");
        backups = new Backups(paths,ledger.source());
        this.ledger = ledger;
        attachments=new com.constructionmanager.service.Attachments(paths,ledger);
        forms = new Forms(ledger,this::run,"yyyy-MM-dd");
    }

    @FXML private void initialize() {
        busy.visibleProperty().bind(root.disableProperty());
        busy.managedProperty().bind(busy.visibleProperty());
        toggleNav.setGraphic(FontIcon.of(org.kordamp.ikonli.feather.Feather.MENU,17,Color.WHITE));
        setCollapsed(false);
        businessHeader.managedProperty().bind(businessHeader.visibleProperty());
        financeHeader.visibleProperty().bind(businessHeader.visibleProperty());
        pageHeading.textProperty().bind(title.textProperty());
        pageHeading.visibleProperty().bind(businessHeader.visibleProperty().not());
        pageHeading.managedProperty().bind(pageHeading.visibleProperty());
        financeHeader.managedProperty().bind(financeHeader.visibleProperty());
        filters.visibleProperty().bind(financeHeader.visibleProperty());
        filters.managedProperty().bind(financeHeader.visibleProperty());
        dashboardControls.visibleProperty().bind(title.textProperty().isEqualTo("Dashboard"));
        dashboardControls.managedProperty().bind(dashboardControls.visibleProperty());
        dashboardProject.setItems(filter.getItems());
        dashboardProject.valueProperty().bindBidirectional(filter.valueProperty());
        dashboardSearch.textProperty().bindBidirectional(search.textProperty());
        dashboardFrom.valueProperty().bindBidirectional(from.valueProperty());
        dashboardTo.valueProperty().bindBidirectional(to.valueProperty());
        dashboardPeriod.getItems().addAll("All time","Today","This week","This month","Last month","This year","Last year","Custom range");
        dashboardPeriod.setValue("All time");
        dashboardPeriod.getItems().addAll("This financial year","Last financial year");
        dashboardPeriod.setOnAction(e -> applyPeriod());
        today.setText(LocalDate.now().toString());
        navigation("Dashboard","grid");
        navigation("Projects","briefcase");
        navigation("Expenses","arrow-up-right");
        navigation("Income","arrow-down-left");
        navigation("Reports","bar-chart-2");
        navigation("Settings","settings");
        navigation("Backup & Restore","archive");
        navigate("Dashboard");
        filter.valueProperty().addListener((o,a,b) -> render());
        search.textProperty().addListener((o,a,b) -> render());
        from.valueProperty().addListener((o,a,b) -> datesChanged());
        to.valueProperty().addListener((o,a,b) -> datesChanged());
        root.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED,e -> {
            if (!e.isControlDown() || data==null) return;
            if (e.getCode()==javafx.scene.input.KeyCode.S && settingsFields!=null) {
                if (settingsFields.lookup("#saveSettings") instanceof Button save) save.fire();
                e.consume();
                return;
            }
            if (dashboardControls.isVisible()) {
                switch (e.getCode()) {
                    case N -> forms.project(null);
                    case E -> expense();
                    case I -> income();
                    case F -> dashboardSearch.requestFocus();
                    default -> { return; }
                }
                e.consume();
                return;
            }
            if (e.getCode()==javafx.scene.input.KeyCode.P && printButton!=null) {
                printButton.fire();
                e.consume();
                return;
            }
            if (!businessHeader.isVisible()) {
                if (e.getCode()==javafx.scene.input.KeyCode.F) {
                    if (title.getText().equals("Reports") && reportType==null && reportSearch!=null) reportSearch.requestFocus();
                    else if (dashboardControls.isVisible()) dashboardSearch.requestFocus();
                    else if (reportType!=null) scopeDialog();
                    else return;
                    e.consume();
                }
                return;
            }
            switch (e.getCode()) {
                case N -> forms.project(null);
                case E -> expense();
                case I -> income();
                case F -> search.requestFocus();
                default -> { return; }
            }
            e.consume();
        });
    }

    private void datesChanged() {
        if (updating) return;
        updating=true;
        try {
            dashboardPeriod.setValue(from.getValue()==null && to.getValue()==null?"All time":"Custom range");
        } finally { updating=false; }
        render();
    }

    private void applyPeriod() {
        if (updating) return;
        var now=LocalDate.now();
        var month=now.withDayOfMonth(1);
        var year=now.withDayOfYear(1);
        var monday=now.with(java.time.DayOfWeek.MONDAY);
        LocalDate start=null,end=null;
        switch (dashboardPeriod.getValue()) {
            case "This financial year","Last financial year" -> {
                var first=year.withMonth(Integer.parseInt(preferences.get("yearStart","1")));
                if (first.isAfter(now)) first=first.minusYears(1);
                start=dashboardPeriod.getValue().startsWith("Last")?first.minusYears(1):first;
                end=start.plusYears(1).minusDays(1);
            }
            case "Today" -> { start=now; end=now; }
            case "This week" -> { start=monday; end=monday.plusDays(6); }
            case "This month" -> { start=month; end=month.plusMonths(1).minusDays(1); }
            case "Last month" -> { start=month.minusMonths(1); end=month.minusDays(1); }
            case "This year" -> { start=year; end=year.plusYears(1).minusDays(1); }
            case "Last year" -> { start=year.minusYears(1); end=year.minusDays(1); }
            case "Custom range" -> { dashboardFrom.requestFocus(); return; }
            case "All time" -> { }
            default -> throw new IllegalStateException("Unknown date range");
        }
        updating=true;
        try {
            from.setValue(start);
            to.setValue(end);
        } finally { updating=false; }
        render();
    }

    private void navigation(String name,String icon) {
        var button = action(name,() -> navigate(name));
        button.setTooltip(new Tooltip(name));
        button.setAccessibleText(name);
        button.setGraphic(FontIcon.of(org.kordamp.ikonli.feather.Feather.valueOf(icon.toUpperCase(Locale.ROOT).replace('-','_')),17,Color.WHITE));
        button.setMaxWidth(Double.MAX_VALUE);
        nav.getChildren().add(button);
    }

    @FXML private void toggleNavigation() { setCollapsed(!collapsed); }

    public boolean isCollapsed() { return collapsed; }
    public void setCollapsed(boolean value) {
        collapsed=value;
        sidebar.setPrefWidth(value?72:212);
        for (var node:List.of(brand,footer)) {
            node.setVisible(!value);
            node.setManaged(!value);
        }
        toggleNav.setText(value?"Expand":"Collapse");
        toggleNav.setTooltip(new Tooltip(value?"Expand navigation":"Collapse navigation"));
        for (var node:sidebar.lookupAll(".button")) if (node instanceof Button button)
            button.setContentDisplay(value?ContentDisplay.GRAPHIC_ONLY:ContentDisplay.LEFT);
    }

    public boolean allowLeave() { return edits==null || edits.allowDiscard(); }

    private void navigate(String name) {
        if (!allowLeave()) return;
        transactionFilters.clear();
        previousProject=null;
        search.setDisable(false);
        reportType=null;
        reportFilters.clear();
        title.setText(name);
        businessHeader.setVisible(OPERATIONS.contains(name));
        reportSearch=null;
        for (var node : nav.getChildren()) {
            node.getStyleClass().remove("selected");
            if (((Button)node).getText().equals(name)) node.getStyleClass().add("selected");
        }
        search.clear();
        render();
    }

    interface Change { void save() throws Exception; }
    public void refresh() { run(null); }
    public void open() { opening=true; refresh(); }
    private void run(Change change) {
        run(change,change==null?"Ready":"Saved");
    }
    private void run(Change change,String success) {
        root.setDisable(true);
        notice.setText(change==null ? "Loading records…" : "Saving…");
        var completed = new java.util.concurrent.atomic.AtomicBoolean();
        var message=new java.util.concurrent.atomic.AtomicReference<>(success);
        var task = new Task<Ledger.Snapshot>() {
            Settings.State state;
            Ledger current;
            @Override protected Ledger.Snapshot call() throws Exception {
                if (change!=null) {
                    try { change.save(); }
                    catch (com.constructionmanager.service.Attachments.CleanupFailure ex) {
                        LoggerFactory.getLogger(getClass()).warn(ex.getMessage(),ex);
                        message.set(ex.getMessage());
                    }
                    completed.set(true);
                }
                state=settingsStore.load();
                current=new Ledger(ledger.source(),new FinancialCalculationService(Integer.parseInt(state.get("scale","2"))));
                if (opening && state.enabled("automatic")) {
                    try {
                        var location=Path.of(state.get("backupFolder",folder.toString()));
                        var saved=backups.automatic(location,java.time.LocalDateTime.now(),
                            state.get("frequency","Daily").equals("Weekly")?7:1,Integer.parseInt(state.get("retention","30")));
                        if (saved.isPresent()) message.set("Automatic backup created");
                    } catch (Exception ex) {
                        LoggerFactory.getLogger(getClass()).warn("Automatic backup failed",ex);
                        message.set("Automatic backup failed. Check Backup & Restore.");
                    }
                }
                return current.snapshot();
            }
        };
        task.setOnSucceeded(e -> {
            updating = true;
            var old = filter.getValue();
            boolean first=preferences==null;
            preferences=task.state;
            ledger=task.current;
            String pattern=preferences.get("dateFormat","yyyy-MM-dd");
            forms=new Forms(ledger,this::run,pattern);
            for (var picker:List.of(from,to,dashboardFrom,dashboardTo)) Forms.format(picker,pattern);
            String logo=preferences.get("logo","");
            brand.setGraphic(null);
            if (logo.matches("[a-f0-9-]{36}[.]png")) {
                var file=paths.root().resolve("attachments/company").resolve(logo);
                var image=new javafx.scene.image.Image(file.toUri().toString(),42,42,true,true);
                if (!image.isError()) brand.setGraphic(new javafx.scene.image.ImageView(image));
            }
            brand.setTooltip(new Tooltip(preferences.get("company","Project Manager")));
            folder=Path.of(preferences.get("backupFolder",paths.root().resolve("backups").toString()));
            String theme=preferences.get("theme","Light").equals("Dark")?
                new atlantafx.base.theme.PrimerDark().getUserAgentStylesheet():
                new atlantafx.base.theme.PrimerLight().getUserAgentStylesheet();
            if (!theme.equals(javafx.application.Application.getUserAgentStylesheet()))
                javafx.application.Application.setUserAgentStylesheet(theme);
            today.setText(formatDate(LocalDate.now()));
            data = task.getValue();
            filter.getItems().setAll(all);
            filter.getItems().addAll(data.projects());
            long selectedId=first?Long.parseLong(preferences.get("defaultProject","0")):old==null?0:old.id();
            filter.setValue(data.projects().stream().filter(p -> p.id()==selectedId && (!first || !p.archived())).findFirst().orElse(all));
            updating = false;
            root.setDisable(false);
            notice.setText(message.get());
            render();
            boolean showSetup=opening && !preferences.enabled("setup") && data.projects().isEmpty();
            opening=false;
            if (showSetup) setup();
        });
        task.setOnFailed(e -> {
            root.setDisable(false);
            LoggerFactory.getLogger(getClass()).error("Ledger action failed",task.getException());
            if (task.getException() instanceof java.util.concurrent.CancellationException) {
                notice.setText("Restore cancelled");
                return;
            }
            notice.setText(completed.get() ? "Operation completed, but refresh failed. Reload before making changes." :
                "Could not complete the operation. Check the records before retrying.");
            if (completed.get()) data=null;
            if (data==null) page.getChildren().setAll(action("Reload",this::refresh));
            Dialogs.alert(Alert.AlertType.ERROR,notice.getText()).showAndWait();
        });
        Thread.ofPlatform().name("ledger").start(task);
    }

    @FXML private void reset() {
        transactionFilters.clear();
        projectStatus=null;
        visibility=null;
        reportFilters.clear();
        supplierFilter=null;
        materialFilter=null;
        search.clear();
        from.setValue(null);
        to.setValue(null);
        filter.setValue(all);
        render();
    }
    @FXML private void expense() { if (data!=null) forms.transaction(data,filter.getValue(),false); }
    @FXML private void income() { if (data!=null) forms.transaction(data,filter.getValue(),true); }

    private static Button action(String label,Runnable body) {
        var b = new Button(label);
        b.setOnAction(e -> body.run());
        return b;
    }
    private boolean selected(long id) { return filter.getValue()==all || filter.getValue().id()==id; }
    private boolean matches(Object value) {
        return value.toString().toLowerCase(Locale.ROOT).contains(search.getText().strip().toLowerCase(Locale.ROOT));
    }
    private String project(long id) {
        return data.projects().stream().filter(p -> p.id()==id).findFirst().orElseThrow().name();
    }
    private String formatDate(LocalDate date) {
        return date.format(java.time.format.DateTimeFormatter.ofPattern(preferences.get("dateFormat","yyyy-MM-dd")));
    }
    private String amount(BigDecimal n) {
        return profile.money(n,ledger.calc().scale());
    }

    private void render() {
        if (updating || data==null) return;
        edits=null;
        settingsFields=null;
        printButton=null;
        notice.setGraphic(null);
        page.getStyleClass().remove("dashboard");
        if (title.getText().equals("Dashboard")) page.getStyleClass().add("dashboard");
        profile=ReportProfile.from(preferences.values(),paths.root());
        page.getChildren().clear();
        switch (title.getText()) {
            case "Backup & Restore" -> backupPage();
            case "Settings" -> settings();
            default -> renderFinancialPage();
        }
        for (var child:page.getChildren())
            if (child instanceof HBox) child.getStyleClass().add("actions");
    }

    private void renderFinancialPage() {
        if (filter.getValue()==null) return;
        if (filter.getValue()==all) previousProject=null;
        search.setDisable(previousProject!=null);
        boolean catalog=title.getText().equals("Reports") && reportType==null;
        boolean asOf=reportType!=null && reportType.cumulative();
        if (catalog) { reportCatalog(); return; }
        var start = asOf?LocalDate.MIN:Objects.requireNonNullElse(from.getValue(),LocalDate.MIN);
        var end = Objects.requireNonNullElse(to.getValue(),LocalDate.MAX);
        if (start.isAfter(end)) {
            if (reportType!=null) page.getChildren().add(action("All reports",() -> chooseReport(null)));
            if (reportType!=null) page.getChildren().add(scopeButton());
            page.getChildren().add(new Label("The start date must be on or before the end date."));
            return;
        }
        var period = new Period(start,end);
        var projects = data.projects().stream().filter(p -> selected(p.id())).toList();
        if (title.getText().equals("Projects")) {
            if (previousProject!=null) projectDetails(filter.getValue(),period);
            else projects(projects,period);
            return;
        }
        if (reportType!=null) { reportPage(projects,period); return; }
        var entries = data.entries().stream().filter(e -> selected(e.project()) && period.includes(e.date()))
            .filter(e -> !title.getText().equals("Dashboard") || matches(e.date()+" "+project(e.project())+" "+
                e.category()+" "+e.party()+" "+e.reference()+" "+e.description()+" "+e.amount())).toList();
        switch (title.getText()) {
            case "Expenses" -> transactions(entries.stream().filter(e -> e.kind()==Kind.EXPENSE).toList(),true,end);
            case "Income" -> transactions(entries.stream().filter(e -> e.kind()==Kind.CONTRACT || e.kind()==Kind.OTHER).toList(),false,end);
            default -> dashboard(projects,period,entries);
        }
    }

    private Button scopeButton() {
        var button=action("Filters",this::scopeDialog);
        button.setId("scopeButton");
        String scope=filter.getValue().toString();
        if (from.getValue()!=null && (reportType==null || !reportType.cumulative())) scope+=" · From "+from.getValue();
        if (to.getValue()!=null) scope+=" · Through "+to.getValue();
        if (!search.getText().isBlank()) scope+=" · "+search.getText();
        if (filter.getValue()!=all || from.getValue()!=null || to.getValue()!=null || !search.getText().isBlank())
            button.setText("Filters · "+scope);
        button.setMaxWidth(245);
        button.setTooltip(new Tooltip(scope));
        return button;
    }

    private void scopeDialog() {
        var dialog=new Dialog<ButtonType>();
        dialog.initOwner(root.getScene().getWindow());
        dialog.setTitle(reportType.title+" filters");
        var project=new ComboBox<Project>();
        project.getItems().setAll(filter.getItems());
        project.setValue(filter.getValue());
        project.setMaxWidth(Double.MAX_VALUE);
        var start=new DatePicker(from.getValue());
        var end=new DatePicker(to.getValue());
        Forms.format(start,preferences.get("dateFormat","yyyy-MM-dd"));
        Forms.format(end,preferences.get("dateFormat","yyyy-MM-dd"));
        boolean cumulative=reportType!=null && reportType.cumulative();
        var term=new TextField(search.getText());
        var fields=new VBox(12,new VBox(5,new Label("Project"),project));
        var dates=new HBox(12);
        for (var picker:cumulative?List.of(end):List.of(start,end)) {
            var group=new VBox(5,new Label(picker==start?"From":"Through"),picker);
            picker.setMaxWidth(Double.MAX_VALUE);
            group.setPrefWidth(190);
            HBox.setHgrow(group,Priority.ALWAYS);
            dates.getChildren().add(group);
        }
        fields.getChildren().addAll(dates,new VBox(5,new Label("Search report"),term));
        var clear=new ButtonType("Reset filters",ButtonBar.ButtonData.OTHER);
        dialog.getDialogPane().getButtonTypes().setAll(clear,ButtonType.APPLY,ButtonType.CANCEL);
        Dialogs.style(dialog,dialog.getTitle(),fields,510);
        var choice=dialog.showAndWait().orElse(ButtonType.CANCEL);
        if (choice==clear) { reset(); return; }
        if (choice!=ButtonType.APPLY) return;
        updating=true;
        try {
            filter.setValue(project.getValue());
            if ((!cumulative && !Objects.equals(from.getValue(),start.getValue())) || !Objects.equals(to.getValue(),end.getValue()))
                dashboardPeriod.setValue((cumulative?from.getValue():start.getValue())==null && end.getValue()==null?"All time":"Custom range");
            if (!cumulative) from.setValue(start.getValue());
            to.setValue(end.getValue());
            search.setText(term.getText());
        } finally { updating=false; }
        render();
    }

    private void chooseReport(Type type) {
        reportFilters.clear();
        supplierFilter=null;
        materialFilter=null;
        reportType=type;
        if (search.getText().isEmpty()) render(); else search.clear();
    }

    private void reportCatalog() {
        reportSearch=new TextField(reportSearch==null?"":reportSearch.getText());
        reportSearch.setPromptText("Find a report");
        page.getChildren().add(reportSearch);
        var grid=new GridPane(12,12);
        for (int i=0;i<2;i++) {
            var column=new ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        var empty=new Label("No matching reports");
        reportSearch.textProperty().addListener((o,a,b) -> fillCatalog(grid,empty));
        fillCatalog(grid,empty);
        var scroll=new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("form-scroll");
        VBox.setVgrow(scroll,Priority.ALWAYS);
        page.getChildren().addAll(empty,scroll);
    }

    private void fillCatalog(GridPane grid,Label empty) {
        grid.getChildren().clear();
        int index=0;
        for (var type:Type.values()) {
            if (!(type.title+" "+type.description).toLowerCase(Locale.ROOT)
                .contains(reportSearch.getText().strip().toLowerCase(Locale.ROOT))) continue;
            var button=action(type.title,() -> chooseReport(type));
            button.setId("report-"+type.name());
            var icon=FontIcon.of(org.kordamp.ikonli.feather.Feather.valueOf(type.icon.toUpperCase(Locale.ROOT).replace('-','_')),20,Color.DODGERBLUE);
            var heading=new Label(type.title);
            heading.getStyleClass().add("report-heading");
            var description=new Label(type.description);
            button.setPrefHeight(78);
            button.setMinHeight(78);
            button.setAccessibleText(type.title);
            button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            var labels=new VBox(3,heading,description);
            labels.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            var body=new HBox(14,icon,labels);
            body.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            button.setGraphic(body);
            button.setMaxWidth(Double.MAX_VALUE);
            button.getStyleClass().add("report-card");
            grid.add(button,index%2,index/2);
            index++;
        }
        empty.setVisible(index==0);
        empty.setManaged(index==0);
    }

    private void reportPage(List<Project> projects,Period period) {
        var heading=new Label(reportType.title);
        heading.getStyleClass().add("report-heading");
        var bar=new FlowPane(12,5,action("All reports",() -> chooseReport(null)),heading,scopeButton(),action("Reset filters",this::reset));
        page.getChildren().add(bar);
        var info=new Label(java.util.stream.Stream.of(profile.company(),profile.details(),profile.stamp(),exportScope())
            .filter(s -> !s.isBlank()).collect(java.util.stream.Collectors.joining("    ·    ")));
        info.setWrapText(true);
        info.setMinHeight(Region.USE_PREF_SIZE);
        info.getStyleClass().add("report-info");
        page.getChildren().add(info);
        if (reportType.cumulative()) bar.getChildren().add(new Label("All records through the end date"));
        if (reportType==Type.PROJECT) bar.getChildren().add(new Label("Budget left and margin are cumulative"));
        if (reportType==Type.MATERIAL) { materials(period); return; }
        var full=new FinancialReports(ledger.calc()).build(reportType,data,projects,period,search.getText());
        var selectors=new FlowPane(10,6);
        for (var name:List.of("Category","Supplier","Status","Income type","Method")) {
            int index=full.columns().indexOf(name);
            if (index<0) continue;
            var options=full.rows().stream().map(row -> row.get(index).toString()).filter(s -> !s.isBlank()).toList();
            selectors.getChildren().add(selector("All · "+name,options,reportFilters.get(name),value -> {
                if (value==null) reportFilters.remove(name); else reportFilters.put(name,value);
            }));
        }
        if (!selectors.getChildren().isEmpty()) page.getChildren().add(selectors);
        var selectedRows=full.rows().stream().filter(row -> reportFilters.entrySet().stream().allMatch(f ->
            f.getValue().equalsIgnoreCase(row.get(full.columns().indexOf(f.getKey())).toString()))).toList();
        var result=new FinancialReports.Result(full.columns(),selectedRows,full.primary());
        var table=table(result.rows());
        for (int i=0;i<result.columns().size();i++) {
            int index=i;
            col(table,result.columns().get(i),row -> row.get(index));
        }
        var totals=new FlowPane(18,5);
        result.totals().forEach((key,value) -> totals.getChildren().add(new Label(key+"   "+amount(value))));
        if (result.rows().isEmpty()) totals.getChildren().add(new Label(result.primary()+"   "+amount(BigDecimal.ZERO)));
        page.getChildren().addAll(totals,export(table,result.total()));
    }

    private SettingsView settingsView() {
        return new SettingsView(paths,preferences,settingsStore,backups,folder,data.projects(),all,this::run);
    }

    private void setup() {
        settingsView().setup(root.getScene().getWindow());
    }

    private void settings() {
        var tabs=settingsView().tabs();
        tabs.getSelectionModel().select(settingsTab);
        settingsFields=((ScrollPane)tabs.getSelectionModel().getSelectedItem().getContent()).getContent();
        edits=new EditGuard(settingsFields);
        tabs.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
            if (b.intValue()<0 || settingsTab==b.intValue()) return;
            if (!allowLeave()) {
                javafx.application.Platform.runLater(() -> tabs.getSelectionModel().select(settingsTab));
                return;
            }
            settingsTab=b.intValue();
            render();
        });
        VBox.setVgrow(tabs,Priority.ALWAYS);
        page.getChildren().addAll(tabs,action("Backup & Restore",() -> navigate("Backup & Restore")));
    }

    private void backupPage() {
        var last=new Label("Checking backup history…");
        var history=new ListView<String>();
        history.setMinHeight(70);
        VBox.setVgrow(history,Priority.ALWAYS);
        var location=folder;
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
        settingsFields=settingsView().backupControls();
        edits=new EditGuard(settingsFields);
        page.getChildren().addAll(new Label("Current backup folder    "+folder),
            new FlowPane(10,6,action("Create backup",() -> {
                if (allowLeave()) run(() -> backups.create(folder),"Backup created in "+folder);
            }),action("Open folder",() -> {
                try { java.awt.Desktop.getDesktop().open(folder.toFile()); }
                catch (Exception ex) { Dialogs.alert(Alert.AlertType.WARNING,"Cannot open the backup folder.").showAndWait(); }
            }),action("Restore backup",() -> { if (allowLeave()) restore(); })),settingsFields,last,history);
    }

    private void restore() {
        var chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Backup","*.zip"));
        var file = chooser.showOpenDialog(root.getScene().getWindow());
        if (file==null) return;
        run(() -> {
            try (var staged=backups.inspect(file.toPath())) {
                var confirm = new java.util.concurrent.FutureTask<Boolean>(() ->
                    Dialogs.alert(Alert.AlertType.CONFIRMATION,staged.description()+"\nReplace the current database and attachments? A safety backup will be created first.")
                        .showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK);
                javafx.application.Platform.runLater(confirm);
                if (!confirm.get()) throw new java.util.concurrent.CancellationException();
                staged.restore();
            }
        },"Backup restored");
    }

    private <T> TableView<T> table(List<T> rows) {
        var table = createTable(rows);
        page.getChildren().add(reportType==Type.MATERIAL?table:TablePages.wrap(table));
        return table;
    }

    private <T> TableView<T> createTable(List<T> rows) {
        var table = new TableView<T>();
        table.getItems().addAll(rows);
        table.setPlaceholder(new Label("No matching records"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setMinWidth(0);
        table.widthProperty().addListener((o,a,b) -> {
            double min = table.getColumns().stream().mapToDouble(TableColumn::getMinWidth).sum();
            table.setColumnResizePolicy(b.doubleValue()<min+20 ?
                TableView.UNCONSTRAINED_RESIZE_POLICY : TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        });
        VBox.setVgrow(table,Priority.ALWAYS);
        return table;
    }
    private <T,V> void col(TableView<T> table,String name,Function<T,V> get) {
        var column = new TableColumn<T,V>(name);
        column.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(V value,boolean empty) {
                super.updateItem(value,empty);
                setText(empty || value==null?null:value instanceof LocalDate date?formatDate(date):
                    value instanceof BigDecimal n && !Set.of("Quantity","Rate","Weighted rate").contains(name)?
                    amount(n):value.toString());
            }
        });
        column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(get.apply(c.getValue())));
        column.setMinWidth(switch(name) {
            case "Paid","Due","Type","Unit" -> 68;
            case "Status","Date","Description","Weighted rate","Client balance" -> 98;
            default -> 86;
        });
        column.setPrefWidth(120);
        table.getColumns().add(column);
    }
    private static <T> Button onRow(String name,TableView<T> table,Consumer<T> use) {
        var b = action(name,() -> use.accept(table.getSelectionModel().getSelectedItem()));
        b.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        return b;
    }
    private void projects(List<Project> projects,Period period) {
        var rows=projects.stream().filter(p -> matches(p+" "+p.client()+" "+p.status()))
            .filter(p -> projectStatus==null || projectStatus.equals(p.status()))
            .filter(p -> visibility==null || p.archived()==visibility.equals("Archived")).toList();
        var table = table(rows);
        var grouped=data.entries().stream().collect(java.util.stream.Collectors.groupingBy(Entry::project));
        var totals = new HashMap<Long,Summary>();
        for (var p : rows) totals.put(p.id(),ledger.calc().summarize(List.of(p),grouped.getOrDefault(p.id(),List.of()),period));
        col(table,"Code",Project::code);
        col(table,"Project",Project::name);
        col(table,"Client",Project::client);
        col(table,"Contract",Project::contract);
        col(table,"Income",p -> totals.get(p.id()).income());
        col(table,"Expenses",p -> totals.get(p.id()).expenses());
        col(table,"Client balance",p -> totals.get(p.id()).clientBalance());
        col(table,"Credit",p -> totals.get(p.id()).credit());
        col(table,"Budget left",p -> totals.get(p.id()).remaining());
        col(table,"Status",Project::status);
        col(table,"Visibility",p -> p.archived()?"Archived":"Active");
        var status=selector("All statuses",List.of("Planned","In Progress","On Hold","Completed","Cancelled"),
            projectStatus,v -> projectStatus=v);
        status.setId("projectStatus");
        var archive=selector("All projects",List.of("Active","Archived"),visibility,v -> visibility=v);
        archive.setId("projectVisibility");
        var controls=new FlowPane(10,6,status,archive,export(table,
            rows.stream().map(Project::contract).reduce(BigDecimal.ZERO,BigDecimal::add)));
        page.getChildren().add(0,controls);
        page.getChildren().add(0,new HBox(10,action("Add project",() -> forms.project(null)),
            onRow("Edit project",table,forms::project),onRow("Delete project",table,p -> {
                if (data.entries().stream().anyMatch(e -> e.project()==p.id())) {
                    Dialogs.alert(Alert.AlertType.INFORMATION,"This project has financial records. Archive it instead.").showAndWait();
                } else if (confirmed("Delete project "+p+"?")) run(() -> ledger.removeProject(p.id()));
            }),onRow("View details",table,p -> {
                previousProject=filter.getValue().id();
                detailTab=0;
                filter.setValue(p);
                render();
            })));
    }

    private void projectDetails(Project p,Period period) {
        var back=action("Back to projects",() -> {
            var original=data.projects().stream().filter(row -> row.id()==previousProject).findFirst().orElse(all);
            previousProject=null;
            filter.setValue(original);
            render();
        });
        var tabs=new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs,Priority.ALWAYS);
        tabs.setMinHeight(0);
        tabs.setMinWidth(0);
        var reports=new FinancialReports(ledger.calc());
        var overview=new Tab("Overview",overview(p,period));
        tabs.getTabs().add(overview);
        for (var type:List.of(Type.EXPENSE,Type.INCOME,Type.MATERIAL,Type.OUTSTANDING)) {
            if (type==Type.MATERIAL) {
                var lines=createTable(data.purchases().stream()
                    .filter(line -> line.project()==p.id() && period.includes(line.date())).toList());
                col(lines,"Date",Purchase::date);
                col(lines,"Supplier",Purchase::supplier);
                col(lines,"Invoice",Purchase::invoice);
                col(lines,"Material",line -> line.item().material());
                col(lines,"Quantity",line -> line.item().quantity());
                col(lines,"Unit",line -> line.item().unit());
                col(lines,"Rate",line -> line.item().rate());
                col(lines,"Amount",line -> ledger.calc().line(line.item()));
                tabs.getTabs().add(new Tab("Material Purchases Report",TablePages.wrap(lines)));
                continue;
            }
            var result=reports.build(type,data,List.of(p),period,"");
            var table=createTable(result.rows());
            for (int i=0;i<result.columns().size();i++) {
                int index=i;
                col(table,result.columns().get(i),row -> row.get(index));
            }
            tabs.getTabs().add(new Tab(type==Type.EXPENSE?"Expenses":type==Type.INCOME?"Income":"Outstanding Payments",TablePages.wrap(table)));
        }
        tabs.getSelectionModel().select(detailTab);
        tabs.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> detailTab=b.intValue());
        page.getChildren().addAll(new HBox(12,back,new Label(p.toString()),action("Edit project",() -> forms.project(p))),tabs);
    }

    private ScrollPane overview(Project p,Period period) {
        var s=ledger.calc().summarize(List.of(p),data.entries(),period);
        var d=p.details();
        var body=new VBox(10);
        body.setStyle("-fx-padding: 14;");
        var bar=new ProgressBar(s.utilization()==null?0:Math.min(1,s.utilization().doubleValue()/100));
        bar.setMaxWidth(Double.MAX_VALUE);
        body.getChildren().addAll(new Label("Budget utilization    "+
            (s.utilization()==null?"No budget set":s.utilization()+"%")),bar);
        if (s.remaining().signum()<0) {
            var warning=new Label("Over budget by "+amount(s.remaining().negate()));
            warning.getStyleClass().add("validation-message");
            body.getChildren().add(warning);
        }
        body.getChildren().addAll(new Label("Selected period"),
            new FlowPane(22,8,new Label("Income received   "+amount(s.income())),
                new Label("Expenses   "+amount(s.expenses())),new Label("Expenses paid   "+amount(s.paid())),
                new Label("Net cash flow   "+amount(s.cashFlow()))),
            new Label(period.to().equals(LocalDate.MAX)?"Balances to date":"Balances through "+period.to()),
            new FlowPane(22,8,new Label("Contract   "+amount(p.contract())),new Label("Estimated budget   "+amount(p.budget())),
                new Label("Outstanding expenses   "+amount(s.outstanding())),new Label("Client balance   "+amount(s.clientBalance())),
                new Label("Credit   "+amount(s.credit())),new Label("Budget remaining   "+amount(s.remaining()))),
            new Separator());
        var info=new Label(p.status()+(p.archived()?" (Archived)":"")+"    ·    "+p.client()+"    "+d.phone()+
            "\nAddress    "+d.address()+"\nSite    "+d.site()+"\nStart    "+Objects.toString(d.start(),"—")+
            "    Expected finish    "+Objects.toString(d.expected(),"—")+"    Actual finish    "+Objects.toString(d.completed(),"—")+
            "\nDescription    "+d.description()+"\nNotes    "+d.notes());
        info.setWrapText(true);
        body.getChildren().add(info);
        var scroll=new ScrollPane(body);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private BigDecimal paid(Entry invoice,LocalDate end) {
        return data.entries().stream().filter(e -> e.kind()==Kind.PAYMENT && e.id()==invoice.id() && !e.date().isAfter(end))
            .map(Entry::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    private boolean confirmed(String question) {
        return Dialogs.alert(Alert.AlertType.CONFIRMATION,question).showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK;
    }

    private void history(Entry invoice) {
        var rows = data.entries().stream().filter(e -> e.kind()==Kind.PAYMENT && e.id()==invoice.id()).toList();
        var dialog = new Dialog<Void>();
        dialog.setTitle("Payment history · "+invoice.party()+" "+invoice.reference());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        var table = new TableView<Entry>();
        table.setPrefSize(580,270);
        table.setPlaceholder(new Label("No payments recorded"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.getItems().setAll(rows);
        col(table,"Date",Entry::date);
        col(table,"Method",Entry::category);
        col(table,"Notes",Entry::notes);
        col(table,"Reference",Entry::reference);
        col(table,"Amount",Entry::amount);
        var edit = onRow("Edit payment",table,e -> {
            dialog.close();
            forms.payment(data,invoice,invoice.amount().subtract(paid(invoice,LocalDate.MAX)).add(e.amount()),e);
        });
        var remove = onRow("Delete payment",table,e -> {
            if (confirmed("Remove the payment of "+amount(e.amount())+" from "+e.date()+"?")) {
                dialog.close();
                run(() -> ledger.remove(e));
            }
        });
        remove.getStyleClass().add("remove-item");
        VBox.setVgrow(table,Priority.ALWAYS);
        Dialogs.style(dialog,dialog.getTitle(),new VBox(12,table,new HBox(10,edit,remove)),680);
        dialog.showAndWait();
    }

    private void attachmentDialog(Entry entry) {
        var dialog=new Dialog<Void>();
        dialog.setTitle("Attachments");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        var files=new ListView<Ledger.Attachment>();
        files.setPrefHeight(180);
        files.setPlaceholder(new Label("No attachments yet"));
        files.getItems().setAll(data.attachments().stream().filter(a -> a.belongsTo(entry)).toList());
        files.getSelectionModel().selectFirst();
        Consumer<Ledger.Attachment> choose=old -> {
            var picker=new FileChooser();
            picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("Receipts and invoices","*.pdf","*.jpg","*.jpeg","*.png"));
            var selected=picker.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
            if (selected==null) return;
            dialog.close();
            run(() -> attachments.save(entry,old,selected.toPath()));
        };
        var selection=files.getSelectionModel();
        var open=action("Open",() -> {
            try {
                java.awt.Desktop.getDesktop().open(attachments.file(selection.getSelectedItem()).toFile());
            } catch (Exception ex) {
                Dialogs.alert(Alert.AlertType.ERROR,"Cannot open this attachment. Check the file and its default app.").showAndWait();
            }
        });
        var replace=action("Replace",() -> choose.accept(selection.getSelectedItem()));
        var remove=action("Remove",() -> {
            var item=selection.getSelectedItem();
            if (!confirmed("Remove the saved copy of "+item.name()+"?")) return;
            dialog.close();
            run(() -> attachments.remove(entry,item));
        });
        for (var button:List.of(open,replace,remove))
            button.disableProperty().bind(selection.selectedItemProperty().isNull());
        Dialogs.style(dialog,"Attachments · "+entry.party()+" "+entry.reference(),
            new VBox(10,files,new HBox(8,action("Add",() -> choose.accept(null)),open,replace,remove)),520);
        dialog.showAndWait();
    }

    private ComboBox<String> transactionFilter(String key,List<String> options) {
        var box=selector("All "+key,options,transactionFilters.get(key),value -> {
            if (value==null) transactionFilters.remove(key);
            else transactionFilters.put(key,value);
        });
        box.setPrefWidth(172);
        box.setId("filter-"+key.replace(' ','-'));
        return box;
    }

    private boolean accepts(String key,String value) {
        return !transactionFilters.containsKey(key) ||
            transactionFilters.get(key).equalsIgnoreCase(com.constructionmanager.service.FinancialCalculationService.clean(value));
    }

    private void transactions(List<Entry> source,boolean invoices,LocalDate end) {
        var payments=new HashMap<Long,BigDecimal>();
        if (invoices) for (var e:data.entries())
            if (e.kind()==Kind.PAYMENT && !e.date().isAfter(end)) payments.merge(e.id(),e.amount(),BigDecimal::add);
        Function<Entry,BigDecimal> settledAmount=e -> payments.getOrDefault(e.id(),BigDecimal.ZERO);
        Function<Entry,String> status=e -> settledAmount.apply(e).signum()==0?"Unpaid":
            settledAmount.apply(e).compareTo(e.amount())==0?"Paid":"Partially Paid";
        var methods=new HashMap<Long,String>();
        data.methods().forEach(m -> methods.put(m.id(),m.name()));
        Function<Entry,String> method=e -> methods.getOrDefault(e.methodId(),"Archived method");
        String category=invoices?"categories":"income types";
        var controls=new FlowPane(8,5,transactionFilter(category,source.stream().map(Entry::category).toList()));
        if (invoices) controls.getChildren().addAll(
            transactionFilter("suppliers",source.stream().map(Entry::party).filter(v -> !v.isBlank()).toList()),
            transactionFilter("statuses",List.of("Paid","Partially Paid","Unpaid")));
        else controls.getChildren().add(transactionFilter("methods",source.stream().map(method).toList()));
        page.getChildren().add(controls);
        var rows=source.stream().filter(e -> accepts(category,e.category()) && (invoices?
            accepts("suppliers",e.party()) && accepts("statuses",status.apply(e)):accepts("methods",method.apply(e))))
            .filter(e -> matches(e.date()+" "+project(e.project())+" "+e.category()+" "+e.party()+" "+
                Objects.toString(e.reference(),"")+" "+Objects.toString(e.description(),"")+" "+e.amount()+" "+e.notes()+" "+
                (invoices?status.apply(e)+" "+Objects.toString(e.dueDate(),""):method.apply(e)))).toList();
        var table = table(rows);
        var actions = new HBox(10,onRow("Edit",table,e -> {
            var p = data.projects().stream().filter(project -> project.id()==e.project()).findFirst().orElseThrow();
            forms.transaction(data,p,!invoices,e,invoices?paid(e,LocalDate.MAX):BigDecimal.ZERO);
        }),onRow("Delete",table,e -> {
            String detail = invoices?"expense and all its payments and material lines":"income record";
            if (confirmed("Delete this "+detail+"?\n"+project(e.project())+" · "+e.date()+" · "+amount(e.amount())))
                run(() -> attachments.deleteRecord(e,data.attachments()));
        }));
        actions.getChildren().add(onRow("Attachments",table,this::attachmentDialog));
        page.getChildren().add(0,actions);
        col(table,"Date",Entry::date);
        col(table,"Project",e -> project(e.project()));
        col(table,invoices?"Category":"Income type",Entry::category);
        col(table,invoices?"Supplier":"Client",Entry::party);
        if (!invoices) col(table,"Payment method",method);
        else col(table,"Due date",e -> e.dueDate()==null?"":formatDate(e.dueDate()));
        col(table,"Reference",Entry::reference);
        col(table,"Description",Entry::description);
        col(table,"Notes",Entry::notes);
        col(table,"Amount",Entry::amount);
        var total = rows.stream().map(Entry::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
        String label = "Total   "+amount(total);
        if (invoices) {
            col(table,"Paid",settledAmount);
            col(table,"Due",e -> e.amount().subtract(settledAmount.apply(e)));
            var badge=new TableColumn<Entry,String>("Status");
            badge.setMinWidth(140);
            badge.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(status.apply(c.getValue())));
            badge.setCellFactory(c -> new TableCell<>() {
                private final Label label=new Label();
                @Override protected void updateItem(String value,boolean empty) {
                    super.updateItem(value,empty);
                    if (empty || value==null) { setGraphic(null); return; }
                    label.setText(value);
                    String color=switch(value) {
                        case "Paid" -> "#167344";
                        case "Unpaid" -> "#b42332";
                        default -> "#a44500";
                    };
                    label.setStyle("-fx-text-fill:white;-fx-background-radius:12;-fx-padding:2 8;-fx-background-color:"+color);
                    setGraphic(label);
                }
            });
            table.getColumns().add(badge);
            var settled = rows.stream().map(settledAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
            label += "      Paid   "+amount(settled)+"      Outstanding   "+amount(total.subtract(settled));
            actions.getChildren().addAll(onRow("Record payment",table,e ->
                forms.payment(data,e,e.amount().subtract(paid(e,LocalDate.MAX)))),
                onRow("Payment history",table,this::history));
        }
        page.getChildren().add(new HBox(16,new Label(label),export(table,total)));
    }

    private String exportScope() {
        var parts=new ArrayList<String>();
        parts.add(filter.getValue().toString());
        parts.add((from.getValue()==null || reportType!=null && reportType.cumulative()?"Beginning":formatDate(from.getValue()))+
            " — "+(to.getValue()==null?"Latest":formatDate(to.getValue())));
        if (!search.getText().isBlank()) parts.add("Search: "+search.getText().strip());
        if (title.getText().equals("Projects")) {
            parts.add(Objects.toString(projectStatus,"All statuses"));
            parts.add(Objects.toString(visibility,"All projects"));
        }
        if (reportType==Type.MATERIAL) {
            parts.add(Objects.toString(supplierFilter,"All suppliers"));
            parts.add(Objects.toString(materialFilter,"All materials"));
        }
        reportFilters.forEach((k,v) -> parts.add(k+" = "+v));
        transactionFilters.forEach((k,v) -> parts.add(k+" = "+v));
        return String.join("  |  ",parts);
    }

    private <T> HBox export(TableView<T> table, BigDecimal total) {
        for (var column:table.getColumns()) column.setReorderable(false);
        String titleText=reportType==null?title.getText():reportType.title;
        String heading=titleText+(reportType==Type.MATERIAL?(summary?" - Summary":" - Detail"):"");
        Supplier<ExcelReport> snapshot=() -> {
            var headings=table.getColumns().stream().map(c -> c.getText()).toList();
            var rows=TablePages.rows(table).stream().map(row -> table.getColumns().stream()
                .map(c -> (Object)c.getCellData(row)).toList()).toList();
            return new ExcelReport(heading,exportScope(),headings,rows,total,ledger.calc().scale(),profile);
        };
        var buttons=new HBox(8,action("Export Excel",() -> saveExport(snapshot,heading,false)),
            action("Export PDF",() -> saveExport(snapshot,heading,true)));
        if (reportType!=null) {
            if (reportType!=Type.MATERIAL && table.getColumns().stream().anyMatch(c -> c.getText().equals("Date"))) {
                buttons.getChildren().add(action("Project subtotals",() -> {
                    var report=snapshot.get();
                    var groups=report.projectTotals();
                    var list=new ListView<String>();
                    list.setPlaceholder(new Label("Select multiple projects with activity to compare subtotals."));
                    groups.forEach((name,sums) -> {
                        var text=new StringJoiner("    ·    ");
                        sums.forEach((key,n) -> text.add(key+" "+amount(n)));
                        list.getItems().add(name+"    "+text);
                    });
                    var dialog=new Dialog<Void>();
                    dialog.setTitle("Project subtotals");
                    dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                    Dialogs.style(dialog,"Project subtotals",list,720);
                    dialog.showAndWait();
                }));
            }
            printButton=action("Print",() -> {
                if (confirmed("Print this filtered report using the default PDF application and printer?"))
                    writeExport(snapshot.get(),null,true);
            });
            printButton.setId("printReport");
            buttons.getChildren().add(printButton);
        }
        return buttons;
    }

    private void saveExport(Supplier<ExcelReport> snapshot,String heading,boolean pdf) {
        var chooser=new FileChooser();
        chooser.getExtensionFilters().add(pdf?new FileChooser.ExtensionFilter("PDF","*.pdf"):
            new FileChooser.ExtensionFilter("Excel workbook","*.xlsx"));
        chooser.setInitialFileName(heading+(pdf?".pdf":".xlsx"));
        var file=chooser.showSaveDialog(root.getScene().getWindow());
        if (file!=null) writeExport(snapshot.get(),file.toPath(),pdf);
    }

    private void writeExport(ExcelReport report,Path destination,boolean pdf) {
        boolean print=destination==null;
        var task=new Task<String>() {
            @Override protected String call() throws Exception {
                Path file=print?java.nio.file.Files.createTempFile("ProjectManager-",".pdf"):destination;
                if (print) file.toFile().deleteOnExit();
                if (pdf) com.constructionmanager.report.PdfExport.save(report,file);
                else report.save(file);
                if (!print) return "Saved "+file;
                var desktop=java.awt.Desktop.getDesktop();
                try {
                    desktop.print(file.toFile());
                    return "Print request sent to the PDF application.";
                } catch (java.io.IOException | UnsupportedOperationException ex) {
                    desktop.open(file.toFile());
                    return "Direct printing unavailable. Choose Print in the PDF viewer.";
                }
            }
        };
        notice.setGraphic(null);
        notice.setText(print?"Preparing print…":"Exporting…");
        task.setOnSucceeded(e -> {
            notice.setText(task.getValue());
            if (!print) notice.setGraphic(action("Open file",() -> {
                try { java.awt.Desktop.getDesktop().open(destination.toFile()); }
                catch (Exception ex) { Dialogs.alert(Alert.AlertType.WARNING,"Cannot open "+destination).showAndWait(); }
            }));
        });
        task.setOnFailed(e -> {
            LoggerFactory.getLogger(getClass()).error("Report output failed",task.getException());
            notice.setText(print?"Printing unavailable. Export the PDF and print it from a viewer.":
                "Export failed. Check the destination and Excel precision limits.");
        });
        Thread.ofPlatform().name("report-output").start(task);
    }

    private ComboBox<String> selector(String label,List<String> values,String selected,Consumer<String> update) {
        var distinct=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        values.forEach(s -> distinct.add(com.constructionmanager.service.FinancialCalculationService.clean(s)));
        var box=new ComboBox<String>();
        box.getItems().add(label);
        box.getItems().addAll(distinct);
        box.setValue(selected==null?label:selected);
        box.setPrefWidth(210);
        box.setOnAction(e -> {
            update.accept(box.getSelectionModel().getSelectedIndex()==0?null:box.getValue());
            render();
        });
        return box;
    }

    private void materials(Period period) {
        var source=data.purchases().stream().filter(p -> selected(p.project()) && period.includes(p.date())).toList();
        var lines = source.stream().filter(p -> (supplierFilter==null || supplierFilter.equalsIgnoreCase(p.supplier()))
            && (materialFilter==null || materialFilter.equalsIgnoreCase(p.item().material()))
            && matches(p.supplier()+" "+p.invoice()+" "+p.item().material()+" "+p.item().unit()+" "+project(p.project()))).toList();
        page.getChildren().add(new HBox(14,
            selector("All suppliers",source.stream().map(Purchase::supplier).toList(),supplierFilter,s -> supplierFilter=s),
            selector("All materials",source.stream().map(p -> p.item().material()).toList(),materialFilter,s -> materialFilter=s),
            action(summary?"Show details":"Show summary",() -> {summary=!summary; render();})));
        BigDecimal total = lines.stream().map(p -> ledger.calc().line(p.item()))
            .reduce(BigDecimal.ZERO,BigDecimal::add);
        TableView<?> report;
        if (summary) {
            var t = table(List.copyOf(ledger.calc().group(lines).entrySet()));
            report = t;
            col(t,"Supplier",r -> r.getKey().supplier());
            col(t,"Material",r -> r.getKey().material());
            col(t,"Quantity",r -> r.getValue().quantity());
            col(t,"Unit",r -> r.getKey().unit());
            col(t,"Weighted rate",r -> r.getValue().average(ledger.calc().scale()));
            col(t,"Amount",r -> r.getValue().amount());
        } else {
            var t = table(lines);
            report = t;
            t.setRowFactory(view -> {
                var row=new TableRow<Purchase>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount()!=2 || row.isEmpty()) return;
                    var line=row.getItem();
                    var invoice=data.entries().stream().filter(e -> e.kind()==Kind.EXPENSE && e.id()==line.expenseId()).findFirst().orElseThrow();
                    var project=data.projects().stream().filter(p -> p.id()==invoice.project()).findFirst().orElseThrow();
                    forms.transaction(data,project,false,invoice,paid(invoice,LocalDate.MAX));
                });
                return row;
            });
            col(t,"Supplier",Purchase::supplier);
            col(t,"Date",Purchase::date);
            col(t,"Project",r -> project(r.project()));
            col(t,"Invoice",Purchase::invoice);
            col(t,"Material",r -> r.item().material());
            col(t,"Quantity",r -> r.item().quantity());
            col(t,"Unit",r -> r.item().unit());
            col(t,"Rate",r -> r.item().rate());
            col(t,"Amount",r -> ledger.calc().line(r.item()));
        }
        if (!report.getItems().isEmpty()) groupSuppliers(report);
        page.getChildren().add(new HBox(16,new Label("Total purchases   "+amount(total)),export(report,total)));
    }

    // Collapsing a supplier changes the preview only. Exports include all filtered lines.
    private <T> void groupSuppliers(TableView<T> source) {
        var groups=new TreeMap<String,List<T>>(String.CASE_INSENSITIVE_ORDER);
        for (T item:source.getItems()) {
            String name=source.getColumns().getFirst().getCellData(item).toString();
            groups.computeIfAbsent(name,k -> new ArrayList<>()).add(item);
        }
        page.getChildren().remove(source);
        var sections=new VBox(8);
        for (var group:groups.entrySet()) {
            var rows=group.getValue();
            var subtotal=rows.stream().map(row -> (BigDecimal)source.getColumns().getLast().getCellData(row))
                .reduce(BigDecimal.ZERO,BigDecimal::add);
            var detail=new TableView<T>();
            detail.getItems().setAll(rows);
            detail.setRowFactory(source.getRowFactory());
            detail.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            for (int i=1;i<source.getColumns().size();i++) {
                var column=source.getColumns().get(i);
                col(detail,column.getText(),row -> column.getCellData(row));
            }
            detail.setFixedCellSize(38);
            detail.setPrefHeight(48+38*Math.min(rows.size(),8));
            var section=new TitledPane(group.getKey()+"    ·    Subtotal   "+amount(subtotal),TablePages.wrap(detail));
            section.setAnimated(false);
            sections.getChildren().add(section);
        }
        var scroll=new ScrollPane(sections);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll,Priority.ALWAYS);
        page.getChildren().add(scroll);
    }

    private int chartSelection;
    private void metric(GridPane grid,int i,String name,String value,String color) {
        var label = new Label(value);
        label.getStyleClass().addAll("value",color);
        var icon=org.kordamp.ikonli.feather.Feather.valueOf(List.of("BRIEFCASE","ACTIVITY","FILE_TEXT","ARROW_DOWN_LEFT",
            "ARROW_UP_RIGHT","TRENDING_UP","USERS","CLOCK").get(i));
        var caption=new Label(name,FontIcon.of(icon,14,Color.DODGERBLUE));
        var hint=new Label(List.of("Including archived","In progress","Selected projects","Contract and other",
            "Invoices issued","Income less payments","Due through end date","Due through end date").get(i));
        hint.getStyleClass().add("metric-hint");
        label.setTooltip(new Tooltip(name+"   "+value));
        var box = new VBox(2,caption,label,hint);
        box.setMinWidth(0);
        box.getStyleClass().add("metric");
        grid.add(box,i%4,i/4);
    }
    private void dashboard(List<Project> projects,Period period,List<Entry> entries) {
        var totals = ledger.calc().summarize(projects,data.entries(),period);
        var grid = new GridPane(12,12);
        for (int i=0;i<4;i++) {
            var col = new ColumnConstraints();
            col.setPercentWidth(25);
            grid.getColumnConstraints().add(col);
        }
        metric(grid,0,"Projects",""+projects.size(),"neutral");
        metric(grid,1,"Active",""+projects.stream().filter(p -> !p.archived() && p.status().equals("In Progress")).count(),"neutral");
        metric(grid,2,"Contract value",amount(projects.stream().map(Project::contract).reduce(BigDecimal.ZERO,BigDecimal::add)),"neutral");
        metric(grid,3,"Income · period",amount(totals.income()),"positive");
        metric(grid,4,"Expenses · period",amount(totals.expenses()),"negative");
        metric(grid,5,"Cash flow · period",amount(totals.cashFlow()),totals.cashFlow().signum()<0?"negative":"positive");
        metric(grid,6,"Client balance",amount(totals.clientBalance()),"pending");
        metric(grid,7,"Unpaid expenses",amount(totals.outstanding()),"pending");
        var toolbar = new FlowPane(10,5,action("Add project",() -> forms.project(null)),
            action("Add expense",this::expense),action("Add income",this::income),
            action("View reports",() -> navigate("Reports")),new Label("Budget remaining   "+amount(totals.remaining())));
        page.getChildren().addAll(grid,toolbar);
        if (totals.credit().signum()>0) toolbar.getChildren().add(new Label("Client credit   "+amount(totals.credit())));
        if (!projects.isEmpty()) {
            var chooser=new ComboBox<String>();
            chooser.setId("dashboardChart");
            chooser.getItems().addAll("Monthly · up to 12 months","Expense breakdown","Project comparison");
            chooser.getSelectionModel().select(chartSelection);
            var key=new Label("Income",new javafx.scene.shape.Circle(5,Color.web("#16a34a")));
            var cost=new Label("Expenses",new javafx.scene.shape.Circle(5,Color.web("#dc2626")));
            var legend=new HBox(14,key,cost);
            legend.visibleProperty().bind(chooser.getSelectionModel().selectedIndexProperty().isNotEqualTo(1));
            var charts=new DashboardCharts(projects,data.entries(),period,this::amount);
            var holder=new StackPane(charts.build(chartSelection));
            holder.setId("dashboardPlot");
            holder.setMinHeight(122);
            holder.setPrefHeight(175);
            holder.setMaxHeight(285);
            VBox.setVgrow(holder,Priority.ALWAYS);
            chooser.setOnAction(e -> {
                chartSelection=chooser.getSelectionModel().getSelectedIndex();
                holder.getChildren().setAll(charts.build(chartSelection));
            });
            var row=new HBox(16,chooser,legend);
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            page.getChildren().addAll(row,holder);
        }
        page.getChildren().add(new Label(projects.isEmpty()?"Add a project to start recording transactions.":"Recent transactions · selected period"));
        var t = table(entries.stream().limit(20).toList());
        t.setMinHeight(110);
        col(t,"Date",Entry::date);
        col(t,"Project",e -> project(e.project()));
        col(t,"Type",Entry::kind);
        col(t,"Category",Entry::category);
        col(t,"Description",Entry::description);
        col(t,"Amount",Entry::amount);
        col(t,"Payment status",e -> switch(e.kind()) {
            case PAYMENT -> "Payment made";
            case CONTRACT,OTHER -> "Received";
            case EXPENSE -> {
                var payment=paid(e,period.to());
                yield payment.signum()==0?"Unpaid":payment.compareTo(e.amount())<0?"Partially paid":"Paid";
            }
        });
    }
}
