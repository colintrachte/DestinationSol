/*
 * Copyright 2025 The Terasology Foundation
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.destinationsol.game.faction;

import org.destinationsol.assets.AssetHelper;
import org.destinationsol.assets.json.Json;
import org.destinationsol.assets.json.Validator;
import org.json.JSONObject;
import org.slf4j.LoggerFactory;
import org.terasology.gestalt.assets.ResourceUrn;

import javax.inject.Inject;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public class FactionsConfigs {
    public final Map<ResourceUrn, Faction> factionConfigs;

    @Inject
    public FactionsConfigs(AssetHelper assetHelper) {
        this(assetHelper.listAssets(Json.class, "factions").stream()
                        .map(resource -> Validator.getValidatedJSON(resource.toString(), "engine:schemaFactions")).toList(),
                id -> FactionConfig.load(id, assetHelper.get(id, Json.class).orElseThrow().getJsonValue()));
    }

    FactionsConfigs(Iterable<JSONObject> definitions, Function<ResourceUrn, Faction> loadFaction) {
        factionConfigs = new HashMap<>();
        Map<ResourceUrn, Map<ResourceUrn, Integer>> relations = new HashMap<>();
        for (JSONObject rootNode : definitions) {
            for (String factionName : rootNode.keySet()) {
                ResourceUrn id = new ResourceUrn(factionName);
                factionConfigs.computeIfAbsent(id, loadFaction);
                JSONObject declared = rootNode.getJSONObject(factionName).optJSONObject("relations");
                if (declared != null) {
                    Map<ResourceUrn, Integer> targets = relations.computeIfAbsent(id, ignored -> new HashMap<>());
                    for (String key : declared.keySet()) {
                        targets.put(new ResourceUrn(key), declared.getInt(key));
                    }
                }
            }
        }

        // References can point into another module. Resolve every explicit direction
        // before deriving symmetric or default relations for the remaining pairs.
        relations.forEach((id, targets) -> targets.forEach((otherId, value) -> {
            Faction other = factionConfigs.get(otherId);
            if (other == null) {
                LoggerFactory.getLogger(FactionsConfigs.class).warn("Faction {} references missing faction {}", id, otherId);
            } else {
                factionConfigs.get(id).setRelation(other, value);
            }
        }));

        for (Faction faction : factionConfigs.values()) {
            for (Faction otherFaction : factionConfigs.values()) {
                if (faction.isAwareOf(otherFaction) && otherFaction.isAwareOf(faction)) {
                    // Asymmetric relationships are explicitly allowed.
                    continue;
                }

                if (faction.isAwareOf(otherFaction) && !otherFaction.isAwareOf(faction)) {
                    otherFaction.setRelation(faction, faction.getRelation(otherFaction));
                } else if (!faction.isAwareOf(otherFaction) && otherFaction.isAwareOf(faction)) {
                    faction.setRelation(otherFaction, otherFaction.getRelation(faction));
                } else {
                    int factionRelation = faction.getRelation(otherFaction);
                    int otherFactionRelation = otherFaction.getRelation(faction);

                    // The simplified rules of uncertain Destination Sol diplomacy:
                    //   - If both are friendly, the stronger positivity will prevail.
                    //   - If both are hostile, the stronger hostility will prevail.
                    //   - If your enemy is hostile to you, you must be hostile to your enemy.
                    //   - Neutrality is considered friendly.
                    int relation = (factionRelation >= 0 && otherFactionRelation >= 0) ?
                            Math.max(factionRelation, otherFactionRelation) :
                            Math.min(factionRelation, otherFactionRelation);
                    faction.setRelation(otherFaction, relation);
                    otherFaction.setRelation(faction, relation);
                }
            }
        }
    }
}
