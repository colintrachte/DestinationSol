// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

// A failed encoder or a full disk must not truncate the player's previous file.
// Keep the staging file on the same filesystem so replacement can be atomic.
public final class SaveFiles {
    private SaveFiles() { }

    @FunctionalInterface
    public interface Encoder {
        void write(OutputStream stream) throws IOException;
    }

    public static void replace(Path destination, Encoder encoder) {
        Path target = destination.toAbsolutePath();
        Path directory = target.getParent();
        Path name = target.getFileName();
        if (directory == null || name == null) {
            throw new IllegalArgumentException("Expected a save file path, got " + target);
        }
        try {
            Files.createDirectories(directory);
            Path stage = Files.createTempFile(directory, name + ".", ".tmp");
            try {
                try (OutputStream stream = Files.newOutputStream(stage)) {
                    encoder.write(stream);
                }
                try {
                    Files.move(stage, target, ATOMIC_MOVE, REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(stage, target, REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(stage);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + target, e);
        }
    }
}
