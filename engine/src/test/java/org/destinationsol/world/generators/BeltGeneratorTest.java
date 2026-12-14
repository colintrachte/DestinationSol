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

import static org.junit.jupiter.api.Assertions.assertTrue;

public class BeltGeneratorTest extends WorldGenerationFixture {
    private BeltGenerator beltGenerator;

    @BeforeEach
    void setUp() {
        buildDefaultSystem();
        beltGenerator = features(BeltGenerator.class).getFirst();
    }

    @Test
    void beltPositionIsSolarSystemPosition() {
        assertTrue(beltGenerator.getPosition().equals(solarSystemGenerator.getPosition()));
    }

    @Test
    void beltHasPositiveWidth() {
        assertTrue(beltGenerator.getRadius() > 0);
    }

    @Test
    void beltBeginsWithinSolarSystem() {
        assertTrue(beltGenerator.getDistanceFromCenterOfSolarSystem() < solarSystemGenerator.getRadius());
    }

    @Test
    void beltHasNonNegativeAsteroidFrequency() {
        assertTrue(beltGenerator.getAsteroidFrequency() >= 0);
    }

    @Test
    void beltHasConfigWithEnemies() {
        assertTrue(beltGenerator.getBeltConfig().tempEnemies.size() > 0);
    }
}
