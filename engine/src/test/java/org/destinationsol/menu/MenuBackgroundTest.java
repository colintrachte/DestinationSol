// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.menu;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.World;
import org.destinationsol.Const;
import org.destinationsol.menu.background.MenuBackgroundAsteroidManager;
import org.destinationsol.menu.background.MenuBackgroundShipManager;
import org.destinationsol.testingUtilities.MockGL;
import org.destinationsol.testsupport.AssetsHelperInitializer;
import org.destinationsol.testsupport.Box2DInitializer;
import org.destinationsol.ui.DisplayDimensions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MenuBackgroundTest implements AssetsHelperInitializer, Box2DInitializer {
    @Test
    void offscreenReplacementsReleaseTheirPhysicsBodies() {
        MockGL.install();
        World world = new World(Vector2.Zero, true);
        try {
            DisplayDimensions dimensions = new DisplayDimensions(1024, 640);
            var rocks = new MenuBackgroundAsteroidManager(dimensions, world);
            var ships = new MenuBackgroundShipManager(dimensions, world);
            ships.addShip("core:imperialMedium");
            int initial = world.getBodyCount();
            for (int frame = 0; frame < 1800; frame++) {
                rocks.update();
                ships.update();
                world.step(Const.REAL_TIME_STEP, 6, 2);
                assertEquals(initial, world.getBodyCount());
            }
        } finally {
            world.dispose();
        }
    }
}
