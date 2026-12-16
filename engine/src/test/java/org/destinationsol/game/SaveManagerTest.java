package org.destinationsol.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Vector2;
import org.destinationsol.Const;
import org.destinationsol.SaveFiles;
import org.destinationsol.testsupport.AssetsHelperInitializer;
import org.destinationsol.ui.Waypoint;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SaveManagerTest {
    @Test
    void failedSaveKeepsPreviousContentsAndRemovesStagingFile(@TempDir Path directory) throws IOException {
        assertThrows(IllegalArgumentException.class, () -> SaveFiles.replace(directory.getRoot(), stream -> stream.write(1)));
        Path file = directory.resolve("save with spaces.ini");
        Files.writeString(file, "previous");
        assertThrows(UncheckedIOException.class, () -> SaveFiles.replace(file, stream -> {
            stream.write(42);
            throw new IOException("simulated write failure");
        }));
        assertEquals("previous", Files.readString(file));
        try (var files = Files.list(directory)) {
            assertEquals(List.of(file), files.toList());
        }
        SaveFiles.replace(file, stream -> stream.write('X'));
        assertEquals("X", Files.readString(file));
    }

    @Nested
    class Continuation implements AssetsHelperInitializer {
        @Test
        void legacyShipUsesInstalledModulesButInvalidWorldStaysUntouched(@TempDir Path directory) throws IOException {
            String previous = DebugOptions.DEV_ROOT_PATH;
            try {
                DebugOptions.DEV_ROOT_PATH = directory.toString();
                Files.writeString(directory.resolve(Const.SAVE_FILE_NAME), "version=" + Const.VERSION + "\nhull=core:imperialSmall\n");
                var legacy = SaveManager.continuation().orElseThrow();
                assertTrue(legacy.getModules().containsAll(getModuleManager().getEnvironment().getModulesOrderedByDependencies()));

                Path world = directory.resolve(Const.WORLD_SAVE_FILE_NAME);
                Files.writeString(world, "{");
                assertTrue(SaveManager.continuation().isEmpty());
                assertEquals("{", Files.readString(world));
                Files.writeString(world, "{\"modules\":[\"uninstalled\"]}");
                assertTrue(SaveManager.continuation().isEmpty());
                Files.writeString(world, "{\"modules\":[\"core\"],\"seed\":42}");
                WorldConfig restored = SaveManager.continuation().orElseThrow();
                assertEquals(42L, restored.getSeed());
                assertEquals(1, restored.getModules().size());
            } finally {
                DebugOptions.DEV_ROOT_PATH = previous;
            }
        }
    }

    @Test
    void readsLegacyWaypointsAndPreservesValidNeighbors() {
        TextureAtlas.AtlasRegion texture = mock(TextureAtlas.AtlasRegion.class);
        when(texture.getRegionWidth()).thenReturn(16);
        when(texture.getRegionHeight()).thenReturn(16);
        String legacy = "(1.0,-2.0)_1.0,0.5,0.0 (-3.5,4.0)_0.0,1.0,1.0 ";
        List<Waypoint> points = SaveManager.readWaypoints(
                legacy.replace(" ", "  broken (1,2)_bad,0,0 invalid_1,0,0 "), texture);
        assertEquals(2, points.size());
        assertEquals(new Vector2(1, -2), points.getFirst().position);
        assertEquals(Color.CYAN, points.getLast().color);
        assertEquals(legacy, SaveManager.waypointsToString(points));
        assertEquals(List.of(), SaveManager.readWaypoints("   ", texture));
    }
}
