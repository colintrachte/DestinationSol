package org.destinationsol.desktop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SolDesktopTest {
    @Test
    void importsLegacySavesOnceWithoutChangingOriginals(@TempDir Path root) throws IOException {
        Path resources = Files.createDirectory(root.resolve("legacy resources"));
        Path data = root.resolve("run");
        List<String> saves = List.of("prevShip.ini", "world.json", "mercenaries.json", "entity_store.dat", "settings.ini");
        for (String file : saves) {
            Files.writeString(resources.resolve(file), file);
        }
        Files.writeString(resources.resolve("crash-test.log"), "private");
        SolDesktop.prepareDevData(resources, data);
        for (String file : saves) {
            assertEquals(file, Files.readString(data.resolve(file)));
        }
        assertFalse(Files.exists(data.resolve("crash-test.log")));
        Files.writeString(data.resolve("settings.ini"), "new");
        Files.delete(data.resolve("world.json"));
        SolDesktop.prepareDevData(resources, data);
        assertEquals("new", Files.readString(data.resolve("settings.ini")));
        assertEquals("settings.ini", Files.readString(resources.resolve("settings.ini")));
        assertFalse(Files.exists(data.resolve("world.json")));
    }
}
