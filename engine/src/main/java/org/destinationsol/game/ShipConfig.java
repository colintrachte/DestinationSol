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
package org.destinationsol.game;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.assets.Assets;
import org.destinationsol.assets.json.Json;
import org.destinationsol.assets.json.Validator;
import org.destinationsol.files.HullConfigManager;
import org.destinationsol.game.item.ItemManager;
import org.destinationsol.game.ship.hulls.HullConfig;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.LoggerFactory;
import org.terasology.gestalt.assets.ResourceUrn;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

public class ShipConfig {
    public final HullConfig hull;
    public final String items;
    public final int money;
    private final float credits;
    public float density;
    public final ShipConfig guard;
    public final float dps;
    public Vector2 spawnPos;
    private final String waypoints;

    public ShipConfig(HullConfig hull, String items, int money, float density, ShipConfig guard, ItemManager itemManager, String waypoints) {
        this(hull, items, (float) money, density, guard, itemManager, null, waypoints);
    }

    // Module content historically uses integer starting money. A saved
    // balance can also include fractional proceeds from trading.
    public ShipConfig(HullConfig hull, String items, float credits, float density, ShipConfig guard,
                      ItemManager itemManager, Vector2 spawnPos, String waypoints) {
        this.credits = credits;
        this.spawnPos = spawnPos;
        this.hull = hull;
        this.items = items;
        this.money = (int) credits;
        this.density = density;
        this.guard = guard;
        this.waypoints = waypoints;
        dps = HardnessCalc.getShipConfDps(this, itemManager);
    }

    public ShipConfig(HullConfig hull, String items, int money, float density, ShipConfig guard, ItemManager itemManager, Vector2 spawnPos, String waypoints) {
        this(hull, items, (float) money, density, guard, itemManager, spawnPos, waypoints);
    }

    public Vector2 getSpawnPos() {
        return spawnPos;
    }

    public float getCredits() {
        return credits;
    }

    public int getMoney() {
        return money;
    }

    public HullConfig getHull() {
        return hull;
    }

    public String getItems() {
        return items;
    }

    public String getWaypoints() {
        return waypoints;
    }

    public static ArrayList<ShipConfig> loadList(JSONArray shipListJson, HullConfigManager hullConfigs, ItemManager itemManager) {
        ArrayList<ShipConfig> res = new ArrayList<>();
        if (shipListJson == null) {
            return res;
        }
        for (int i = 0; i < shipListJson.length(); i++) {
            JSONObject shipNode = shipListJson.getJSONObject(i);
            ShipConfig c = load(hullConfigs, shipNode, itemManager);
            res.add(c);
        }
        return res;
    }

    public static ShipConfig load(HullConfigManager hullConfigs, String shipName, ItemManager itemManager) {
        return load(hullConfigs, playerSpawns(urn -> true).get(shipName), itemManager);
    }

    // The menu previews a subset of the installed modules. Gameplay resolves
    // the same names after the selected environment has been loaded.
    public static Map<String, JSONObject> playerSpawns(Predicate<ResourceUrn> include) {
        Map<String, JSONObject> spawns = new LinkedHashMap<>();
        // Gestalt applies overrides before discovery. Break ties between independent
        // modules by URN so the menu and game agree across classpath and JAR scans.
        var sources = Assets.getAssetHelper().listAssets(Json.class, "playerSpawnConfig").stream()
                .sorted(java.util.Comparator.comparing(ResourceUrn::toString)).toList();
        for (ResourceUrn urn : sources) {
            if (include.test(urn)) {
                JSONObject config = Validator.getValidatedJSON(urn.toString(), "engine:schemaPlayerSpawnConfig");
                for (String name : config.keySet().stream().sorted().toList()) {
                    if (spawns.putIfAbsent(name, config.getJSONObject(name)) != null) {
                        LoggerFactory.getLogger(ShipConfig.class).warn("Ignoring duplicate player ship '{}' in {}", name, urn);
                    }
                }
            }
        }
        return spawns;
    }

    public static ShipConfig load(HullConfigManager hullConfigs, JSONObject rootNode, ItemManager itemManager) {
        if (rootNode == null) {
            return null;
        }

        String hullName = rootNode.getString("hull");
        HullConfig hull = hullConfigs.getConfig(hullName);

        ShipConfig guard;
        if (rootNode.has("guard")) {
            guard = load(hullConfigs, rootNode.getJSONObject("guard"), itemManager);
        } else {
            guard = null;
        }

        String items = rootNode.getString("items");
        int money = rootNode.optInt("money", 0);
        float density = (float) rootNode.optDouble("density", -1);

        return new ShipConfig(hull, items, money, density, guard, itemManager, "");
    }
}
