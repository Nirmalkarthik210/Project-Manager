package com.projectmanager;

import com.projectmanager.database.*;
import com.projectmanager.repository.*;
import com.projectmanager.repository.Settings.*;
import com.projectmanager.service.*;
import com.projectmanager.service.FinancialCalculationService.Project;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static java.math.BigDecimal.TEN;
import static org.junit.jupiter.api.Assertions.*;

class SettingsTest {
    @TempDir Path root;
    AppPaths paths;
    Ledger ledger;
    Settings settings;

    @BeforeEach void prepare() throws Exception {
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments/company"));
        paths=new AppPaths(root);
        ledger=new Ledger(Database.start(paths),new FinancialCalculationService(2));
        settings=new Settings(ledger.source());
    }

    @Test void precisionFollowsBackupOnlyInEmptyWorkspace() throws Exception {
        var backups=new Backups(paths,ledger.source());
        var original=backups.create(root.resolve("external"));
        settings.save(Map.of("scale","3"));
        var precise=new Ledger(ledger.source(),new FinancialCalculationService(3));
        precise.project(new Project(0,"P","House","Client",TEN,TEN,"Planned",false));
        assertThrows(java.io.IOException.class,()->backups.inspect(original));
        var archive=backups.create(root.resolve("external"));
        var empty=new AppPaths(root.resolve("new"));
        Files.createDirectories(empty.root().resolve("database"));
        Files.createDirectories(empty.root().resolve("attachments"));
        var source=Database.start(empty);
        try (var staged=new Backups(empty,source).inspect(archive)) {
            assertTrue(staged.description().contains("decimal places to 3"));
            staged.restore();
        }
        assertEquals("3",new Settings(source).load().get("scale",""));
        assertEquals(0,TEN.compareTo(new Ledger(source,precise.calc()).snapshot().projects().getFirst().contract()));
    }

    @Test void automaticRetention() throws Exception {
        var service=new Backups(paths,ledger.source());
        var dir=root.resolve("backups");
        var now=LocalDateTime.of(2026,4,1,8,0);
        var manual=service.create(dir);
        var renamed=Files.copy(manual,dir.resolve("ProjectManager_Auto_2025-01-01_080000_000.zip"));
        var first=service.automatic(dir,now,1,2).orElseThrow();
        assertTrue(service.automatic(dir,now.plusHours(1),1,2).isEmpty());
        var second=service.automatic(dir,now.plusDays(1),1,2).orElseThrow();
        assertTrue(service.automatic(dir,now.plusDays(7),7,2).isEmpty());
        var third=service.automatic(dir,now.plusDays(8),7,2).orElseThrow();
        assertFalse(Files.exists(first));
        for (var file:List.of(manual,renamed,second,third)) assertTrue(Files.exists(file));
        assertEquals(4,service.history(dir).size());
        assertThrows(java.io.IOException.class,() -> service.automatic(root.resolve("attachments"),now,1,2));
    }

    @Test void missingCompanyLogoBlocksRestore() throws Exception {
        var service=new Backups(paths,ledger.source());
        String logo=UUID.randomUUID()+".png";
        settings.save(Map.of("logo",logo));
        var failure=assertThrows(java.io.IOException.class,() -> service.create(root.resolve("backups")));
        assertEquals("Missing company logo",failure.getMessage());
        Files.writeString(root.resolve("attachments/company").resolve(logo),"logo");
        var complete=service.create(root.resolve("backups"));
        try (var staged=service.inspect(complete)) { assertNotNull(staged.description()); }
        try (var zip=FileSystems.newFileSystem(complete)) {
            Files.delete(zip.getPath("/attachments/company/"+logo));
        }
        assertThrows(java.io.IOException.class,() -> service.inspect(complete));
    }

    @Test void preferencesAndPrecision() throws Exception {
        settings.save(Map.of("theme","Dark","company","Builders","scale","3","automatic","true"));
        var reopened=new Settings(Database.start(paths));
        assertEquals("Dark",reopened.load().get("theme",""));
        assertTrue(reopened.load().enabled("automatic"));
        var three=new Ledger(ledger.source(),new FinancialCalculationService(3));
        three.project(new Project(0,"P","Site","Client",TEN,TEN,"Planned",false));
        assertThrows(IllegalArgumentException.class,() -> reopened.save(Map.of("theme","Light","scale","2")));
        assertEquals("Dark",reopened.load().get("theme",""));
        assertEquals("3",reopened.load().get("scale",""));
        reopened.save(Map.of("theme","Light","scale","3"));
        assertEquals("10.000",three.snapshot().projects().getFirst().contract().toPlainString());
    }

    @Test void manageOptions() throws Exception {
        for (var group:Group.values()) {
            settings.update(group,new Choice(0,"Example",false,true));
            var item=settings.load().groups().get(group).stream().filter(o -> o.name().equals("Example")).findFirst().orElseThrow();
            assertEquals(group==Group.INCOME,item.contract());
            settings.update(group,new Choice(item.id(),"Renamed",true,false));
            var edited=settings.load().groups().get(group).stream().filter(o -> o.id()==item.id()).findFirst().orElseThrow();
            assertTrue(edited.archived());
            assertEquals("Renamed",edited.name());
            assertFalse(edited.contract());
        }
        assertFalse(ledger.snapshot().units().contains("Renamed"));
        assertTrue(ledger.snapshot().methods().stream().anyMatch(m -> m.name().equals("Renamed") && m.archived()));
    }
}
