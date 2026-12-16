// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.assets;

import com.badlogic.gdx.graphics.Texture;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AnimationTest {
    private final Texture sheet = mock(Texture.class);

    @Test
    void menuAndWorldShareFrameTimingWithOppositeTextureOrientation() {
        when(sheet.getWidth()).thenReturn(65);
        when(sheet.getHeight()).thenReturn(64);
        var animation = Assets.animationFrames("test:ship", sheet, new JSONObject("""
                {"frameWidth":32,"frameHeight":32,"framesPerSecond":4,"autoGenerateFrames":true}
                """));
        var ui = Assets.uiAnimation(animation);
        assertEquals(4, ui.getKeyFrames().length);
        var third = ui.getKeyFrame(0.5f, true).getGdxTexture();
        assertEquals(0, third.getRegionX());
        assertEquals(32, third.getRegionY());
        assertSame(sheet, third.getTexture());
        assertFalse(third.isFlipY());
        assertTrue(animation.getKeyFrame(0.5f, true).isFlipY());
        assertSame(ui.getKeyFrame(0), ui.getKeyFrame(1f, true));
    }

    @Test
    void explicitFramesOverrideStaleCountHint() {
        when(sheet.getWidth()).thenReturn(64);
        when(sheet.getHeight()).thenReturn(32);
        var animation = Assets.animationFrames("test:ship", sheet, new JSONObject("""
                {"frameCount":3,"frameWidth":32,"frameHeight":32,"frames":[{"x":0},{"x":32}]}
                """));
        assertEquals(2, animation.getKeyFrames().length);
        assertEquals(32, animation.getKeyFrames()[1].getRegionX());
    }
}
