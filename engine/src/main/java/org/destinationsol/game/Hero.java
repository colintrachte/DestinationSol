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
import org.destinationsol.GameOptions;
import org.destinationsol.assets.music.OggMusicManager;
import org.destinationsol.common.SolException;
import org.destinationsol.game.faction.Faction;
import org.destinationsol.game.input.Pilot;
import org.destinationsol.game.item.Armor;
import org.destinationsol.game.item.Engine;
import org.destinationsol.game.item.ItemContainer;
import org.destinationsol.game.item.Shield;
import org.destinationsol.game.item.SolItem;
import org.destinationsol.game.ship.FarShip;
import org.destinationsol.game.ship.ShipAbility;
import org.destinationsol.game.ship.ShipRepairer;
import org.destinationsol.game.ship.SolShip;
import org.destinationsol.game.ship.hulls.Hull;
import org.destinationsol.game.ship.hulls.HullConfig;
import org.destinationsol.ui.Waypoint;

import java.util.ArrayList;

/**
 * A wrapper class for the Hero, that handles the normal and transcendent ships transparently.
 */
public class Hero {
    private SolShip shipHero;
    private StarPort.Transcendent transcendentHero;
    private final ItemContainer mercs = new ItemContainer();
    private FarShip transcendentHeroShip;
    private boolean isTranscendent;
    private boolean isDead;
    private boolean isInvincible;
    private final ArrayList<Waypoint> waypoints = new ArrayList<>();

    public Hero(SolShip shipHero, SolGame solGame) {
        if (shipHero == null) {
            throw new SolException("Something is trying to create the hero when there is no ship linked to him.");
        }
        setSolShip(shipHero, solGame);
    }

    public void initialise(SolGame game) {
    }

    public void setTranscendent(StarPort.Transcendent transcendentHero) {
        this.transcendentHero = transcendentHero;
        transcendentHeroShip = transcendentHero.getShip();
        isTranscendent = true;
    }

    public void setSolShip(SolShip hero, SolGame solGame) {
        isDead = false;
        transcendentHero = null;
        transcendentHeroShip = null;
        this.shipHero = hero;
        isTranscendent = false;
        if (shipHero.getTradeContainer() != null) {
            throw new SolException("Hero is not supposed to have TradeContainer.");
        }
        GameOptions options = solGame.getSolApplication().getOptions();
        //Satisfying unit tests
        if (hero.getHull() != null) {
            solGame.getSolApplication().getMusicManager().registerModuleMusic(hero.getHull().getHullConfig().getInternalName().split(":")[0], options);
        }
        solGame.getSolApplication().getMusicManager().playMusic(OggMusicManager.GAME_MUSIC_SET, options);
    }

    public void changeHull(SolGame game, HullConfig config, boolean keepMomentum) {
        SolShip old = getShip();
        Hull hull = old.getHull();
        var cargo = old.getItemContainer();

        // Reuse the equipped engine if it matches the new hull type; otherwise unequip it
        // to prevent it remaining flagged as equipped in the item container.
        Engine current = hull.getEngine();
        Engine engine = current;
        if (current == null || current.isBig() != (config.getType() == HullConfig.Type.BIG)) {
            Engine.Config fallback = config.getEngineConfig();
            engine = null;
            if (fallback != null) {
                for (var group : cargo) {
                    if (fallback.exampleEngine.isSame(group.getFirst())) {
                        engine = (Engine) group.getFirst();
                        break;
                    }
                }
                if (engine == null) {
                    engine = fallback.exampleEngine.copy();
                }
            }
        }
        SolShip replacement = game.getShipBuilder().build(game, old.getPosition(),
                keepMomentum ? old.getVelocity() : new Vector2(), old.getAngle(), keepMomentum ? old.getRotationSpeed() : 0,
                old.getPilot(), cargo, config, config.getMaxLife(), hull.getGun(false), hull.getGun(true), null,
                engine, new ShipRepairer(), old.getMoney(), null, old.getShield(), old.getArmor());
        if (current != null && current != engine) {
            current.setEquipped(0);
        }
        if (engine != null && !cargo.contains(engine)) {
            cargo.add(engine);
        }
        game.getObjectManager().removeObjDelayed(old);
        game.getObjectManager().addObjDelayed(replacement);
        setSolShip(replacement, game);
    }

    public boolean isTranscendent() {
        return isTranscendent;
    }

    public boolean isNonTranscendent() {
        return !isTranscendent;
    }

    public Pilot getPilot() {
        return isTranscendent ? transcendentHeroShip.getPilot() : shipHero.getPilot();
    }

    public SolShip getShip() {
        if (isTranscendent) {
            throw new SolException("Something is trying to get a SolShip hero while the hero is in Transcendent state.");
        }
        return shipHero;
    }

    public SolShip getShipUnchecked() {
        return shipHero;
    }

    public Faction getFaction() {
        return getPilot().getFaction();
    }

    public StarPort.Transcendent getTranscendentHero() {
        if (!isTranscendent) {
            throw new SolException("Something is trying to get a Transcendent hero while the hero is in SolShip state.");
        }
        return transcendentHero;
    }

    public float getAngle() {
        return isTranscendent ? transcendentHeroShip.getAngle() : shipHero.getAngle();
    }

    public Shield getShield() {
        return isTranscendent ? transcendentHeroShip.getShield() : shipHero.getShield();
    }

    public Armor getArmor() {
        return isTranscendent ? transcendentHeroShip.getArmor() : shipHero.getArmor();
    }

    public ShipAbility getAbility() {
        assertNonTranscendent();
        return shipHero.getAbility();
    }

    public float getAbilityAwait() {
        assertNonTranscendent();
        return shipHero.getAbilityAwait();
    }

    public boolean canUseAbility() {
        assertNonTranscendent();
        return shipHero.canUseAbility();
    }

    public Vector2 getVelocity() {
        return isTranscendent ? transcendentHero.getVelocity() : shipHero.getVelocity();
    }

    public float getAcceleration() {
        assertNonTranscendent();
        return shipHero.getAcceleration();
    }

    public Vector2 getPosition() {
        return isTranscendent ? transcendentHero.getPosition() : shipHero.getPosition();
    }

    public void addWaypoint(Waypoint waypoint) {
        waypoints.add(waypoint);
    }

    public ArrayList<Waypoint> getWaypoints() {
        return waypoints;
    }

    public void removeWaypoint(Waypoint waypoint) {
        if (waypoints.contains(waypoint)) {
            waypoints.remove(waypoint);
        }
    }

    public Hull getHull() {
        assertNonTranscendent();
        return shipHero.getHull();
    }

    public float getLife() {
        return isTranscendent ? transcendentHeroShip.getLife() : shipHero.getLife();
    }

    public float getRotationAcceleration() {
        assertNonTranscendent();
        return shipHero.getRotationAcceleration();
    }

    public float getRotationSpeed() {
        assertNonTranscendent();
        return shipHero.getRotationSpeed();
    }

    public float getMoney() {
        return isTranscendent ? transcendentHeroShip.getMoney() : shipHero.getMoney();
    }

    public void setMoney(float money) {
        assertNonTranscendent();
        shipHero.setMoney(money);
    }

    public ItemContainer getMercs() {
        assertNonTranscendent();
        return mercs;
    }

    public ItemContainer getItemContainer() {
        return isTranscendent ? transcendentHeroShip.getIc() : shipHero.getItemContainer();
    }

    public void die() {
        isDead = true;
    }

    public boolean maybeEquip(SolGame game, SolItem item, boolean equip) {
        assertNonTranscendent();
        return shipHero.maybeEquip(game, item, equip);
    }

    public boolean maybeEquip(SolGame game, SolItem item, boolean secondarySlot, boolean equip) {
        assertNonTranscendent();
        return shipHero.maybeEquip(game, item, secondarySlot, equip);
    }

    public boolean maybeUnequip(SolGame game, SolItem item, boolean equip) {
        assertNonTranscendent();
        return shipHero.maybeUnequip(game, item, equip);
    }

    public boolean maybeUnequip(SolGame game, SolItem item, boolean secondarySlot, boolean equip) {
        assertNonTranscendent();
        return shipHero.maybeUnequip(game, item, secondarySlot, equip);
    }

    private void assertNonTranscendent() {
        if (isTranscendent) {
            throw new SolException("Something is trying to get a property of hero that doesn't exist in transcendent state, while the hero is in transcendent state.");
        }
    }

    public boolean isDead() {
        return isDead;
    }

    public boolean isAlive() {
        return !isDead;
    }

    public boolean isInvincible() {
        return isInvincible;
    }

    public void setInvincible(boolean b) {
        isInvincible = b;
    }
}
