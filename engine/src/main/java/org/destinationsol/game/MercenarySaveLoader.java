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

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonParseException;
import org.destinationsol.files.HullConfigManager;
import org.destinationsol.game.item.ItemManager;
import org.destinationsol.game.item.MercItem;
import org.destinationsol.game.ship.hulls.HullConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static java.util.Collections.emptyList;
import static org.destinationsol.Const.MERC_SAVE_FILE;

/**
 * Loader for mercenary data from a json file in the save directory.
 */
class MercenarySaveLoader {
    private static final float MERCENARY_SHIP_DENSITY = -1f;
    private static final String NODE_HULL = "hull";
    private static final String NODE_ITEMS = "items";
    private static final String NODE_MONEY = "money";
    private static Logger logger = LoggerFactory.getLogger(MercenarySaveLoader.class);

    /**
     * Loads mercenaries from a save file in json format.
     * If the file does not exist or is empty an empty list is returned.
     *
     * @param hullConfigManager The config manager to resolve ship hulls.
     * @param itemManager       The item manager to be used in each ship config.
     * @return A list of all loaded mercenaries.
     */
    List<MercItem> loadMercenariesFromSave(HullConfigManager hullConfigManager, ItemManager itemManager) {
        if (!SaveManager.resourceExists(MERC_SAVE_FILE)) {
            return emptyList();
        }
        String path = SaveManager.getResourcePath(MERC_SAVE_FILE);
        if (new File(path).length() == 0) {
            return emptyList();
        }
        return read(Path.of(path), hullConfigManager, itemManager);
    }

    List<MercItem> read(Path path, HullConfigManager hulls, ItemManager items) {
        List<MercItem> result = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            JsonArray rows = new Gson().fromJson(reader, JsonArray.class);
            if (rows == null) {
                return result;
            }
            for (int i = 0; i < rows.size(); i++) {
                String hull = null;
                try {
                    var row = rows.get(i).getAsJsonObject();
                    hull = row.get(NODE_HULL).getAsString();
                    String cargo = row.get(NODE_ITEMS).getAsString();
                    float credits = row.get(NODE_MONEY).getAsFloat();
                    if (!Float.isFinite(credits)) {
                        throw new IllegalArgumentException("Invalid credits");
                    }
                    result.add(new MercItem(createShipConfig(hulls.getConfig(hull), cargo, credits, items)));
                } catch (RuntimeException invalid) {
                    // A legacy save may refer to a hull from a disabled module.
                    logger.warn("Skipping mercenary {} (hull {}) in {}", i, hull, path, invalid);
                }
            }
        } catch (IOException | JsonParseException e) {
            logger.error("Could not load mercenaries from {}", path, e);
        }
        return result;
    }

    private ShipConfig createShipConfig(HullConfig hullConfig, String items, float money, ItemManager itemManager) {
        return new ShipConfig(hullConfig, items, money, MERCENARY_SHIP_DENSITY, null, itemManager, null, "");
    }
}
