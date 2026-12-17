// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game;

import org.destinationsol.Const;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CheckpointStoreTest {
    @TempDir Path root;
    private final List<String> files = List.of(Const.SAVE_FILE_NAME, Const.WORLD_SAVE_FILE_NAME,
            Const.MERC_SAVE_FILE, Const.ENTITY_SAVE_FILE);

    private void save(int generation, int failAfter) throws Exception {
        CheckpointStore.commit(root, directory -> {
            int count = 0;
            for (String name : files) {
                Files.writeString(directory.resolve(name), generation + name);
                if (++count == failAfter) {
                    throw new IOException("interrupted");
                }
            }
        });
    }

    private void assertGeneration(int generation) throws IOException {
        Path current = CheckpointStore.current(root);
        for (String name : files) {
            assertEquals(generation + name, Files.readString(current.resolve(name)));
        }
    }

    @Test
    void interruptedMigrationAndRotationNeverMixFiles() throws Exception {
        for (String name : files) {
            Files.writeString(root.resolve(name), "0" + name);
        }
        for (int generation = 1; generation <= 4; generation++) {
            int next = generation;
            for (int i = 1; i <= files.size(); i++) {
                int failAfter = i;
                assertThrows(IOException.class, () -> save(next, failAfter));
                assertGeneration(generation - 1);
            }
            save(generation, 0);
            assertGeneration(generation);
        }
        assertEquals("0" + Const.SAVE_FILE_NAME, Files.readString(root.resolve(Const.SAVE_FILE_NAME)));
    }

    @Test
    void damagedMemberOrIndexFallsBackAsAUnitAndCanBeRepaired() throws Exception {
        save(1, 0);
        for (String member : List.of(Const.WORLD_SAVE_FILE_NAME, Const.ENTITY_SAVE_FILE, "index.json")) {
            save(2, 0);
            Files.writeString(CheckpointStore.current(root).resolve(member), "corrupt");
            assertGeneration(1);
        }
        save(3, 0);
        assertGeneration(3);
    }
}
