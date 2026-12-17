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

import org.destinationsol.assets.sound.OggSoundManager;
import org.destinationsol.common.SolRandom;
import org.destinationsol.files.HullConfigManager;
import org.destinationsol.game.AbilityCommonConfigs;
import org.destinationsol.game.GameColors;
import org.destinationsol.game.WorldConfig;
import org.destinationsol.game.item.ItemManager;
import org.destinationsol.game.maze.MazeConfigManager;
import org.destinationsol.game.particle.EffectTypes;
import org.destinationsol.game.planet.BeltConfigManager;
import org.destinationsol.game.planet.PlanetConfigManager;
import org.destinationsol.game.planet.SolarSystemConfigManager;
import org.destinationsol.modules.ModuleManager;
import org.destinationsol.testingUtilities.MockGL;
import org.destinationsol.testsupport.AssetsHelperInitializer;
import org.destinationsol.testsupport.Box2DInitializer;
import org.destinationsol.world.GalaxyBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;
import org.terasology.context.Lifetime;
import org.terasology.gestalt.di.DefaultBeanContext;
import org.terasology.gestalt.di.ServiceRegistry;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

public abstract class WorldGenerationFixture implements AssetsHelperInitializer, Box2DInitializer {
    private DefaultBeanContext context;
    private long previousSeed;
    protected SolarSystemGenerator solarSystemGenerator;

    @BeforeEach
    void setUpWorld() {
        previousSeed = SolRandom.getSeed();
        SolRandom.setSeed(42);
        MockGL.install();
        GameColors colors = new GameColors();
        EffectTypes effects = new EffectTypes();
        OggSoundManager sounds = Mockito.mock(OggSoundManager.class);
        ItemManager items = new ItemManager(sounds, effects, colors);
        HullConfigManager hulls = new HullConfigManager(items, new AbilityCommonConfigs(effects, colors, sounds));

        ServiceRegistry registry = new ServiceRegistry();
        registry.with(GameColors.class).use(() -> colors).lifetime(Lifetime.Singleton);
        registry.with(ItemManager.class).use(() -> items).lifetime(Lifetime.Singleton);
        registry.with(HullConfigManager.class).use(() -> hulls).lifetime(Lifetime.Singleton);
        registry.with(PlanetConfigManager.class).lifetime(Lifetime.Singleton);
        registry.with(SolarSystemConfigManager.class).lifetime(Lifetime.Singleton);
        registry.with(MazeConfigManager.class).lifetime(Lifetime.Singleton);
        registry.with(BeltConfigManager.class).lifetime(Lifetime.Singleton);
        // ModuleManager is initialized by AssetsHelperInitializer.
        registry.with(ModuleManager.class).use(this::getModuleManager).lifetime(Lifetime.Singleton);
        context = new DefaultBeanContext(registry);
        context.getBean(MazeConfigManager.class).loadDefaultMazeConfigs();
        context.getBean(PlanetConfigManager.class).loadDefaultPlanetConfigs();
        context.getBean(BeltConfigManager.class).loadDefaultBeltConfigs();
    }

    protected <T> T worldService(Class<T> type) {
        return context.getBean(type);
    }

    protected GalaxyBuilder createGalaxy(WorldConfig config) {
        return new GalaxyBuilder(config, getModuleManager(), worldService(SolarSystemConfigManager.class), context);
    }

    protected void buildDefaultSystem() {
        WorldConfig config = new WorldConfig();
        config.setNumberOfSystems(1);
        config.setSolarSystemGenerators(List.of(SolarSystemGeneratorImpl.class.getName()));
        solarSystemGenerator = createGalaxy(config).initializeRandomSolarSystemGenerators().getFirst();
        solarSystemGenerator.initializeRandomDefaultFeatureGenerators(1f);
        solarSystemGenerator.calculateFeaturePositions();
        solarSystemGenerator.buildFeatureGenerators();
    }

    protected <T extends FeatureGenerator> List<T> features(Class<T> type) {
        List<T> matches = solarSystemGenerator.getActiveFeatureGenerators().stream()
                .filter(type::isInstance).map(type::cast).toList();
        assertFalse(matches.isEmpty(), type.getSimpleName());
        return matches;
    }

    @AfterEach
    void closeWorld() throws Exception {
        SolRandom.setSeed(previousSeed);
        if (context != null) {
            context.close();
        }
    }
}
