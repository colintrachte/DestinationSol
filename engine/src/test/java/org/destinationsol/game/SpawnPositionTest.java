// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game;

import com.badlogic.gdx.math.Vector2;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SpawnPositionTest {
    private final ObjectManager objects = mock(ObjectManager.class, CALLS_REAL_METHODS);

    @Test
    void escapingCoincidentStationChecksFarBodiesAndDoesNotMoveTheLiveShip() {
        Vector2 start = new Vector2(2, 5);
        SolObject station = mock(SolObject.class);
        when(station.hasBody()).thenReturn(true);
        when(station.getPosition()).thenReturn(start);
        doReturn(2f).when(objects).getRadius(station);
        doReturn(List.of(station)).when(objects).getObjects();

        FarObject neighbor = mock(FarObject.class);
        when(neighbor.hasBody()).thenReturn(true);
        when(neighbor.getPosition()).thenReturn(new Vector2(7, 5));
        when(neighbor.getRadius()).thenReturn(1f);
        doReturn(List.of(new FarObjData(neighbor, 1f))).when(objects).getFarObjs();

        Vector2 result = objects.clearSpawnPosition(start, 1f, null);
        assertEquals(new Vector2(2, 5), start);
        assertFalse(objects.overlapsBody(result, 1f, null, null));
        assertEquals(result, objects.clearSpawnPosition(result, 1f, null));
    }

    @Test
    void shipAndSceneryDoNotDisplaceSave() {
        SolObject ship = mock(SolObject.class);
        when(ship.hasBody()).thenReturn(true);
        doReturn(List.of(ship, mock(SolObject.class))).when(objects).getObjects();
        doReturn(List.of()).when(objects).getFarObjs();
        assertEquals(new Vector2(), objects.clearSpawnPosition(new Vector2(), 1f, ship));
    }
}
