// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game;

import org.destinationsol.files.HullConfigManager;
import org.destinationsol.game.item.ItemManager;
import org.destinationsol.world.generators.WorldGenerationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MercenarySaveLoaderTest extends WorldGenerationFixture {
    @Test
    void invalidCompanionsDoNotHideFollowingShips(@TempDir Path directory) throws Exception {
        var path = directory.resolve("mercs.json");
        Files.writeString(path, """
                [null, {}, {"hull":"missing:x","items":"","money":"8"},
                 {"hull":"core:imperialSmall","items":"","money":"NaN"},
                 {"hull":"core:imperialSmall","items":"","money":8.25}]
                """);
        var companions = new MercenarySaveLoader().read(path, worldService(HullConfigManager.class), worldService(ItemManager.class));
        assertEquals(1, companions.size());
        assertEquals(8.25f, companions.getFirst().getConfig().getCredits());
    }
}
