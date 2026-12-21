package com.projectmanager.controller;

import java.nio.file.*;
import java.security.*;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public final class Login {
    private Login() {}

    private static byte[] hash(String password, byte[] salt) throws GeneralSecurityException {
        var spec = new PBEKeySpec(password.toCharArray(), salt, 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    static void create(Path file, String password) throws Exception {
        if (password.isBlank() || password.codePointCount(0,password.length()) < 15)
            throw new IllegalArgumentException("Use at least 15 characters.");
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] record = Arrays.copyOf(salt,48);
        System.arraycopy(hash(password,salt),0,record,16,32);
        Files.write(file,record,StandardOpenOption.CREATE_NEW);
    }

    static boolean verify(Path file, String password) throws Exception {
        byte[] record = Files.readAllBytes(file);
        if (record.length != 48) throw new java.io.IOException("Invalid admin credential file");
        return MessageDigest.isEqual(Arrays.copyOfRange(record,16,48),hash(password,Arrays.copyOf(record,16)));
    }

    public static boolean unlock(Path file) {
        boolean setup = Files.notExists(file,LinkOption.NOFOLLOW_LINKS);
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle("Project Manager");
        var submit = new ButtonType(setup ? "Set password" : "Sign in", ButtonBar.ButtonData.OK_DONE);
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.CANCEL,submit);
        var user = new TextField("admin");
        user.setEditable(false);
        user.setFocusTraversable(false);
        var password = new PasswordField();
        var confirm = new PasswordField();
        var message = new Label();
        message.setWrapText(true);
        message.getStyleClass().add("negative");
        var form = new VBox(8,new Label("Username"),user,new Label("Password"),password);
        if (setup) {
            password.setPromptText("At least 15 characters");
            form.getChildren().addAll(new Label("Confirm password"),confirm);
        }
        form.getChildren().add(message);
        Dialogs.style(dialog,setup ? "Create your admin password" : "Sign in to Project Manager",form,440);
        dialog.setOnShown(e -> password.requestFocus());
        var button = pane.lookupButton(submit);
        button.addEventFilter(ActionEvent.ACTION,e -> {
            e.consume();
            try {
                if (setup) {
                    if (!password.getText().equals(confirm.getText()))
                        throw new IllegalArgumentException("Passwords do not match.");
                    create(file,password.getText());
                } else if (!verify(file,password.getText())) {
                    message.setText("Incorrect password. Try again.");
                    return;
                }
                dialog.setResult(submit);
            } catch (IllegalArgumentException invalid) {
                message.setText(invalid.getMessage());
            } catch (Exception failure) {
                org.slf4j.LoggerFactory.getLogger(Login.class).error("Admin login failed",failure);
                message.setText("Cannot access login details. Check the logs.");
            } finally {
                password.clear();
                confirm.clear();
                password.requestFocus();
            }
        });
        return dialog.showAndWait().orElse(null) == submit;
    }
}
