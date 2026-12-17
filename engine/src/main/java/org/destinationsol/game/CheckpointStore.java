// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import org.destinationsol.Const;
import org.destinationsol.SaveFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;

// Each slot has its own commit record. An interrupted write can only invalidate
// the older slot. Loose files remain readable until the first complete save.
final class CheckpointStore {
    private static final Logger logger = LoggerFactory.getLogger(CheckpointStore.class);
    private static final Gson JSON = new Gson();
    private static final int FORMAT = 1;
    private static final String INDEX = "index.json";
    static final List<String> MEMBERS = List.of(Const.SAVE_FILE_NAME, Const.WORLD_SAVE_FILE_NAME,
            Const.MERC_SAVE_FILE, Const.ENTITY_SAVE_FILE);

    private CheckpointStore() { }

    private record Index(int version, long generation, Map<String, Long> checksums) { }
    private record Slot(Path directory, long generation) { }

    @FunctionalInterface
    interface Writer {
        void write(Path directory) throws IOException, IllegalAccessException;
    }

    static Path current(Path root) {
        return latest(root).directory();
    }

    static synchronized void commit(Path root, Writer writer) throws IOException, IllegalAccessException {
        Slot previous = latest(root);
        long generation = Math.incrementExact(previous.generation());
        Path directory = slot(root, generation);
        Files.createDirectories(directory);
        writer.write(directory);
        Index index = new Index(FORMAT, generation, checksums(directory));
        SaveFiles.replace(directory.resolve(INDEX), out -> out.write(JSON.toJson(index).getBytes(StandardCharsets.UTF_8)));
    }

    private static Path slot(Path root, long generation) {
        return root.resolve("checkpoints").resolve(Long.toString(generation % 2));
    }

    private static Slot latest(Path root) {
        Slot newest = new Slot(root, 0);
        for (int i = 0; i < 2; i++) {
            Path directory = slot(root, i);
            Path path = directory.resolve(INDEX);
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                Index index = JSON.fromJson(Files.readString(path), Index.class);
                if (index == null || index.version() != FORMAT || index.generation() <= 0
                        || !directory.equals(slot(root, index.generation()))) {
                    logger.warn("Invalid checkpoint index {}", path);
                } else if (index.generation() > newest.generation()) {
                    if (checksums(directory).equals(index.checksums())) {
                        newest = new Slot(directory, index.generation());
                    } else {
                        logger.warn("Incomplete checkpoint in {}", directory);
                    }
                }
            } catch (IOException | JsonParseException e) {
                logger.warn("Cannot read checkpoint {}", path, e);
            }
        }
        return newest;
    }

    private static Map<String, Long> checksums(Path directory) throws IOException {
        Map<String, Long> sums = new LinkedHashMap<>();
        for (String member : MEMBERS) {
            try (var input = new CheckedInputStream(Files.newInputStream(directory.resolve(member)), new CRC32())) {
                input.transferTo(OutputStream.nullOutputStream());
                sums.put(member, input.getChecksum().getValue());
            }
        }
        return sums;
    }
}
