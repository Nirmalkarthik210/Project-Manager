package com.projectmanager.controller;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LoginTest {
    @Test void singleAccount(@TempDir Path dir) throws Exception {
        var file = dir.resolve("admin.key");
        String password = "a long test passphrase";
        assertThrows(IllegalArgumentException.class, () -> Login.create(file,"short"));
        Login.create(file,password);
        assertThrows(FileAlreadyExistsException.class, () -> Login.create(file,password+"2"));
        assertFalse(Login.verify(file,password+"2"));
        assertTrue(Login.verify(file,password));
        Files.writeString(file,"broken");
        assertThrows(java.io.IOException.class, () -> Login.verify(file,password));
    }
}
