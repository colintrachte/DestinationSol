// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.faction;

import org.destinationsol.game.FactionManager;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.terasology.gestalt.assets.ResourceUrn;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FactionsConfigsTest {
    private static final ResourceUrn A = new ResourceUrn("first:a");
    private static final ResourceUrn B = new ResourceUrn("second:b");
    private static final ResourceUrn PLAYER = new ResourceUrn("engine:player");

    private static Faction load(ResourceUrn id) {
        return new Faction(id, id.toString(), "", null, 0, List.of(), Map.of());
    }

    @Test
    void crossModuleRelationsPreserveBothDirectionsInEitherOrder() {
        JSONObject first = new JSONObject("""
                {"first:a":{"relations":{"second:b":-50, "missing:faction":3}}}
                """);
        JSONObject second = new JSONObject("""
                {"second:b":{"relations":{"first:a":25}}}
                """);
        for (var files : List.of(List.of(first, second), List.of(second, first))) {
            var factions = new FactionsConfigs(files, FactionsConfigsTest::load).factionConfigs;
            assertEquals(-50, factions.get(A).getRelation(factions.get(B)));
            assertEquals(25, factions.get(B).getRelation(factions.get(A)));
            assertFalse(factions.get(A).isAwareOf(null));
        }
    }

    @Test
    void hostilityAndReputationApplyOnlyToAffectedFactions() {
        var configs = new FactionsConfigs(List.of(new JSONObject("""
                {"first:a":{"relations":{"second:b":-50}}, "second:b":{}, "engine:player":{}, "third:c":{}}
                """)), FactionsConfigsTest::load);
        var manager = new FactionManager(configs);
        var player = configs.factionConfigs.get(PLAYER);
        var target = configs.factionConfigs.get(A);
        var rival = configs.factionConfigs.get(B);
        assertEquals(-50, rival.getRelation(target));
        for (float damage : new float[]{0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, 1f, 10f}) {
            manager.reportEvent(player, target, DefaultReputationEvent.DAMAGED_SHIP, damage);
        }
        assertEquals(-3, target.getRelation(player));
        manager.reportKill(player, target);
        assertEquals(-23, target.getRelation(player));
        assertEquals(5, rival.getRelation(player));
        assertEquals(0, configs.factionConfigs.get(new ResourceUrn("third:c")).getRelation(player));
    }
}
