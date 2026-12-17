// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.assets.sound;

import com.badlogic.gdx.audio.Sound;
import org.destinationsol.game.SolObject;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class OggSoundManagerTest {
    @Test
    void loopsArePerSourceAndFailedPlaybackDoesNotConsumeTheInterval() {
        var manager = new OggSoundManager();
        var sound = mock(OggSound.class);
        var backend = mock(Sound.class);
        var first = mock(SolObject.class);
        var second = mock(SolObject.class);
        when(sound.getLoopTime()).thenReturn(1f);
        when(sound.getSound()).thenReturn(backend);
        when(backend.play(1, 1, 0)).thenReturn(-1L, 42L, 43L, 44L, 45L);
        manager.playOnce(first, sound, 2, 1, 1);
        manager.playOnce(first, sound, 2, 1, 1);
        manager.playOnce(first, sound, 2.01f, 1, 1);
        manager.playOnce(second, sound, 2.01f, 1, 1);
        verify(backend, times(3)).play(1, 1, 0);
        manager.stopSource(first);
        verify(backend).stop(42);
        verify(backend, never()).stop(43);
        manager.playOnce(first, sound, 2.02f, 1, 1);
        manager.playOnce(second, sound, 3.01f, 1, 1);
        manager.endSession();
        verify(backend).stop(44);
        verify(backend).stop(45);
        manager.playOnce(first, sound, 0, 1, 1);
        verify(backend, times(6)).play(1, 1, 0);
    }
}
