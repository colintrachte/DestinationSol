/*
 * Copyright 2020 MovingBlocks
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.destinationsol.menu.background;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.World;
import org.destinationsol.assets.Assets;
import org.destinationsol.common.SolColorUtil;
import org.destinationsol.common.SolRandom;
import org.destinationsol.game.CollisionMeshLoader;
import org.destinationsol.ui.DisplayDimensions;
import org.destinationsol.ui.UiDrawer;

import java.util.ArrayList;
import java.util.List;

/**
 * <h2>Manages background asteroids for the menu</h2>
 * Spawns and keeps track of Asteroids in the form of {@link org.destinationsol.menu.background.MenuBackgroundObject},
 * with appropriate removal when they've moved offscreen.
 */
public class MenuBackgroundAsteroidManager {
    private final DisplayDimensions displayDimensions;
    private final CollisionMeshLoader asteroidMeshLoader;

    private List<TextureAtlas.AtlasRegion> availableAsteroidTextures;
    private List<MenuBackgroundObject> backgroundAsteroids;

    private World world;

    private static final int NUMBER_OF_ASTEROIDS = 10;

    public MenuBackgroundAsteroidManager(DisplayDimensions displayDimensions, World world) {
        this.displayDimensions = displayDimensions;
        this.world = world;

        asteroidMeshLoader = new CollisionMeshLoader("engine:asteroids");

        availableAsteroidTextures = Assets.listTexturesMatching("engine:asteroid_.*");
        backgroundAsteroids = new ArrayList<>();

        for (int i = 0; i < NUMBER_OF_ASTEROIDS; i++) {
            backgroundAsteroids.add(buildAsteroid());
        }
    }

    public void update() {
        for (int i = 0; i < backgroundAsteroids.size(); i++) {
            MenuBackgroundObject backgroundObject = backgroundAsteroids.get(i);
            backgroundObject.update();

            boolean isInWidth = Math.abs(backgroundObject.getPosition().x) < MenuBackgroundManager.VIEWPORT_HEIGHT * displayDimensions.getRatio() * 0.8f;
            boolean isInHeight = Math.abs(backgroundObject.getPosition().y) < MenuBackgroundManager.VIEWPORT_HEIGHT * 0.8f;
            if (!isInWidth || !isInHeight) {
                world.destroyBody(backgroundObject.body);
                backgroundAsteroids.set(i, buildAsteroid());
            }
        }
    }

    public void draw(UiDrawer uiDrawer) {
        for (MenuBackgroundObject backgroundObject : backgroundAsteroids) {
            backgroundObject.draw(uiDrawer);
        }
    }

    /**
     * Draws an asteroid texture and attaches a body and collision mesh to it using {@link org.destinationsol.game.CollisionMeshLoader}
     * Also randomizes their spawn position, which is a bit off-screen, and their velocity, which gradually moves them on-screen and then off-screen again.
     */
    public MenuBackgroundObject buildAsteroid() {
        TextureAtlas.AtlasRegion texture = SolRandom.randomElement(availableAsteroidTextures);

        boolean small = SolRandom.test(.8f);
        float size = (small ? 1f : 2f) * SolRandom.randomFloat(.5f, 1);
        Color tint = new Color();
        SolColorUtil.fromHSB(SolRandom.randomFloat(0, 1), .25f, 1, .7f, tint);

        float ratio = displayDimensions.getRatio();
        float viewportHeight = MenuBackgroundManager.VIEWPORT_HEIGHT;
        Vector2 velocity;
        Vector2 position;
        if (SolRandom.test(0.5f)) {
            // Spawn from the left or right of screen
            boolean fromLeft = SolRandom.test(0.5f);
            velocity = new Vector2((fromLeft ? 1 : -1) * SolRandom.randomFloat(0.75f, 2.5f), SolRandom.randomFloat(.75f, 2.5f));
            position = new Vector2((fromLeft ? -1 : 1) * viewportHeight * ratio * 0.8f, SolRandom.randomFloat(-viewportHeight * 0.8f, viewportHeight * 0.8f));
        } else {
            // Spawn from the top or bottom of screen
            boolean fromTop = SolRandom.test(0.5f);
            velocity = new Vector2(SolRandom.randomFloat(0.75f, 2.5f), (fromTop ? 1 : -1) * SolRandom.randomFloat(0.75f, 2.5f));
            position = new Vector2(SolRandom.randomFloat(-viewportHeight * ratio * .8f, viewportHeight * ratio * .8f), (fromTop ? -1 : 1) * viewportHeight * 0.8f);
        }

        //Give random rotation to asteroid
        float angle = SolRandom.randomFloat((float) Math.PI);
        float angularVelocity = SolRandom.randomFloat(1.5f);

        //Build the final asteroid body
        Body body = asteroidMeshLoader.createBody(world, texture, size, BodyDef.BodyType.DynamicBody, position, angle, 10f);
        body.setLinearVelocity(velocity);
        body.setAngularVelocity(angularVelocity);
        MenuBackgroundObject asteroid = new MenuBackgroundObject(texture, size, tint, position, velocity, asteroidMeshLoader.getOrigin(texture.name, size).cpy(), angle, body);
        body.setUserData(asteroid);

        return asteroid;
    }
}
