// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.chunk;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.Const;
import org.destinationsol.game.SolGame;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChunkTest {
    @Test
    void originLoadsOnceAndExactNegativeEdgesBelongToTheRightChunk() {
        var filler = mock(ChunkFiller.class);
        var manager = new ChunkManager(filler);
        var game = mock(SolGame.class, RETURNS_DEEP_STUBS);
        when(game.getCam().getPosition()).thenReturn(new Vector2());
        manager.update(game, 0);
        manager.update(game, 0);
        verify(filler).fill(eq(game), eq(Vector2.Zero), any(), eq(false));
        verify(filler).fill(eq(game), eq(Vector2.Zero), any(), eq(true));
        assertEquals(-1, ChunkManager.posToChunkIdx(-Const.CHUNK_SIZE));
        assertEquals(-2, ChunkManager.posToChunkIdx(Math.nextDown(-Const.CHUNK_SIZE)));
        assertEquals(1, ChunkManager.posToChunkIdx(Const.CHUNK_SIZE));
    }

    private record Rock(Vector2 position, Vector2 velocity, float size, long shapeSeed) { }

    private List<Rock> rocks(long seed, Vector2 centre, boolean obstructed) {
        var filler = mock(ChunkFiller.class, CALLS_REAL_METHODS);
        var game = mock(SolGame.class, RETURNS_DEEP_STUBS);
        when(game.getWorldConfig().getSeed()).thenReturn(seed);
        when(game.isPlaceEmpty(any(), eq(true), anyFloat())).thenReturn(!obstructed, true);
        List<Rock> result = new ArrayList<>();
        when(game.getAsteroidBuilder().buildNewFar(any(), any(), anyFloat(), isNull(), any())).thenAnswer(call -> {
            Random random = call.getArgument(4);
            result.add(new Rock(call.getArgument(0), call.getArgument(1), call.getArgument(2), random.nextLong()));
            return null;
        });
        filler.fillAsteroids(game, null, true, centre, .02f);
        return result;
    }

    @Test
    void otherChunksAndFailedPlacementAttemptsDoNotReshuffleTheField() {
        var centre = new Vector2(-10, 30);
        var original = rocks(42, centre, false);
        assertEquals(8, original.size());
        assertNotEquals(original, rocks(43, centre, false));
        assertNotEquals(original, rocks(42, new Vector2(10, 30), false));
        assertEquals(original, rocks(42, centre, false));
        var blocked = rocks(42, centre, true);
        assertNotEquals(original.getFirst(), blocked.getFirst());
        assertEquals(original.subList(1, 8), blocked.subList(1, 8));
    }
}
