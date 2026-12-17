// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.projectile;

import com.badlogic.gdx.math.Vector2;
import org.destinationsol.game.DmgType;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.ship.SolShip;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class ProjectileTest {
    @Test
    void onlyTheLethalHitCanAwardAKillBeforeRemoval() {
        var game = mock(SolGame.class, RETURNS_DEEP_STUBS);
        var player = mock(SolShip.class, RETURNS_DEEP_STUBS);
        var victim = mock(SolShip.class, RETURNS_DEEP_STUBS);
        when(player.getPilot().isPlayer()).thenReturn(true);
        var hull = victim.getHull();
        hull.life = 5;
        doAnswer(hit -> {
            hull.life -= 3;
            return null;
        }).when(victim).receiveDmg(3, game, Vector2.Zero, DmgType.BULLET);
        for (int i = 0; i < 3; i++) {
            Projectile.damage(game, player, victim, 3, Vector2.Zero, DmgType.BULLET);
        }
        verify(victim, times(2)).receiveDmg(3, game, Vector2.Zero, DmgType.BULLET);
        verify(game.getFactionMan()).reportKill(player.getFaction(), victim.getFaction());
    }
}
