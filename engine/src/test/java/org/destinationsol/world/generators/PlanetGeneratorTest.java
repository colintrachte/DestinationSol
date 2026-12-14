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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlanetGeneratorTest extends WorldGenerationFixture {
    private PlanetGenerator planetGenerator;

    @BeforeEach
    void setUp() {
        buildDefaultSystem();
        planetGenerator = features(PlanetGenerator.class).getFirst();
    }

    @Test
    void planetDiameterIsWithinRange() {
        assertTrue(planetGenerator.getDiameter() < PlanetGenerator.PLANET_MAX_DIAMETER && planetGenerator.getDiameter() > 0);
    }

    @Test
    void planetRadiusIsGroundHeightPlusAtmosphereHeight() {
        assertEquals(planetGenerator.getRadius(), planetGenerator.getGroundHeight() + planetGenerator.getAtmosphereHeight());
    }

    @Test
    void planetHasConfig() {
        assertNotNull(planetGenerator.getPlanetConfig());
    }

    @Test
    void planetHasName() {
        assertTrue(planetGenerator.getName().length() > 0);
    }

    @Test
    void planetHasNonzeroRotationSpeed() {
        assertTrue(planetGenerator.getPlanetRotationSpeed() != 0);
    }

    @Test
    void planetHasNonzeroOrbitSpeed() {
        assertTrue(planetGenerator.getOrbitSolarSystemSpeed() != 0);
    }
}
