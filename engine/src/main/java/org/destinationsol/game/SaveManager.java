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

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import org.destinationsol.Const;
import org.destinationsol.IniReader;
import org.destinationsol.SaveFiles;
import org.destinationsol.assets.Assets;
import org.destinationsol.assets.json.Json;
import org.destinationsol.files.HullConfigManager;
import org.destinationsol.game.item.Gun;
import org.destinationsol.game.item.ItemContainer;
import org.destinationsol.game.item.ItemManager;
import org.destinationsol.game.item.MercItem;
import org.destinationsol.game.item.SolItem;
import org.destinationsol.game.ship.SolShip;
import org.destinationsol.game.ship.hulls.HullConfig;
import org.destinationsol.modules.ModuleManager;
import org.destinationsol.ui.Waypoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terasology.context.annotation.API;
import org.terasology.gestalt.assets.ResourceUrn;
import org.terasology.gestalt.module.Module;
import org.terasology.gestalt.naming.Name;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@API
public class SaveManager {

    private static final Logger logger = LoggerFactory.getLogger(SaveManager.class);

    protected SaveManager() { }

    public static void writeShips(HullConfig hull, float money, List<SolItem> itemsList, Hero hero, HullConfigManager hullConfigManager) {
        writeShips(hull, money, itemsList, hero, hullConfigManager, hero.getPosition());
    }

    public static void writeShips(HullConfig hull, float money, List<SolItem> itemsList, Hero hero, HullConfigManager hullConfigManager, Vector2 spawnPosition) {
        writeShips(hull, money, itemsList, hero, hullConfigManager, spawnPosition, dataDirectory());
    }

    static void writeShips(HullConfig hull, float money, List<SolItem> itemsList, Hero hero,
                           HullConfigManager hullConfigManager, Vector2 spawnPosition, Path directory) {
        String hullName = hullConfigManager.getName(hull);
        logger.info("Saving ship: hull='{}', money={}, items={}", hullName, money, itemsList.size());

        writeMercs(hero, hullConfigManager, directory);

        String items = itemsToString(itemsList);

        String waypoints = waypointsToString(hero.getWaypoints());

        IniReader.write(directory.resolve(Const.SAVE_FILE_NAME), "hull", hullName, "money", money, "items", items,
                "x", spawnPosition.x, "y", spawnPosition.y, "waypoints", waypoints, "version", Const.VERSION);
    }

    // Legacy prevShip.ini format: (x,y)_red,green,blue separated by spaces.
    static String waypointsToString(List<Waypoint> waypoints) {
        StringBuilder sb = new StringBuilder();

        for(Waypoint waypoint : waypoints) {
            sb.append(waypoint.position.toString());
            sb.append('_');
            sb.append(waypoint.color.r);
            sb.append(',');
            sb.append(waypoint.color.g);
            sb.append(',');
            sb.append(waypoint.color.b);
            sb.append(' ');
        }

        return sb.toString();
    }

    static List<Waypoint> readWaypoints(String saved, TextureAtlas.AtlasRegion texture) {
        List<Waypoint> waypoints = new ArrayList<>();
        for (String entry : saved.split("\\s+")) {
            if (entry.isEmpty()) {
                continue;
            }
            String[] parts = entry.split("_", 2);
            if (parts.length != 2) {
                logger.warn("Skipping waypoint without a color");
                continue;
            }
            String[] rgb = parts[1].split(",", -1);
            if (rgb.length != 3) {
                logger.warn("Skipping waypoint with invalid color");
                continue;
            }
            Vector2 position;
            Color color;
            try {
                position = new Vector2().fromString(parts[0]);
                color = new Color(Float.parseFloat(rgb[0]), Float.parseFloat(rgb[1]), Float.parseFloat(rgb[2]), 1f);
            } catch (GdxRuntimeException | NumberFormatException invalid) {
                logger.warn("Skipping malformed waypoint", invalid);
                continue;
            }
            waypoints.add(new Waypoint(position, color, texture));
        }
        return waypoints;
    }

    /**
     * Encodes the given list of SolItems as a string.
     *
     * @param items A list of SolItems to be encoded as a string
     * @return A string of items suitable for saving
     */
    private static String itemsToString(List<SolItem> items) {
        StringBuilder sb = new StringBuilder();

        for (SolItem i : items) {
            sb.append(i.getCode());
            if (i.isEquipped() > 0) {
                sb.append("-").append(i.isEquipped());
            }
            sb.append(" ");
            // Save gun's loaded ammo
            if (i instanceof Gun) {
                Gun g = (Gun) i;
                if ((g.ammo > 0 || g.reloadAwait > 0) && !g.config.clipConf.infinite) {
                    sb.append(g.config.clipConf.code).append(" ");
                }
            }
        }

        return sb.toString();
    }

    /**
     * Writes the player's mercenaries to their JSON file.
     * The file will be created if it doesn't exist.
     *
     * @param hero The hero we're dealing with
     */
    private static void writeMercs(Hero hero, HullConfigManager hullConfigManager, Path directory) {
        ItemContainer mercenaries = hero.getMercs();
        logger.debug("Saving mercenaries...");

        List<JsonObject> jsons = new ArrayList<JsonObject>();

        for (List<SolItem> group : mercenaries) {
            for (SolItem item : group) {
                SolShip merc = ((MercItem) item).getSolShip();
                // Json fields
                String hullName = hullConfigManager.getName(merc.getHull().config);
                float money = merc.getMoney();

                ArrayList<SolItem> itemsList = new ArrayList<>();
                for (List<SolItem> itemGroup : merc.getItemContainer()) {
                    for (SolItem itemInGroup : itemGroup) {
                        itemsList.add(0, itemInGroup);
                    }
                }
                String items = itemsToString(itemsList);

                JsonObject json = new JsonObject();
                json.addProperty("hull", hullName);
                json.addProperty("money", money);
                json.addProperty("items", items);

                jsons.add(json);
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        String stringToWrite = gson.toJson(jsons);
        logger.debug("Writing {} mercenary/mercenaries to save", jsons.size());

        // Always replace the whole list, including an empty one, so dead
        // mercenaries cannot respawn from the previous checkpoint.
        SaveFiles.replace(directory.resolve(Const.MERC_SAVE_FILE),
                output -> output.write(stringToWrite.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * @param fileName The name of the file to get the resource path of
     * @return The path in the resource folder to the given file
     */
    public static String getResourcePath(String fileName) {
        Path root = dataDirectory();
        if (CheckpointStore.MEMBERS.contains(fileName)) {
            root = CheckpointStore.current(root);
        }
        return root.resolve(fileName).toString();
    }

    static Path dataDirectory() {
        return Path.of(DebugOptions.DEV_ROOT_PATH != null ? DebugOptions.DEV_ROOT_PATH : Gdx.files.getLocalStoragePath());
    }

    /**
     * Checks if a resource exists
     *
     * @param fileName Just the name of the resource, not the path
     * @return A boolean corresponding to the resources existence
     */
    public static boolean resourceExists(String fileName) {
        return new FileHandle(new File(getResourcePath(fileName))).exists();
    }

    /**
     * Tests if the game has a compatible previous ship (a game to continue)
     */
    public static boolean hasPreviousCompatibleShip() {
        return continuation().isPresent();
    }

    public static Optional<WorldConfig> continuation() {
        if (!resourceExists(Const.SAVE_FILE_NAME)) {
            return Optional.empty();
        }
        IniReader reader = new IniReader(Const.SAVE_FILE_NAME, null);
        String version = reader.getString("version", "");
        String hullName = reader.getString("hull", "");
        if (!version.split("\\.", 2)[0].equals(Const.VERSION.split("\\.", 2)[0]) || hullName.isBlank()) {
            return Optional.empty();
        }

        // Legacy ship-only saves used all installed modules. Never silently
        // replace an existing but unreadable world with a newly generated one.
        var world = resourceExists(Const.WORLD_SAVE_FILE_NAME) ? loadWorld()
                : Optional.of(new WorldConfig(ModuleManager.getEnvironmentStatic()));
        if (world.isEmpty()) {
            return Optional.empty();
        }
        try {
            ResourceUrn hull = new ResourceUrn(hullName);
            if (world.get().includes(hull)
                    && Assets.getAssetHelper().get(hull, Json.class).isPresent()) {
                return world;
            }
            logger.warn("Saved hull {} is unavailable in the selected modules", hullName);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid saved hull {}", hullName, e);
        }
        return Optional.empty();
    }

    /**
     * Load last saved ship from file
     */
    public static ShipConfig readShip(HullConfigManager hullConfigs, ItemManager itemManager) {
        logger.debug("Loading ship from save: {}", Const.SAVE_FILE_NAME);
        IniReader ir = new IniReader(Const.SAVE_FILE_NAME, null);

        String hullName = ir.getString("hull", null);
        if (hullName == null) {
            logger.warn("Save file missing 'hull' field, cannot load ship");
            return null;
        }

        HullConfig hull = hullConfigs.getConfig(hullName);
        if (hull == null) {
            logger.warn("Hull '{}' from save not found in configs, save may be corrupted", hullName);
            return null;
        }

        float money = ir.getFloat("money", 0);
        String itemsStr = ir.getString("items", "");

        float x = ir.getFloat("x", 0);
        float y = ir.getFloat("y", 0);
        Vector2 spawnPos = new Vector2(x, y);

        String waypoints = ir.getString("waypoints", "");

        logger.info("Ship loaded: hull='{}', money={}, spawnPos=({}, {})", hullName, money, x, y);
        return new ShipConfig(hull, itemsStr, money, 1, null, itemManager, spawnPos, waypoints);
    }

    /**
     * Saves the world to a file. Currently stores the seed used to generate the world,
     * the number of systems and the generators used.
     * @param worldConfig the current world configuration.
     */
    public static void saveWorld(WorldConfig worldConfig) {
        saveWorld(worldConfig, dataDirectory());
    }

    static void saveWorld(WorldConfig worldConfig, Path directory) {
        long seed = worldConfig.getSeed();
        Path fileName = directory.resolve(Const.WORLD_SAVE_FILE_NAME);

        JsonObject world = new JsonObject();
        world.addProperty("seed", seed);
        world.addProperty("systems", worldConfig.getNumberOfSystems());

        JsonArray solarSystemGenerators = new JsonArray();
        for (String solarSystemGenerator : worldConfig.getSolarSystemGenerators()) {
            solarSystemGenerators.add(solarSystemGenerator);
        }
        world.add("solarSystemGenerators", solarSystemGenerators);

        JsonArray featureGenerators = new JsonArray();
        for (String featureGenerator : worldConfig.getFeatureGenerators()) {
            featureGenerators.add(featureGenerator);
        }
        world.add("featureGenerators", featureGenerators);

        JsonArray modulesArray = new JsonArray();
        for (Name module : ModuleManager.getEnvironmentStatic().getModuleIdsOrderedByDependencies()) {
            // Exclude built-in modules
            if (module.compareTo("engine") != 0 && module.compareTo("nui") != 0) {
                modulesArray.add(module.toString());
            }
        }
        world.add("modules", modulesArray);

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        String stringToWrite = gson.toJson(world);

        SaveFiles.replace(fileName, output -> output.write(stringToWrite.getBytes(StandardCharsets.UTF_8)));
        logger.debug("Successfully saved the world file");
    }

    /**
     * Load the last saved world from file, or returns empty optional if there is no file
     */
    public static Optional<WorldConfig> loadWorld() {
        if (SaveManager.resourceExists(Const.WORLD_SAVE_FILE_NAME)) {
            try (JsonReader reader = new JsonReader(new FileReader(SaveManager.getResourcePath(Const.WORLD_SAVE_FILE_NAME), StandardCharsets.UTF_8))) {
                reader.setStrictness(Strictness.LENIENT); // without this it will fail with strange errors
                JsonObject world = JsonParser.parseReader(reader).getAsJsonObject();
                // Older saves always used all modules unconditionally.
                WorldConfig config = world.has("modules") ? new WorldConfig()
                        : new WorldConfig(ModuleManager.getEnvironmentStatic());

                if (world.has("seed")) {
                    config.setSeed(world.get("seed").getAsLong());
                }

                if (world.has("systems")) {
                    config.setNumberOfSystems(world.get("systems").getAsInt());
                }

                if (world.has("solarSystemGenerators")) {
                    List<String> solarSystemGenerators = new ArrayList<>();
                    for (JsonElement value : world.getAsJsonArray("solarSystemGenerators")) {
                        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                            solarSystemGenerators.add(value.getAsString());
                        }
                    }
                    config.setSolarSystemGenerators(solarSystemGenerators);
                }

                if (world.has("featureGenerators")) {
                    List<String> featureGenerators = new ArrayList<>();
                    for (JsonElement value : world.getAsJsonArray("featureGenerators")) {
                        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                            featureGenerators.add(value.getAsString());
                        }
                    }
                    config.setFeatureGenerators(featureGenerators);
                }

                if (world.has("modules")) {
                    Set<Module> modules = new HashSet<>();
                    for (JsonElement value : world.getAsJsonArray("modules")) {
                        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                            Module module = ModuleManager.getEnvironmentStatic().get(new Name(value.getAsString()));
                            if (module != null) {
                                modules.add(module);
                            } else {
                                logger.warn("The module \"" + value.getAsString() + "\" is missing!");
                            }
                        }
                    }
                    config.setModules(modules);
                }

                logger.debug("Successfully loaded the world file");
                return Optional.of(config);
            } catch (FileNotFoundException e) {
                logger.error("Cannot find world file", e);
            } catch (IOException | JsonParseException | IllegalStateException | ClassCastException | NumberFormatException e) {
                logger.warn("Cannot read saved world configuration", e);
            }
        }

        return Optional.empty();
    }
}
