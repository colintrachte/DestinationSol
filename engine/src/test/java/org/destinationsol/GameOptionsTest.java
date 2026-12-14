package org.destinationsol;

import org.destinationsol.game.DebugOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameOptionsTest {
    @Test
    void remappedKeysSurviveAnUnrelatedSettingsChange(@TempDir Path root) throws IOException {
        String previous = DebugOptions.DEV_ROOT_PATH;
        try {
            DebugOptions.DEV_ROOT_PATH = root.toString();
            Path settings = root.resolve("settings.ini");
            Files.writeString(settings, "keyZoomIn=Z\ncontrollerButtonLeft=4\n");
            GameOptions options = new GameOptions(false, null);
            options.setKeyMercenaryInteractionName("R");
            options.setKeyFreeCameraMovementName("F");
            options.advanceFullscreen();

            GameOptions restored = new GameOptions(false, null);
            assertEquals("R", restored.getKeyMercenaryInterationName());
            assertEquals("F", restored.getKeyFreeCameraMovementName());
            assertEquals("Z", restored.getKeyZoomInName());
            assertEquals(4, restored.getControllerButtonLeft());
            assertEquals(options.fullscreen, restored.fullscreen);
        } finally {
            DebugOptions.DEV_ROOT_PATH = previous;
        }
    }
}
