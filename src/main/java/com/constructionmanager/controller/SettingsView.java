package com.constructionmanager.controller;

import com.constructionmanager.database.AppPaths;
import com.constructionmanager.repository.Settings;
import com.constructionmanager.repository.Settings.*;
import com.constructionmanager.service.Backups;
import com.constructionmanager.service.FinancialCalculationService.Project;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

record SettingsView(AppPaths paths,State state,Settings store,Backups backups,Path folder,
                    List<Project> projects,Project all,Consumer<Workspace.Change> submit) {
    private static Button button(String text,Runnable action) {
        var b=new Button(text);
        if (text.startsWith("Save ")) b.setId("saveSettings");
        b.setOnAction(e -> action.run());
        return b;
    }

    private static HBox row(String name,Node control) {
        var label=new Label(name);
        label.setMinWidth(175);
        label.setLabelFor(control);
        HBox.setHgrow(control,Priority.ALWAYS);
        if (control instanceof Region r) r.setMaxWidth(490);
        return new HBox(10,label,control);
    }

    private static <T> ComboBox<T> choice(List<T> choices,T selected) {
        var box=new ComboBox<T>();
        box.getItems().setAll(choices);
        box.setValue(choices.contains(selected)?selected:choices.getFirst());
        return box;
    }

    private static Tab tab(String name,VBox content) {
        content.setStyle("-fx-padding: 14;");
        var scroll=new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(0);
        return new Tab(name,scroll);
    }

    TabPane tabs() {
        var tabs=new TabPane(tab("Company",company()),tab("Preferences",preferences()),
            tab("Categories",categories()),tab("Backups",backupControls()),
            tab("About",new VBox(12,new Label("Project Manager 1.0.0"),new Label("Java "+Runtime.version()),
                new Label("Database    "+paths.database()),button("Open data folder",() ->
                    submit.accept(() -> java.awt.Desktop.getDesktop().open(paths.root().toFile()))))));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setMinHeight(0);
        return tabs;
    }

    private static void warn(String message) {
        Dialogs.alert(Alert.AlertType.WARNING,message).showAndWait();
    }

    private ComboBox<String> dates() {
        return choice(List.of("yyyy-MM-dd","dd/MM/yyyy","MM/dd/yyyy","dd MMM yyyy"),state.get("dateFormat","yyyy-MM-dd"));
    }

    private HBox destination(TextField field) {
        field.setEditable(false);
        HBox.setHgrow(field,Priority.ALWAYS);
        return new HBox(8,field,button("Choose folder",() -> {
            var chosen=new DirectoryChooser().showDialog(field.getScene().getWindow());
            if (chosen==null) return;
            try {
                backups.validateFolder(chosen.toPath());
                if (!Files.isWritable(chosen.toPath())) throw new java.io.IOException();
                field.setText(chosen.getAbsolutePath());
            } catch (java.io.IOException ex) {
                warn("Choose a writable folder outside the database and attachment directories.");
            }
        }));
    }

    void setup(Window owner) {
        var dialog=new Dialog<ButtonType>();
        dialog.initOwner(owner);
        dialog.setTitle("Set up Project Manager");
        var name=new TextField();
        var currency=new TextField();
        var format=dates();
        var destination=new TextField(folder.toString());
        var scale=choice(List.of(0,1,2,3,4,5,6),Integer.valueOf(state.get("scale","2")));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.APPLY,ButtonType.CANCEL);
        var fields=new VBox(12,row("Company name",name),
            row("Currency",currency),row("Decimal places",scale),row("Date format",format),
            row("Backup folder",destination(destination)),new Label("Decimal places lock after your first project."));
        Dialogs.style(dialog,"Set up Project Manager",fields,670);
        EditGuard.protect(dialog,fields,ButtonType.APPLY);
        dialog.getDialogPane().lookupButton(ButtonType.APPLY).disableProperty().bind(
            name.textProperty().isEmpty().or(currency.textProperty().isEmpty()));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.APPLY) {
            var values=Map.of("company",name.getText().strip(),"currency",currency.getText().strip(),
                "dateFormat",format.getValue(),"scale",scale.getValue().toString(),"backupFolder",destination.getText(),"setup","true");
            submit.accept(() -> store.save(values));
        }
    }

    VBox backupControls() {
        var enabled=new CheckBox("Enable automatic backups on startup");
        enabled.setSelected(state.enabled("automatic"));
        var frequency=choice(List.of("Daily","Weekly"),state.get("frequency","Daily"));
        var keep=new Spinner<Integer>(1,999,Integer.parseInt(state.get("retention","30")));
        var location=new TextField(folder.toString());
        var save=button("Save backup settings",() -> {
            var values=Map.of("automatic",String.valueOf(enabled.isSelected()),"frequency",frequency.getValue(),
                "retention",keep.getValue().toString(),"backupFolder",location.getText());
            submit.accept(() -> {
                var path=Path.of(values.get("backupFolder"));
                if (Boolean.parseBoolean(values.get("automatic")) || !path.equals(folder)) {
                    backups.validateFolder(path);
                    Files.createDirectories(path);
                    if (!Files.isWritable(path)) throw new java.io.IOException("Backup folder unavailable");
                }
                store.save(values);
            });
        });
        return new VBox(9,row("Backup folder",destination(location)),enabled,row("Frequency",frequency),
            row("Automatic copies to keep",keep),save,new Label("Manual backups are kept. Store a copy on another drive."));
    }

    private VBox preferences() {
        var currency=new TextField(state.get("currency",""));
        var symbol=new TextField(state.get("symbol",""));
        var date=dates();
        var numbers=choice(List.of("1,234.56","1.234,56","1 234,56"),state.get("numbers","1,234.56"));
        var scale=choice(List.of(0,1,2,3,4,5,6),Integer.valueOf(state.get("scale","2")));
        scale.setDisable(!projects.isEmpty());
        var month=choice(List.of(java.time.Month.values()),java.time.Month.of(Integer.parseInt(state.get("yearStart","1"))));
        var options=new ArrayList<Project>();
        options.add(all);
        projects.stream().filter(p -> !p.archived()).forEach(options::add);
        var project=choice(options,options.stream().filter(p -> String.valueOf(p.id()).equals(state.get("defaultProject","0")))
            .findFirst().orElse(all));
        var theme=choice(List.of("Light","Dark"),state.get("theme","Light"));
        var save=button("Save preferences",() -> {
            var values=Map.of("currency",currency.getText().strip(),"symbol",symbol.getText().strip(),
                "dateFormat",date.getValue(),"numbers",numbers.getValue(),"scale",scale.getValue().toString(),
                "yearStart",String.valueOf(month.getValue().getValue()),"defaultProject",String.valueOf(project.getValue().id()),
                "theme",theme.getValue());
            submit.accept(() -> store.save(values));
        });
        return new VBox(10,row("Currency",currency),row("Currency symbol",symbol),row("Date format",date),
            row("Number format",numbers),row("Decimal places",scale),new Label("Precision is locked while projects exist. Currency changes do not convert amounts."),
            row("Financial year starts",month),row("Default project",project),row("Theme",theme),save);
    }

    private VBox company() {
        var form=new VBox(10);
        var fields=new LinkedHashMap<String,TextField>();
        for (var pair:List.of("company:Company name","address:Address","phone:Phone","email:Email","tax:Tax registration")) {
            var parts=pair.split(":");
            var field=new TextField(state.get(parts[0],""));
            fields.put(parts[0],field);
            form.getChildren().add(row(parts[1],field));
        }
        var preview=new ImageView();
        preview.setFitWidth(146);
        preview.setFitHeight(74);
        preview.setPreserveRatio(true);
        var old=state.get("logo","");
        var logo=new javafx.beans.property.SimpleObjectProperty<Image>();
        var dir=paths.root().resolve("attachments/company");
        if (old.matches("[a-f0-9-]{36}[.]png")) {
            var image=new Image(dir.resolve(old).toUri().toString(),512,256,true,true);
            if (!image.isError()) logo.set(image);
        }
        preview.imageProperty().bind(logo);
        var changed=new javafx.beans.property.SimpleBooleanProperty();
        var choose=button("Choose logo",() -> {
            var picker=new FileChooser();
            picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images","*.jpg","*.jpeg","*.png"));
            var file=picker.showOpenDialog(form.getScene().getWindow());
            if (file==null) return;
            var image=new Image(file.toURI().toString(),512,256,true,true);
            if (image.isError()) { warn("Choose a readable PNG or JPEG image."); return; }
            logo.set(image);
            changed.set(true);
        });
        var remove=button("Remove logo",() -> { logo.set(null); changed.set(true); });
        var save=button("Save company",() -> {
            var values=new HashMap<String,String>();
            fields.forEach((key,field) -> values.put(key,field.getText().strip()));
            if (!values.get("company").isBlank()) values.put("setup","true");
            boolean update=changed.get();
            var image=logo.get();
            if (update) values.put("logo",image==null?"":UUID.randomUUID()+".png");
            submit.accept(() -> {
                if (update && image!=null) {
                    Files.createDirectories(dir);
                    int width=(int)image.getWidth(),height=(int)image.getHeight();
                    var pixels=new int[width*height];
                    image.getPixelReader().getPixels(0,0,width,height,PixelFormat.getIntArgbInstance(),pixels,0,width);
                    var output=new java.awt.image.BufferedImage(width,height,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    output.setRGB(0,0,width,height,pixels,0,width);
                    try (var stream=Files.newOutputStream(dir.resolve(values.get("logo")),StandardOpenOption.CREATE_NEW)) {
                        javax.imageio.ImageIO.write(output,"png",stream);
                    }
                }
                store.save(values);
                if (update && old.matches("[a-f0-9-]{36}[.]png")) Files.deleteIfExists(dir.resolve(old));
            });
        });
        form.getChildren().addAll(row("Company logo",new HBox(8,choose,remove)),preview,save);
        return form;
    }

    private VBox categories() {
        var group=choice(List.of(Group.values()),Group.EXPENSE);
        var list=new ListView<Choice>();
        list.setPrefHeight(150);
        var name=new TextField();
        var contract=new CheckBox("Counts toward contract");
        var archived=new CheckBox("Archived");
        var current=new javafx.beans.property.SimpleObjectProperty<Choice>();
        var changing=new javafx.beans.property.SimpleBooleanProperty();
        java.util.function.BooleanSupplier dirty=() -> {
            var original=current.get();
            return original==null ? !name.getText().isEmpty() || contract.isSelected() :
                !name.getText().equals(original.name()) || contract.isSelected()!=original.contract()
                    || archived.isSelected()!=original.archived();
        };
        var save=button("Save option",() -> {
            var selected=list.getSelectionModel().getSelectedItem();
            var type=group.getValue();
            var value=new Choice(selected==null?0:selected.id(),name.getText().strip(),archived.isSelected(),contract.isSelected());
            if (value.name().isEmpty()) { warn("Enter a name."); return; }
            if (state.groups().get(type).stream().anyMatch(c -> c.id()!=value.id() && c.name().equalsIgnoreCase(value.name()))) {
                warn("That name is already in use."); return;
            }
            if (value.archived() && state.groups().get(type).stream().noneMatch(c -> c.id()!=value.id() && !c.archived())) {
                warn("Keep at least one active option."); return;
            }
            submit.accept(() -> store.update(type,value));
        });
        Runnable clear=() -> {
            current.set(null);
            list.getSelectionModel().clearSelection();
            name.clear();
            contract.setSelected(false);
            archived.setSelected(false);
            archived.setDisable(true);
            save.setText("Add option");
        };
        list.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            if (b==null || changing.get()) return;
            if (dirty.getAsBoolean() && !EditGuard.confirm()) {
                changing.set(true);
                if (a==null) list.getSelectionModel().clearSelection();
                else list.getSelectionModel().select(a);
                changing.set(false);
                return;
            }
            current.set(b);
            name.setText(b.name());
            contract.setSelected(b.contract());
            archived.setDisable(false);
            archived.setSelected(b.archived());
            save.setText("Save changes");
        });
        Runnable load=() -> {
            clear.run();
            list.getItems().setAll(state.groups().get(group.getValue()));
            contract.setVisible(group.getValue()==Group.INCOME);
        };
        group.valueProperty().addListener((o,a,b) -> {
            if (changing.get()) return;
            if (dirty.getAsBoolean() && !EditGuard.confirm()) {
                changing.set(true);
                group.setValue(a);
                changing.set(false);
            } else load.run();
        });
        load.run();
        var form=new VBox(10,row("List",group),list,row("Name",name),new HBox(12,archived,contract),
            new HBox(10,button("New option",() -> {
                if (!dirty.getAsBoolean() || EditGuard.confirm()) clear.run();
            }),save),new Label("Archived options remain on existing records."));
        form.getProperties().put(EditGuard.class,dirty);
        return form;
    }
}
