/*
 * Copyright 2021 The Terasology Foundation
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
package org.destinationsol.world.generators;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.destinationsol.world.generators.MazeGenerator.MAZE_BUFFER;
import static org.destinationsol.world.generators.PlanetGenerator.PLANET_MAX_DIAMETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SolarSystemGeneratorTest extends WorldGenerationFixture {
    @BeforeEach
    void setUp() {
        buildDefaultSystem();
    }

    @Test
    void hasCorrectPlanetCountForDefaultSolarSystem() {
        assertEquals(5, solarSystemGenerator.getPlanetCount());
    }

    @Test
    void hasCorrectMazeCountForDefaultSolarSystem() {
        assertEquals(2, solarSystemGenerator.getMazeCount());
    }

    @Test
    void hasCorrectPossibleBeltCountForDefaultSolarSystem() {
        assertEquals(1, solarSystemGenerator.getPossibleBeltCount());
    }

    @Test
    void hasCorrectRadius() {
        float radiusFromFeatures = 0;
        radiusFromFeatures += SolarSystemGenerator.SUN_RADIUS;
        for (FeatureGenerator featureGenerator : solarSystemGenerator.getActiveFeatureGenerators()) {
            if (!(featureGenerator instanceof MazeGenerator)) {
                radiusFromFeatures += FeatureGenerator.ORBITAL_FEATURE_BUFFER;
                radiusFromFeatures += PLANET_MAX_DIAMETER;
                radiusFromFeatures += FeatureGenerator.ORBITAL_FEATURE_BUFFER;
            }
        }
        //This only needs to be added once, not for each MazeGenerator. This is because each Maze is in the same orbital
        radiusFromFeatures += MAZE_BUFFER + MazeGenerator.MAX_MAZE_DIAMETER + MAZE_BUFFER;
        //This value will tend to be off by 0.0001 even if calculated correctly, so we are testing if they are very close
        assertEquals(radiusFromFeatures, solarSystemGenerator.getRadius(), 0.01f);

    }

    @Test
    void mazesAreCorrectDistanceFromSolarSystemCenter() {
        float expectedMazeDistance = solarSystemGenerator.getRadius() - MAZE_BUFFER - (MazeGenerator.MAX_MAZE_DIAMETER / 2);

        for (MazeGenerator featureGenerator : features(MazeGenerator.class)) {
            float actualMazeDistance = featureGenerator.getPosition().dst(solarSystemGenerator.getPosition());
            //This value will tend to be off by 0.0001 even if calculated correctly, so we are testing if they are very close
            assertEquals(expectedMazeDistance, actualMazeDistance, 0.01f);
        }
    }

    @Test
    void beltPositionEqualsSolarSystemPosition() {
        for (BeltGenerator featureGenerator : features(BeltGenerator.class)) {
            assertEquals(featureGenerator.getPosition(), solarSystemGenerator.getPosition());
        }
    }

    @Test
    void planetsAreInsideSolarSystem() {
        for (PlanetGenerator featureGenerator : features(PlanetGenerator.class)) {
            assertTrue(featureGenerator.getPosition().dst(solarSystemGenerator.getPosition()) < solarSystemGenerator.getRadius());
        }
    }

    @Test
    void beltsAreInsideSolarSystem() {
        for (BeltGenerator featureGenerator : features(BeltGenerator.class)) {
            assertTrue(featureGenerator.getPosition().dst(solarSystemGenerator.getPosition()) < solarSystemGenerator.getRadius());
        }
    }
}
