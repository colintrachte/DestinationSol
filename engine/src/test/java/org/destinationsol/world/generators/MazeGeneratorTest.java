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

public class MazeGeneratorTest extends WorldGenerationFixture {
    private MazeGenerator mazeGenerator;

    @BeforeEach
    void setUp() {
        buildDefaultSystem();
        mazeGenerator = features(MazeGenerator.class).getFirst();
    }

    @Test
    void mazeIsNearEdgeOfSolarSystem() {
        assertTrue(mazeGenerator.getPosition().dst(solarSystemGenerator.getPosition()) > (solarSystemGenerator.getRadius() * 0.8f));
    }

    @Test
    void mazeHasConfigWithBosses() {
        assertTrue(mazeGenerator.getMazeConfig().bosses.size() > 0);
    }

    @Test
    void mazeHasPositiveRadius() {
        assertTrue(mazeGenerator.getRadius() > 0);
    }

}
