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
package org.destinationsol.game.asteroid;

import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import org.destinationsol.Const;
import org.destinationsol.assets.sound.SpecialSounds;
import org.destinationsol.common.SolColor;
import org.destinationsol.common.SolMath;
import org.destinationsol.common.SolRandom;
import org.destinationsol.game.DmgType;
import org.destinationsol.game.FarObject;
import org.destinationsol.game.RemoveController;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.asteroid.procedural.AsteroidFracture;
import org.destinationsol.game.asteroid.procedural.RockCollision;
import org.destinationsol.game.asteroid.procedural.RockMesh;
import org.destinationsol.game.drawables.Drawable;
import org.destinationsol.game.drawables.DrawableLevel;
import org.destinationsol.game.drawables.DrawableObject;
import org.destinationsol.game.item.Loot;
import org.destinationsol.game.item.MoneyItem;
import org.destinationsol.game.item.SolItem;
import org.destinationsol.game.particle.DSParticleEmitter;
import org.destinationsol.game.planet.Planet;
import org.destinationsol.game.planet.TileObject;

import java.util.ArrayList;
import java.util.List;

public class Asteroid implements SolObject {
    private static final float MIN_LOOT_SIZE = .25f;
    private static final float MIN_BURN_SZ = .3f;
    private static final float SZ_TO_LIFE = 40f;
    private static final float SPD_TO_ATM_DMG = SZ_TO_LIFE * .11f;
    private static final float MIN_FRAGMENT_AREA = .04f;
    private static final float SEPARATION_TIME = .05f;
    private static final float DUR = .5f;
    // Chips only break off parents at least this big...
    private static final float MIN_CHIP_PARENT_SZ = .4f;
    // ...when a single hit removes at least this fraction of max life. Atmosphere
    // burn and resting contacts deal damage every frame; without this gate (and
    // the cooldown below) they could cut the rock ~60 times a second and flood
    // the world with debris.
    private static final float CHIP_DMG_FRACTION = .02f;
    private static final float CHIP_COOLDOWN = .5f;

    private final Body body;
    private final Vector2 position;
    private final Vector2 velocity;
    private final ArrayList<Drawable> drawables;
    private final TextureAtlas.AtlasRegion texture;
    private final RemoveController removeController;
    private final DSParticleEmitter smokeSource;
    private final DSParticleEmitter fireSource;
    private final ProceduralAsteroidDrawable rock;
    private final Vector2 hitDirection = new Vector2();
    private float pendingDamage;
    private float contactDamage;
    private final Vector2 contactPoint = new Vector2();
    private Object separationGroup;
    private float separationTime;
    private float angle;
    private float life;
    private float size;
    private float chipCooldown;

    static float maxLife(float size) {
        return SZ_TO_LIFE * size * size;
    }

    Asteroid(SolGame game, TextureAtlas.AtlasRegion tex, Body body, float size, RemoveController removeController, ArrayList<Drawable> drawables,
             ProceduralAsteroidDrawable rock, float life) {
        texture = tex;
        this.removeController = removeController;
        this.drawables = drawables;
        this.body = body;
        this.size = size;
        this.rock = rock;
        this.life = life;
        position = new Vector2();
        velocity = new Vector2();
        setParamsFromBody();
        List<DSParticleEmitter> effects = game.getSpecialEffects().buildBodyEffs(size / 2, game, position, velocity);
        smokeSource = effects.get(0);
        fireSource = effects.get(1);
        this.drawables.addAll(smokeSource.getDrawables());
        this.drawables.addAll(fireSource.getDrawables());
    }

    @Override
    public Vector2 getPosition() {
        return position;
    }

    @Override
    public FarObject toFarObject() {
        float rotationSpeed = body.getAngularVelocity();
        return new FarAsteroid(texture, position, angle, removeController, size, velocity, rotationSpeed, rock == null ? null : rock.mesh(), life);
    }

    @Override
    public List<Drawable> getDrawables() {
        return drawables;
    }

    @Override
    public float getAngle() {
        return angle;
    }

    @Override
    public Vector2 getVelocity() {
        return velocity;
    }

    @Override
    public void handleContact(SolObject other, float absImpulse, SolGame game, Vector2 collPos) {
        float dmg;
        if (other instanceof TileObject && MIN_BURN_SZ < size) {
            dmg = life;
        } else {
            dmg = absImpulse / body.getMass() / DUR;
        }
        // A single impact can touch multiple triangle fixtures. Keep the peak
        // impulse of this step and copy the point before Box2D reuses its buffer.
        if (dmg > contactDamage) {
            contactDamage = dmg;
            contactPoint.set(collPos);
        }
    }

    @Override
    public String toDebugString() {
        return "Asteroid size: " + size;
    }

    @Override
    public Boolean isMetal() {
        return false;
    }

    @Override
    public boolean hasBody() {
        return true;
    }

    @Override
    public void update(SolGame game) {
        setParamsFromBody();
        if (separationTime > 0) {
            separationTime -= game.getTimeStep();
            if (separationTime <= 0) {
                separationGroup = null;
            }
        }
        if (contactDamage > 0) {
            receiveDmg(contactDamage, game, contactPoint, DmgType.CRASH);
            contactDamage = 0;
        }
        boolean burning = updateInAtm(game);
        smokeSource.setWorking(burning);
        fireSource.setWorking(burning);
        // Contact callbacks run inside World.step(). Queue only the impact
        // data there and change fixtures here, after Box2D unlocks the world.
        if (life > 0 && pendingDamage > 0) {
            if (size >= MIN_CHIP_PARENT_SZ && pendingDamage >= CHIP_DMG_FRACTION * maxLife(size)) {
                fracture(game, false);
                chipCooldown = CHIP_COOLDOWN;
            } else {
                // Small direct hits leave a dust puff at the surface without
                // spending the chip cooldown or creating another solid body.
                game.getSpecialEffects().asteroidDust(game, body.getWorldPoint(hitDirection).cpy(), velocity, size * .12f);
            }
            pendingDamage = 0;
        }
        if (chipCooldown > 0) {
            chipCooldown -= game.getTimeStep();
        }
    }

    private boolean updateInAtm(SolGame game) {
        Planet np = game.getPlanetManager().getNearestPlanet();
        float dst = np.getPosition().dst(position);
        if (np.getFullHeight() < dst) {
            return false;
        }
        if (MIN_BURN_SZ >= size) {
            return false;
        }

        float dmg = body.getLinearVelocity().len() * SPD_TO_ATM_DMG * game.getTimeStep();
        receiveDmg(dmg, game, null, DmgType.FIRE);
        return true;
    }

    private void setParamsFromBody() {
        position.set(body.getPosition());
        velocity.set(body.getLinearVelocity());
        angle = body.getAngle() * MathUtils.radDeg;
    }

    @Override
    public boolean shouldBeRemoved(SolGame game) {
        return life <= 0 || removeController != null && removeController.shouldRemove(position);
    }

    @Override
    public void onRemove(SolGame game) {
        game.getPartMan().finish(game, smokeSource, position);
        game.getPartMan().finish(game, fireSource, position);
        if (life <= 0) {
            fracture(game, true);
            if (size >= MIN_LOOT_SIZE) {
                dropLoot(game);
            }
        }
        body.getWorld().destroyBody(body);
        if (life <= 0) {
            game.getSpecialEffects().asteroidDust(game, position, velocity, size);
            float vol = SolMath.clamp(size / .5f);
            game.getSoundManager().play(game, game.getContext().get(SpecialSounds.class).asteroidCrack, null, this, vol);
        }
    }

    private void dropLoot(SolGame game) {
        float thrMoney = size * 40f * SolRandom.randomFloat(.3f, 1);

        for (MoneyItem mi : game.getItemMan().moneyToItems(thrMoney)) {
            throwLoot(game, mi);
        }
    }

    // Packing overlapping rocks into the parent's footprint creates a quadratic
    // burst of fixture pairs. The cut guarantees clearance between the pieces.
    // Query other solid bodies before building either half, including bodies
    // already created this frame but still queued for ObjectManager registration.
    private void fracture(SolGame game, boolean destroyed) {
        if (rock == null || size < MIN_CHIP_PARENT_SZ) {
            return;
        }
        RockMesh mesh = rock.mesh();
        float fraction = pendingDamage / maxLife(size);
        float depth = destroyed ? .47f : MathUtils.clamp(.085f + fraction * .7f, .1f, .38f);
        AsteroidFracture cut = AsteroidFracture.cut(mesh, hitDirection.isZero() ? Vector2.X : hitDirection, depth);
        if (cut == null) {
            return;
        }
        Vector2 normal = cut.normal().cpy().rotateRad(body.getAngle());
        Vector2 chipPos = body.getWorldPoint(cut.chip().offset()).cpy().mulAdd(normal, RockCollision.GAP);
        Vector2 restPos = body.getWorldPoint(cut.remainder().offset()).cpy();
        RockMesh chip = cut.chip().mesh();
        RockMesh rest = cut.remainder().mesh();
        float chipFraction = chip.area() / mesh.area();
        float chipSize = size * (float) Math.sqrt(chipFraction);
        float restSize = size * (float) Math.sqrt(1 - chipFraction);
        boolean solidChip = (destroyed || fraction >= .12f) && chip.area() >= MIN_FRAGMENT_AREA
                && RockCollision.canPlace(body.getWorld(), body, chip, chipPos, body.getAngle());
        boolean solidRest = destroyed && rest.area() >= MIN_FRAGMENT_AREA
                && RockCollision.canPlace(body.getWorld(), body, rest, restPos, body.getAngle());
        Object group = new Object();

        // Each piece inherits translation and the tangential velocity at its
        // centroid. Opposite kicks weighted by area preserve net momentum.
        Vector2 chipVel = body.getLinearVelocityFromLocalPoint(cut.chip().offset()).cpy()
                .mulAdd(normal, .5f * (1 - chipFraction));
        Vector2 restVel = body.getLinearVelocityFromLocalPoint(cut.remainder().offset()).cpy()
                .mulAdd(normal, -.5f * chipFraction);
        eject(game, chip, chipSize, chipPos, chipVel, solidChip, group);
        if (destroyed) {
            eject(game, rest, restSize, restPos, restVel, solidRest, group);
            return;
        }

        // Keep the same object and drawable so waypoints, effects and render
        // registrations continue to follow the damaged rock.
        while (body.getFixtureList().size > 0) {
            body.destroyFixture(body.getFixtureList().peek());
        }
        size = restSize;
        life = Math.min(life, maxLife(size));
        body.setTransform(restPos, body.getAngle());
        RockCollision.attach(body, rest, AsteroidBuilder.DENSITY, Const.FRICTION);
        body.setLinearVelocity(restVel);
        rock.setMesh(rest);
        setParamsFromBody();
        if (solidChip) {
            separate(group);
        }
    }

    private void eject(SolGame game, RockMesh piece, float pieceSize, Vector2 pos, Vector2 speed,
                       boolean solid, Object group) {
        if (solid) {
            Asteroid child = game.getAsteroidBuilder().build(game, pos, texture, pieceSize, angle,
                    body.getAngularVelocity(), speed, removeController, piece, maxLife(pieceSize));
            child.separate(group);
            game.getObjectManager().addObjDelayed(child);
        } else {
            ProceduralAsteroidDrawable particle = new ProceduralAsteroidDrawable(piece, texture, SolColor.WHITE, DrawableLevel.PART_FG_0);
            particle.fadeOut(angle, .55f);
            game.getObjectManager().addObjDelayed(new DrawableObject(List.of(particle), pos, speed, removeController, true, false));
        }
    }

    private void separate(Object group) {
        separationGroup = group;
        separationTime = SEPARATION_TIME;
    }

    public boolean isSeparatingFrom(Asteroid other) {
        return separationGroup != null && separationGroup == other.separationGroup;
    }

    private void throwLoot(SolGame game, SolItem item) {
        // A random offset inside the old asteroid can overlap either new half.
        // Search outward from its center, reserving the loot box's half diagonal.
        float radius = item.getItemType().sz * .71f + RockCollision.GAP;
        float angle = SolRandom.randomFloat(360);
        Vector2 lootPosition = new Vector2();
        for (int attempt = 0; attempt < 48; attempt++, angle += 137.5f) {
            float distance = (rock == null ? size / 2 : rock.getRadius()) + radius * (1 + attempt / 6);
            SolMath.fromAl(lootPosition, angle, distance);
            lootPosition.add(position);
            if (RockCollision.canPlaceBox(body.getWorld(), body, lootPosition, item.getItemType().sz / 2)) {
                Vector2 lootVelocity = new Vector2();
                SolMath.fromAl(lootVelocity, angle, SolRandom.randomFloat(0, Loot.MAX_SPD));
                lootVelocity.add(velocity);
                Loot loot = game.getLootBuilder().build(game, lootPosition, item, lootVelocity, Loot.MAX_LIFE,
                        SolRandom.randomFloat(Loot.MAX_ROT_SPD), null);
                game.getObjectManager().addObjDelayed(loot);
                return;
            }
        }
    }

    @Override
    public void receiveDmg(
        float dmg,
        SolGame game,
        Vector2 hitPos,
        DmgType dmgType
    ) {
        if (life <= 0 || dmg <= 0) {
            return;
        }
        life -= dmg;
        boolean surfaceHit = hitPos != null && dmgType != DmgType.FIRE
                && (dmgType != DmgType.CRASH || dmg >= CHIP_DMG_FRACTION * maxLife(size));
        if (life <= 0 || (surfaceHit && chipCooldown <= 0 && dmg > pendingDamage)) {
            pendingDamage = dmg;
            hitDirection.setZero();
            if (hitPos != null) {
                hitDirection.set(body.getLocalPoint(hitPos));
            }
        }

        game.getContext()
            .get(SpecialSounds.class)
            .playHit(game, this, hitPos, dmgType);
    }

    @Override
    public boolean receivesGravity() {
        return true;
    }

    @Override
    public void receiveForce(Vector2 force, SolGame game, boolean acc) {
        if (acc) {
            force.scl(body.getMass());
        }
        body.applyForceToCenter(force, true);
    }

    public float getLife() {
        return life;
    }
}
