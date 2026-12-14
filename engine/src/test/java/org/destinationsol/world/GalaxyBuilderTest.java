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
package org.destinationsol.world;

import org.destinationsol.game.WorldConfig;
import org.destinationsol.world.generators.WorldGenerationFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GalaxyBuilderTest extends WorldGenerationFixture {
    private GalaxyBuilder galaxyBuilder;

    @BeforeEach
    void buildGalaxy() {
        galaxyBuilder = createGalaxy(new WorldConfig());
        galaxyBuilder.buildWithRandomSolarSystemGenerators();
    }

    @Test
    void populatesSolarSystemsList() {
        assertTrue(galaxyBuilder.getSolarSystemGeneratorTypes().size() > 0);
    }

    @Test
    void populatesFeatureGeneratorsList() {
        assertTrue(galaxyBuilder.getFeatureGeneratorTypes().size() > 0);
    }

    @Test
    void createsCorrectNumberOfSolarSystemGenerators() {
        assertEquals(galaxyBuilder.getActiveSolarSystemGenerators().size(), 2);
    }

    @Test
    void createsCorrectNumberOfSolarSystems() {
        assertEquals(galaxyBuilder.getBuiltSolarSystems().size(), 2);
    }
}
