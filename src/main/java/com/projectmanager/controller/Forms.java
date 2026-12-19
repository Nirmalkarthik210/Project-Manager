package com.projectmanager.controller;

import com.projectmanager.repository.Ledger;
import com.projectmanager.repository.Ledger.*;
import com.projectmanager.service.FinancialCalculationService.*;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.*;

final class Forms {
    private final Ledger ledger;
    private final Consumer<Workspace.Change> submit;

    private final String dateFormat;
    Forms(Ledger ledger,Consumer<Workspace.Change> submit,String dateFormat) {
        this.dateFormat=dateFormat;
        this.ledger = ledger;
        this.submit = submit;
    }

    static void format(DatePicker picker,String pattern) {
        var formatter=java.time.format.DateTimeFormatter.ofPattern(pattern.replace("yyyy","uuuu"))
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);
        picker.setConverter(new javafx.util.converter.LocalDateStringConverter(formatter,formatter));
        picker.setPromptText(pattern);
    }

    private final class Form {
        final VBox fields = new VBox(10);
        final Label warning = new Label();
        <T extends Node> T add(String label,T node) {
            if (node instanceof DatePicker picker) format(picker,dateFormat);
            var name = new Label(label);
            name.setMinWidth(144);
            name.setLabelFor(node);
            HBox.setHgrow(node,Priority.ALWAYS);
            if (node instanceof Region region) region.setMaxWidth(Double.MAX_VALUE);
            var row = new HBox(12,name,node);
            row.getStyleClass().add("form-row");
            fields.getChildren().add(row);
            return node;
        }
        TextField text(String label,String value) { return add(label,new TextField(value)); }
        TextArea multiline(String label,String value) {
            var area = add(label,new TextArea(value));
            area.setWrapText(true);
            area.setPrefRowCount(2);
            return area;
        }
        <T> ComboBox<T> choose(String label,List<T> values) {
            var box = add(label,new ComboBox<T>());
            box.getItems().addAll(values);
            box.getSelectionModel().selectFirst();
            Suggestions.enable(box);
            return box;
        }
    }

    private void show(String title,Form form,Supplier<Workspace.Change> validate) {
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle(title);
        boolean invoice=form.fields.getChildren().stream().anyMatch(Items.class::isInstance);
        double width=invoice?824:566;
        var content = new ScrollPane(form.fields);
        form.fields.getStyleClass().add("form");
        content.getStyleClass().add("form-scroll");
        content.setFitToWidth(true);
        content.setPrefViewportWidth(width-52);
        content.setMinHeight(110);
        form.warning.managedProperty().bind(form.warning.textProperty().isNotEmpty());
        form.warning.setWrapText(true);
        form.warning.setMinHeight(Region.USE_PREF_SIZE);
        form.warning.setMaxWidth(Double.MAX_VALUE);
        form.warning.getStyleClass().add("validation-message");
        var save = new ButtonType("Save",ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);
        VBox.setVgrow(content,Priority.ALWAYS);
        Dialogs.style(dialog,title,new VBox(8,content,form.warning),width);
        double available=Dialogs.heightLimit(dialog)-154;
        content.setPrefViewportHeight(Math.min(available,form.fields.getChildren().size()*46+(invoice?76:4)));
        form.warning.textProperty().addListener((o,old,message) -> {
            if (old.isEmpty() && !message.isEmpty() && dialog.isShowing()) {
                double height=dialog.getHeight();
                double extra=Math.max(0,Math.min(48,Dialogs.heightLimit(dialog)-height));
                dialog.setY(dialog.getY()-extra/2);
                dialog.setHeight(height+extra);
            }
        });
        dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION,e -> {
            try {
                var change = validate.get();
                submit.accept(change);
            } catch (ArithmeticException | NumberFormatException ex) {
                form.warning.setText("Check the amount, size and decimal places.");
                e.consume();
            } catch (IllegalArgumentException ex) {
                form.warning.setText(ex.getMessage());
                e.consume();
            }
        });
        EditGuard.protect(dialog,form.fields,save);
        dialog.showAndWait();
    }

    private static String required(String value) {
        if (value==null || value.isBlank()) throw new IllegalArgumentException("Fill all required fields.");
        return value.strip();
    }

    private BigDecimal amount(TextField field,boolean allowZero) {
        var value = new BigDecimal(required(field.getText()));
        if (ledger.calc().minor(value)==0 && !allowZero) throw new IllegalArgumentException("Enter a positive amount.");
        return value;
    }

    void project(Project old) {
        var f = new Form();
        var code = f.text("Code *",old==null?"":old.code());
        var name = f.text("Project *",old==null?"":old.name());
        var client = f.text("Client *",old==null?"":old.client());
        var details = old==null?ProjectDetails.EMPTY:old.details();
        var phone = f.text("Client phone",details.phone());
        var address = f.multiline("Client address",details.address());
        var site = f.text("Site location",details.site());
        var description = f.multiline("Description",details.description());
        var contract = f.text("Contract value *",old==null?"":old.contract().toPlainString());
        var budget = f.text("Budget *",old==null?"":old.budget().toPlainString());
        var start = f.add("Start date",new DatePicker(details.start()));
        var expected = f.add("Expected finish",new DatePicker(details.expected()));
        var completed = f.add("Actual finish",new DatePicker(details.completed()));
        var status = f.choose("Status",List.of(ProjectStatus.values()));
        var notes = f.multiline("Notes",details.notes());
        var archived = new CheckBox("Archived");
        if (old!=null) {
            status.setValue(old.state());
            archived.setSelected(old.archived());
            f.add("Visibility",archived);
        }
        show(old==null?"Add project":"Edit project",f,() -> {
            String key = required(code.getText());
            var p = new Project(old==null?0:old.id(),key,required(name.getText()),required(client.getText()),
                amount(contract,true),amount(budget,true),status.getValue(),archived.isSelected(),
                new ProjectDetails(phone.getText().strip(),address.getText().strip(),site.getText().strip(),
                    description.getText().strip(),start.getValue(),expected.getValue(),completed.getValue(),
                    notes.getText().strip()));
            return () -> ledger.project(p);
        });
    }

    void payment(Snapshot data,Entry invoice,BigDecimal balance) {
        payment(data,invoice,balance,null);
    }

    private static List<Option> available(List<Option> options,long current) {
        return options.stream().filter(o -> !o.archived() || o.id()==current).toList();
    }

    private static void select(ComboBox<Option> field,long id) {
        field.setValue(field.getItems().stream().filter(o -> o.id()==id).findFirst().orElseThrow());
    }

    void payment(Snapshot data,Entry invoice,BigDecimal balance,Entry old) {
        if (balance.signum()<=0) {
            Dialogs.alert(Alert.AlertType.INFORMATION,"This invoice is paid in full.").showAndWait();
            return;
        }
        var f = new Form();
        var date = f.add("Date *",new DatePicker(LocalDate.now()));
        var paid = f.text("Payment *",balance.toPlainString());
        var method = f.choose("Method",available(data.methods(),old==null?0:old.methodId()));
        var reference = f.text("Reference","");
        var notes = f.multiline("Notes",old==null?"":old.notes());
        if (old!=null) {
            date.setValue(old.date());
            paid.setText(old.amount().toPlainString());
            reference.setText(old.reference());
            select(method,old.methodId());
        }
        show((old==null?"Record payment · ":"Edit payment · ")+invoice.reference(),f,() -> {
            var day = date.getValue();
            if (day==null || day.isBefore(invoice.date())) throw new IllegalArgumentException("Check the payment date.");
            var value = amount(paid,false);
            if (value.compareTo(balance)>0) throw new IllegalArgumentException("Payment exceeds "+balance);
            long id = method.getValue().id();
            String ref = reference.getText();
            String note=notes.getText();
            return () -> ledger.savePayment(old==null?0:old.paymentId(),invoice.id(),day,value,id,ref,note);
        });
    }

    private static ComboBox<String> editable(List<String> values) {
        var box = new ComboBox<String>();
        box.setEditable(true);
        var names=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        values.stream().distinct().map(com.projectmanager.service.FinancialCalculationService::clean)
            .filter(s -> !s.isEmpty()).forEach(names::add);
        box.getItems().addAll(names);
        Suggestions.enable(box);
        return box;
    }

    private final class Items extends VBox {
        final List<Supplier<Item>> rows = new ArrayList<>();
        final Snapshot data;
        final TextField total;
        Items(Snapshot data,TextField total) {
            super(8);
            this.data = data;
            this.total = total;
            var add = new Button("Add item");
            add.setOnAction(e -> append());
            getStyleClass().add("invoice-items");
            var heading = new Label("Material items");
            heading.getStyleClass().add("section-label");
            var space = new Region();
            HBox.setHgrow(space,Priority.ALWAYS);
            var bar = new HBox(10,heading,space,add);
            bar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            getChildren().add(bar);
            append();
        }
        List<Item> values() { return rows.stream().map(Supplier::get).toList(); }
        void update() {
            if (!isVisible()) return;
            try { total.setText(ledger.calc().invoice(values()).toPlainString()); }
            catch (IllegalArgumentException | ArithmeticException e) { total.clear(); }
        }
        void append() {
            append(null);
        }
        void append(Item old) {
            var material = editable(data.purchases().stream().map(p -> p.item().material()).toList());
            material.getEditor().setPromptText("Material");
            material.setPrefWidth(150);
            var qty = new TextField();
            qty.setPromptText("Quantity");
            qty.setPrefWidth(85);
            var unit = editable(data.units());
            unit.setPrefWidth(105);
            unit.getEditor().setPromptText("Unit");
            var rate = new TextField();
            rate.setPromptText("Rate");
            rate.setPrefWidth(85);
            var line = new Label();
            line.setMinWidth(75);
            var remove = new Button("Remove");
            remove.setMinWidth(Region.USE_PREF_SIZE);
            remove.getStyleClass().add("remove-item");
            var row = new HBox(8);
            row.setAlignment(javafx.geometry.Pos.BOTTOM_LEFT);
            line.getStyleClass().add("line-total");
            var controls=List.<Region>of(material,qty,unit,rate,line);
            var labels=List.of("Material","Quantity","Unit","Unit rate","Line total");
            double[] widths={160,84,122,100,108};
            for (int i=0;i<controls.size();i++) {
                var field=controls.get(i);
                var caption=new Label(labels.get(i));
                caption.setLabelFor(field);
                caption.getStyleClass().add("item-caption");
                field.setMaxWidth(Double.MAX_VALUE);
                field.setMinWidth(0);
                var cell=new VBox(4,caption,field);
                cell.setPrefWidth(widths[i]);
                cell.setMinWidth(widths[i]);
                if (i==0 || i==4) HBox.setHgrow(cell,Priority.ALWAYS);
                row.getChildren().add(cell);
            }
            row.getChildren().add(remove);
            var tooltip=new Tooltip();
            tooltip.textProperty().bind(line.textProperty());
            line.setTooltip(tooltip);
            Supplier<Item> read = () -> new Item(required(material.getEditor().getText()),
                new BigDecimal(required(qty.getText())),required(unit.getEditor().getText()),new BigDecimal(required(rate.getText())));
            rows.add(read);
            for (var field : List.of(material.getEditor(),qty,unit.getEditor(),rate))
                field.textProperty().addListener((o,a,b) -> {
                    try { line.setText(ledger.calc().line(read.get()).toPlainString()); }
                    catch (IllegalArgumentException | ArithmeticException e) { line.setText("—"); }
                    update();
                });
            remove.setOnAction(e -> { rows.remove(read); getChildren().remove(row); update(); });
            getChildren().add(row);
            if (old!=null) {
                material.setValue(old.material());
                material.getEditor().setText(old.material());
                qty.setText(old.quantity().toPlainString());
                unit.setValue(old.unit());
                unit.getEditor().setText(old.unit());
                rate.setText(old.rate().toPlainString());
            }
            update();
        }
    }

    void transaction(Snapshot data,Project selected,boolean income) {
        if (selected!=null && selected.archived()) {
            Dialogs.alert(Alert.AlertType.INFORMATION,"Restore this archived project before adding transactions.").showAndWait();
            return;
        }
        transaction(data,selected,income,null,BigDecimal.ZERO);
    }
    void transaction(Snapshot data,Project selected,boolean income,Entry old,BigDecimal settled) {
        var choices = data.projects().stream().filter(p -> !p.archived() || old!=null && p.id()==old.project()).toList();
        if (choices.isEmpty()) {
            Dialogs.alert(Alert.AlertType.INFORMATION,"Add or restore a project first.").showAndWait();
            return;
        }
        var f = new Form();
        var project = f.choose("Project *",choices);
        if (choices.contains(selected)) project.setValue(selected);
        var date = f.add("Date *",new DatePicker(LocalDate.now()));
        var category = f.choose(income?"Income type":"Category",
            available(income?data.types():data.categories(),old==null?0:old.categoryId()));
        var party = editable(data.entries().stream().filter(e -> e.kind()==Kind.EXPENSE).map(Entry::party).toList());
        if (!income) f.add("Supplier / Payee",party);
        else {
            var client = f.add("Client",new Label(project.getValue().client()));
            project.valueProperty().addListener((o,a,b) -> client.setText(b.client()));
        }
        var reference = f.text(income?"Reference":"Invoice number","");
        var description = f.text("Description","");
        var total = f.text("Amount *","");
        var items = new Items(data,total);
        var paid = new TextField("0");
        if (old!=null) {
            date.setValue(old.date());
            select(category,old.categoryId());
            reference.setText(old.reference());
            description.setText(old.description());
            party.setValue(old.party());
            party.getEditor().setText(old.party());
            total.setText(old.amount().toPlainString());
            paid.setText(settled.toPlainString());
            paid.setEditable(false);
            if (!income && old.categoryId()==1) {
                items.rows.clear();
                items.getChildren().remove(1);
                data.purchases().stream().filter(p -> p.expenseId()==old.id()).forEach(p -> items.append(p.item()));
            }
        }
        if (!income) {
            f.fields.getChildren().add(items);
            items.managedProperty().bind(items.visibleProperty());
            Runnable toggle = () -> {
                boolean materials = category.getValue().id()==1;
                items.setVisible(materials);
                total.setEditable(!materials);
                if (materials) items.update();
                else if (old!=null && old.categoryId()!=1) total.setText(old.amount().toPlainString());
                else total.clear();
            };
            category.setOnAction(e -> toggle.run());
            toggle.run();
            f.add("Paid *",paid);
            var due = f.add("Balance",new Label());
            Runnable calculate = () -> {
                try { due.setText(amount(total,false).subtract(amount(paid,true)).toPlainString()); }
                catch (IllegalArgumentException | ArithmeticException ex) { due.setText("—"); }
            };
            total.textProperty().addListener((o,a,b) -> calculate.run());
            paid.textProperty().addListener((o,a,b) -> calculate.run());
            calculate.run();
        }
        var method = f.choose("Payment method",available(data.methods(),old==null?0:old.methodId()));
        if (old!=null && income) select(method,old.methodId());
        if (old!=null && !income) f.fields.getChildren().remove(method.getParent());
        var dueDate = new DatePicker(old==null?null:old.dueDate());
        if (!income) f.add("Due date",dueDate);
        var notes=f.multiline("Notes",old==null?"":old.notes());
        show((old==null?"Add ":"Edit ")+(income?"income":"expense"),f,() -> {
            String note=notes.getText();
            var day = date.getValue();
            if (day==null) throw new IllegalArgumentException("Choose a date.");
            long id = project.getValue().id(), type = category.getValue().id(), methodId = method.getValue().id();
            String ref = reference.getText().strip(), desc = description.getText();
            var value = amount(total,false);
            if (income) {
                boolean contract = old!=null && old.categoryId()==type ? old.kind()==Kind.CONTRACT : category.getValue().contract();
                if (contract && value.compareTo(ledger.calc().summarize(List.of(project.getValue()),data.entries().stream().filter(e -> e!=old).toList(),
                        new Period(LocalDate.MIN,LocalDate.MAX)).clientBalance())>0)
                    confirm("This exceeds the remaining contract balance. Record a client credit?");
                return () -> ledger.saveIncome(old==null?0:old.id(),id,day,type,value,methodId,ref,desc,note);
            }
            String supplier = party.getEditor().getText().strip();
            if (type==1) { required(supplier); required(ref); }
            if (!ref.isEmpty() && data.entries().stream().anyMatch(e -> e!=old && e.kind()==Kind.EXPENSE &&
                supplier.equalsIgnoreCase(e.party()) && ref.equalsIgnoreCase(e.reference())))
                confirm("The supplier and invoice number already exist. Record another invoice?");
            var payment = amount(paid,true);
            if (payment.compareTo(value)>0) throw new IllegalArgumentException("Payment exceeds invoice.");
            if (old!=null && data.entries().stream().anyMatch(e -> e.kind()==Kind.PAYMENT && e.id()==old.id() && e.date().isBefore(day)))
                throw new IllegalArgumentException("Invoice date cannot follow a payment.");
            if (old!=null && old.categoryId()==1 && type!=1)
                confirm("Changing the category removes all material lines. Continue?");
            var invoice = new Invoice(id,day,type,supplier,ref,desc,value,type==1?items.values():List.of(),
                old==null?payment:BigDecimal.ZERO,methodId,dueDate.getValue(),note);
            return () -> ledger.saveExpense(old==null?0:old.id(),invoice);
        });
    }

    private static void confirm(String text) {
        if (Dialogs.alert(Alert.AlertType.CONFIRMATION,text).showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)
            throw new IllegalArgumentException("Review the entry before saving.");
    }
}
