/*
 * Copyright 2018 MovingBlocks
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
package org.destinationsol.game.asteroid;

import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import org.destinationsol.game.FarObject;
import org.destinationsol.game.RemoveController;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.asteroid.procedural.RockCollision;
import org.destinationsol.game.asteroid.procedural.RockMesh;

public class FarAsteroid implements FarObject {
    private final Vector2 position;
    private final float angle;
    private final RemoveController removeController;
    private final float size;
    private RockMesh mesh;
    private final float life;
    private final Vector2 velocity;
    private final float rotationSpeed;
    private final TextureAtlas.AtlasRegion texture;

    public FarAsteroid(TextureAtlas.AtlasRegion texture, Vector2 position, float angle, RemoveController removeController,
                       float size, Vector2 velocity, float rotationSpeed) {
        this(texture, position, angle, removeController, size, velocity, rotationSpeed, null, Asteroid.maxLife(size));
    }

    FarAsteroid(TextureAtlas.AtlasRegion texture, Vector2 position, float angle, RemoveController removeController,
                float size, Vector2 velocity, float rotationSpeed, RockMesh mesh, float life) {
        this.mesh = mesh;
        this.life = life;
        this.texture = texture;
        this.position = position;
        this.angle = angle;
        this.removeController = removeController;
        this.size = size;
        this.velocity = velocity;
        this.rotationSpeed = rotationSpeed;
    }

    @Override
    public boolean shouldBeRemoved(SolGame game) {
        return removeController != null && removeController.shouldRemove(position);
    }

    // A ship or moving rock may have occupied this spot since chunk generation.
    // Keep the same outline across retries, including any previous cuts.
    public boolean canActivate(SolGame game) {
        if (mesh == null) {
            mesh = game.getAsteroidBuilder().gameplayMesh(size);
        }
        var world = game.getObjectManager().getWorld();
        return mesh == null ? RockCollision.canPlaceBox(world, null, position, size / 2)
                : RockCollision.canPlace(world, null, mesh, position, angle * MathUtils.degRad);
    }

    @Override
    public SolObject toObject(SolGame game) {
        AsteroidBuilder builder = game.getAsteroidBuilder();
        return builder.build(game, position, texture, size, angle, rotationSpeed, velocity, removeController, mesh, life);
    }

    @Override
    public void update(SolGame game) {
    }

    @Override
    public float getRadius() {
        return mesh == null ? size / 2 : mesh.radius;
    }

    @Override
    public Vector2 getPosition() {
        return position;
    }

    @Override
    public String toDebugString() {
        return null;
    }

    @Override
    public boolean hasBody() {
        return true;
    }
}
