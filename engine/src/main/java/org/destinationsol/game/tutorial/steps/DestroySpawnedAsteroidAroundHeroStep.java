/*
 * Copyright 2023 The Terasology Foundation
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

package org.destinationsol.game.tutorial.steps;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.common.SolRandom;
import org.destinationsol.game.Hero;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.asteroid.Asteroid;
import org.destinationsol.game.asteroid.procedural.RockCollision;
import org.destinationsol.game.tutorial.steps.wrapper.TrackedSolObjectWrapper;

import javax.inject.Inject;

/**
 * A tutorial step that completes when the player destroys a spawned asteroid.
 * The asteroid is spawned somewhere around the player ship at the start of this step.
 */
public class DestroySpawnedAsteroidAroundHeroStep extends DestroyObjectsStep {
    private final float minDistance;
    private final float spawnRadius;

    @Inject
    protected DestroySpawnedAsteroidAroundHeroStep() {
        throw new RuntimeException("Attempted to instantiate TutorialStep via DI. This is not supported.");
    }

    public DestroySpawnedAsteroidAroundHeroStep(float minDistance, float spawnRadius, String message) {
        super(new SolObject[1], message);
        this.minDistance = minDistance;
        this.spawnRadius = spawnRadius;
    }
    private static final int MAX_PLACEMENT_ATTEMPTS = 50;

    private float retryIn;

    @Override
    public boolean checkComplete(float timeStep) {
        if (objects[0] != null) {
            return super.checkComplete(timeStep);
        }
        retryIn -= timeStep;
        if (retryIn <= 0) {
            start();
        }
        return false;
    }

    @Override
    public void start() {
        Hero hero = game.getHero();
        Vector2 asteroidPosition = hero.getPosition().cpy();
        // isPlaceEmpty(..., true) also rejects positions inside a planet's atmosphere.
        // If the hero starts within minDistance+spawnRadius of a planet, every candidate
        // in range would fail that check forever - bound the search instead of hanging.
        for (int attempt = 0; attempt < MAX_PLACEMENT_ATTEMPTS; attempt++) {
            asteroidPosition.set(
                    hero.getPosition().x + SolRandom.randomFloat(minDistance, minDistance + spawnRadius),
                    hero.getPosition().y + SolRandom.randomFloat(minDistance, minDistance + spawnRadius)
            );
            if (game.isPlaceEmpty(asteroidPosition, true, .5f + RockCollision.GAP)) {
                Asteroid asteroid = game.getAsteroidBuilder().buildNew(game, asteroidPosition, Vector2.Zero, 1.0f, null);
                objects[0] = new TrackedSolObjectWrapper(asteroid);
                game.getObjectManager().addObjDelayed(asteroid);
                super.start();
                return;
            }
        }
        // Give the player time to move into open space instead of forcing an overlap.
        retryIn = .5f;
    }

}
