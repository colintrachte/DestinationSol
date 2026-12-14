package org.destinationsol.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Vector2;
import org.destinationsol.ui.Waypoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SaveManagerTest {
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
