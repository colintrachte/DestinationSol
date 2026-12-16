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
package org.destinationsol.ui.nui.screens.mainMenu;

import com.badlogic.gdx.graphics.g2d.Animation;
import org.destinationsol.SolApplication;
import org.destinationsol.assets.Assets;
import org.destinationsol.game.ShipConfig;
import org.destinationsol.game.WorldConfig;
import org.destinationsol.modules.ModuleManager;
import org.destinationsol.ui.nui.NUIManager;
import org.destinationsol.ui.nui.NUIScreenLayer;
import org.destinationsol.ui.nui.widgets.KeyActivatedButton;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terasology.nui.Canvas;
import org.terasology.nui.backends.libgdx.GDXInputUtil;
import org.terasology.nui.backends.libgdx.LibGDXTexture;
import org.terasology.nui.widgets.UIButton;
import org.terasology.nui.widgets.UIImage;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

public class NewShipScreen extends NUIScreenLayer {
    private static final Logger logger = LoggerFactory.getLogger(NewShipScreen.class);
    private final SolApplication solApplication;
    private final ModuleManager moduleManager;
    private int playerSpawnConfigIndex = 0;
    private List<String> shipNames = List.of();
    private Map<String, JSONObject> spawns = Map.of();
    private WorldConfig worldConfig;
    private UIImage preview;
    private Animation<LibGDXTexture> previewAnimation;
    private float previewTime;

    @Inject
    public NewShipScreen(SolApplication solApplication, ModuleManager moduleManager) {
        this.solApplication = solApplication;
        this.moduleManager = moduleManager;
    }

    @Override
    public void initialise() {
        preview = find("shipPreviewImage", UIImage.class);
        worldConfig = new WorldConfig(moduleManager.getEnvironment());

        UIButton systemsButton = find("systemsButton", UIButton.class);
        systemsButton.setText("Systems: " + worldConfig.getNumberOfSystems());
        systemsButton.subscribe(button -> {
            int systemCount = (worldConfig.getNumberOfSystems() + 1) % 10;
            if (systemCount < 2) {
                systemCount = 2;
            }
            worldConfig.setNumberOfSystems(systemCount);
            ((UIButton)button).setText("Systems: " + worldConfig.getNumberOfSystems());
        });

        find("startingShipButton", UIButton.class).subscribe(button -> {
            if (!shipNames.isEmpty()) {
                playerSpawnConfigIndex = (playerSpawnConfigIndex + 1) % shipNames.size();
                showSelection();
            }
        });

        UIButton modulesButton = find("modulesButton", UIButton.class);
        modulesButton.subscribe(button -> {
            ModulesScreen modulesScreen = solApplication.getMenuScreens().modules;
            modulesScreen.setSelectedModules(worldConfig.getModules());
            nuiManager.setScreen(modulesScreen);
        });

        // NOTE: The original code used getKeyEscape() for both the "OK" and "Cancel" buttons. This was probably a mistake.
        KeyActivatedButton okButton = find("okButton", KeyActivatedButton.class);
        okButton.setKey(GDXInputUtil.GDXToNuiKey(solApplication.getOptions().getKeyShoot()));
        okButton.subscribe(button -> {
            if (shipNames.isEmpty()) {
                return;
            }
            LoadingScreen loadingScreen = solApplication.getMenuScreens().loading;
            loadingScreen.setMode(false, shipNames.get(playerSpawnConfigIndex), true, worldConfig);
            nuiManager.setScreen(loadingScreen);
        });

        KeyActivatedButton cancelButton = find("cancelButton", KeyActivatedButton.class);
        cancelButton.setKey(GDXInputUtil.GDXToNuiKey(solApplication.getOptions().getKeyEscape()));
        cancelButton.subscribe(button -> {
            nuiManager.setScreen(solApplication.getMenuScreens().newGame);
        });
    }

    @Override
    public void onAdded() {
        worldConfig.setSeed(System.currentTimeMillis());

        String currentShip = shipNames.isEmpty() ? null : shipNames.get(playerSpawnConfigIndex);
        spawns = ShipConfig.playerSpawns(worldConfig::includes);
        shipNames = List.copyOf(spawns.keySet());
        // Restore selection if the ship is still available, otherwise reset to first.
        playerSpawnConfigIndex = currentShip == null ? 0 : Math.max(0, shipNames.indexOf(currentShip));
        showSelection();
    }

    private void showSelection() {
        UIButton change = find("startingShipButton", UIButton.class);
        previewAnimation = null;
        previewTime = 0;
        change.setEnabled(!shipNames.isEmpty());
        find("okButton", KeyActivatedButton.class).setEnabled(!shipNames.isEmpty());
        if (shipNames.isEmpty()) {
            change.setText("Enable a ship module");
            preview.setImage(null);
            return;
        }

        String ship = shipNames.get(playerSpawnConfigIndex);
        change.setText("Starting Ship: " + ship);
        try {
            var animation = Assets.getAnimation(spawns.get(ship).getString("hull"));
            if (animation == null) {
                throw new IllegalArgumentException("Missing hull texture");
            }
            previewAnimation = Assets.uiAnimation(animation);
            preview.setImage(previewAnimation.getKeyFrame(0));
        } catch (RuntimeException e) {
            logger.error("Failed to load ship texture for {}", ship, e);
            preview.setImage(null);
        }
    }

    @Override
    public void update(float delta) {
        super.update(delta);
        if (previewAnimation != null && previewAnimation.getKeyFrames().length > 1) {
            previewTime += delta;
            preview.setImage(previewAnimation.getKeyFrame(previewTime, true));
        }
        solApplication.getMenuBackgroundManager().update();
    }

    @Override
    public void onDraw(Canvas canvas) {
        try (NUIManager.LegacyUiDrawerWrapper wrapper = nuiManager.getLegacyUiDrawer()) {
            solApplication.getMenuBackgroundManager().draw(wrapper.getUiDrawer());
        }

        super.onDraw(canvas);
    }

    @Override
    protected boolean escapeCloses() {
        return false;
    }
}
