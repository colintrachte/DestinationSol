// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.game.ship.ForceBeacon;
import org.destinationsol.game.ship.SolShip;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StarPortTest {
    @Test
    void alreadyDepartedAndDestroyedShipsCannotBePulledByAnotherPort() {
        SolGame game = mock(SolGame.class, RETURNS_DEEP_STUBS);
        var departed = mock(SolShip.class);
        var destroyed = mock(SolShip.class);
        when(game.getObjectManager().getObjects()).thenReturn(List.of(departed, destroyed));
        when(game.getObjectManager().isPendingRemoval(departed)).thenReturn(true);
        when(destroyed.shouldBeRemoved(game)).thenReturn(true);
        assertNull(ForceBeacon.pullShips(game, null, Vector2.Zero, null, null, 3));
        verifyNoInteractions(departed);
        verify(destroyed, never()).getHull();
    }

    @Test
    void aLongFrameCannotSkipTheExit() {
        var position = new Vector2();
        var exit = new Vector2(10, 0);
        var velocity = new Vector2(100, 0);
        assertFalse(StarPort.Transcendent.advance(position, exit, velocity, .08f));
        assertTrue(StarPort.Transcendent.advance(position, exit, velocity, .06f));
        assertEquals(exit, position);
    }
}
