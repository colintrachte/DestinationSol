// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.asteroid;

import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Contact;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.utils.Array;
import org.destinationsol.assets.sound.SpecialSounds;
import org.destinationsol.game.DmgType;
import org.destinationsol.game.FarObject;
import org.destinationsol.game.GameDrawer;
import org.destinationsol.game.SolContactListener;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.asteroid.procedural.AsteroidShape;
import org.destinationsol.game.asteroid.procedural.RockMesh;
import org.destinationsol.game.particle.DSParticleEmitter;
import org.destinationsol.testingUtilities.MockGL;
import org.destinationsol.testsupport.AssetsHelperInitializer;
import org.destinationsol.testsupport.Box2DInitializer;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AsteroidTest implements Box2DInitializer, AssetsHelperInitializer {
    private final SolGame game = mock(SolGame.class, RETURNS_DEEP_STUBS);
    private final TextureAtlas.AtlasRegion texture = mock(TextureAtlas.AtlasRegion.class);
    private AsteroidBuilder builder;
    private final List<SolObject> spawned = new ArrayList<>();
    private World world;

    @BeforeEach
    void setup() {
        MockGL.install();
        builder = new AsteroidBuilder();
        world = new World(Vector2.Zero, true);
        SpecialSounds sounds = mock(SpecialSounds.class);
        world.setContactListener(new SolContactListener(() -> game, sounds));
        when(game.getContext().get(SpecialSounds.class)).thenReturn(sounds);
        when(game.getObjectManager().getWorld()).thenReturn(world);
        when(game.getAsteroidBuilder()).thenReturn(builder);
        when(game.getTimeStep()).thenReturn(1f / 60);
        when(game.getPlanetManager().getNearestPlanet().getPosition()).thenReturn(new Vector2(50, 50));
        when(game.getItemMan().moneyToItems(anyFloat())).thenReturn(List.of());
        List<DSParticleEmitter> effects = List.of(mock(DSParticleEmitter.class), mock(DSParticleEmitter.class));
        when(game.getSpecialEffects().buildBodyEffs(anyFloat(), eq(game), any(), any())).thenReturn(effects);
        var objects = game.getObjectManager();
        doAnswer(call -> spawned.add(call.getArgument(0))).when(objects).addObjDelayed(any());
    }

    @AfterEach
    void close() {
        world.dispose();
    }

    private Asteroid rock(float x, float y) {
        RockMesh mesh = AsteroidShape.generate(1, .2f, 8, new Random(42));
        return builder.build(game, new Vector2(x, y), texture, 2, 0, 0, Vector2.Zero, null, mesh, Asteroid.maxLife(2));
    }

    private RockMesh mesh(Asteroid rock) {
        return ((ProceduralAsteroidDrawable) rock.getDrawables().getFirst()).mesh();
    }

    @Test
    void sceneryUsesRealMaterialAndParallaxWithoutPhysics() {
        when(game.getCam().getPosition()).thenReturn(new Vector2(1, 0));
        when(game.getObjectManager().getObjects()).thenReturn(List.of());
        for (boolean foreground : new boolean[]{true, false}) {
            FarObject far = builder.scenery(new Vector2(4, 0), null, foreground, new Random(17));
            SolObject object = far.toObject(game);
            assertFalse(far.hasBody());
            assertFalse(object.hasBody());
            assertFalse(object.receivesGravity());
            var drawable = object.getDrawables().getFirst();
            assertEquals("engine:rockMaterial", drawable.getTexture().name);
            GameDrawer drawer = mock(GameDrawer.class);
            drawable.prepare(object);
            drawable.draw(drawer, game);
            ArgumentCaptor<float[]> vertices = ArgumentCaptor.forClass(float[].class);
            verify(drawer).drawMesh(eq(drawable.getTexture()), vertices.capture(), any());
            assertEquals(foreground ? 5f : 3f, vertices.getValue()[0], .001f);
        }
        assertEquals(0, world.getBodyCount());
    }

    @Test
    void foregroundDoesNotCoverTheShip() {
        when(game.getCam().getPosition()).thenReturn(Vector2.Zero);
        SolObject ship = mock(SolObject.class);
        when(ship.hasBody()).thenReturn(true);
        when(ship.getPosition()).thenReturn(Vector2.Zero);
        when(game.getObjectManager().getObjects()).thenReturn(List.of(ship));
        SolObject near = builder.scenery(new Vector2(), null, true, new Random(9)).toObject(game);
        var drawable = near.getDrawables().getFirst();
        GameDrawer drawer = mock(GameDrawer.class);
        drawable.prepare(near);
        drawable.draw(drawer, game);
        verify(drawer, never()).drawMesh(any(), any(), any());
    }

    @Test
    void tinyHitOnlyRaisesDust() {
        Asteroid parent = rock(0, 0);
        RockMesh intact = mesh(parent);
        parent.receiveDmg(1, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        assertSame(intact, mesh(parent));
        assertTrue(spawned.isEmpty());
        verify(game.getSpecialEffects()).asteroidDust(eq(game), eq(Vector2.X), any(), anyFloat());
    }

    @Test
    void minorHitRemovesMaterialAndCreatesOnlyAFadingParticle() {
        Asteroid parent = rock(0, 0);
        float original = mesh(parent).area();
        parent.receiveDmg(6, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        assertTrue(mesh(parent).area() < original);
        assertEquals(1, world.getBodyCount());
        SolObject particle = spawned.getFirst();
        assertFalse(particle.hasBody());
        assertFalse(particle.shouldBeRemoved(game));
        for (int i = 0; i < 40; i++) {
            particle.getDrawables().getFirst().update(game, particle);
        }
        assertTrue(particle.shouldBeRemoved(game));

        FarObject distant = parent.toFarObject();
        parent.onRemove(game);
        Asteroid restored = (Asteroid) distant.toObject(game);
        assertSame(mesh(parent), mesh(restored));
        assertEquals(parent.getLife(), restored.getLife());
        assertEquals(parent.getPosition(), restored.getPosition());
    }

    @Test
    void returningRockWaitsForOccupiedPositionToClear() {
        Asteroid parent = rock(0, 0);
        FarAsteroid far = (FarAsteroid) parent.toFarObject();
        parent.onRemove(game);
        Asteroid blocker = rock(.1f, 0);
        assertFalse(far.canActivate(game));
        blocker.onRemove(game);
        assertTrue(far.canActivate(game));
        assertSame(mesh(parent), mesh((Asteroid) far.toObject(game)));
    }

    @Test
    void physicalChipHasClearanceAndBriefPairSpecificGrace() {
        Asteroid parent = rock(0, 0);
        Asteroid other = rock(5, 0);
        parent.receiveDmg(40, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        Asteroid chip = (Asteroid) spawned.getFirst();
        assertTrue(parent.isSeparatingFrom(chip));
        assertFalse(other.isSeparatingFrom(chip));
        for (int i = 0; i < 12; i++) {
            world.step(game.getTimeStep(), 6, 2);
            world.getContactList().forEach(c -> assertFalse(c.isTouching()));
            parent.update(game);
            chip.update(game);
        }
        assertFalse(parent.isSeparatingFrom(chip));
        assertEquals(1, spawned.size());
    }

    @Test
    void box2dRestoresSiblingContactsEvenIfStillTouching() {
        Asteroid parent = rock(0, 0);
        parent.receiveDmg(40, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        Asteroid chip = (Asteroid) spawned.getFirst();
        Array<Body> bodies = new Array<>();
        world.getBodies(bodies);
        for (Body body : bodies) {
            if (body.getUserData() == chip) {
                body.setTransform(chip.getPosition().cpy().sub(.13f, 0), 0);
            }
            body.setLinearVelocity(0, 0);
        }
        for (int step = 0; step < 6; step++) {
            boolean grace = parent.isSeparatingFrom(chip);
            world.step(game.getTimeStep(), 6, 2);
            boolean touching = false;
            for (Contact contact : world.getContactList()) {
                if (contact.isTouching()) {
                    touching = true;
                    assertEquals(!grace, contact.isEnabled());
                }
            }
            assertTrue(touching);
            if (!grace) {
                return;
            }
            parent.update(game);
            chip.update(game);
        }
        fail("Sibling contact stayed disabled");
    }

    @Test
    void obstructedChipFallsBackToAParticle() {
        Asteroid parent = rock(0, 0);
        rock(1.5f, 0);
        parent.receiveDmg(40, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        assertFalse(spawned.getFirst().hasBody());
        assertEquals(2, world.getBodyCount());
    }

    @Test
    void emptyCornerOfBoundingBoxDoesNotBlockAFragment() {
        Asteroid parent = rock(0, 0);
        rock(1.85f, 1.15f);
        parent.receiveDmg(40, game, Vector2.X, DmgType.ENERGY);
        parent.update(game);
        assertTrue(spawned.getFirst().hasBody());
    }

    @Test
    void multipleFixtureImpulsesApplyOnceAfterTheStep() {
        Asteroid parent = rock(0, 0);
        Asteroid other = rock(5, 0);
        float initial = parent.getLife();
        float mass = mesh(parent).area() * AsteroidBuilder.DENSITY;
        parent.handleContact(other, mass, game, Vector2.X);
        parent.handleContact(other, mass * .5f, game, Vector2.X);
        assertEquals(initial, parent.getLife());
        parent.update(game);
        assertEquals(initial - 2, parent.getLife(), .001f);
        parent.update(game);
        assertEquals(initial - 2, parent.getLife(), .001f);
    }

    @Test
    void lethalDamageSupersedesQueuedChipAndDoesNotCascade() {
        for (int i = 0; i < 36; i++) {
            Asteroid parent = rock(2.5f * (i % 6), 2.5f * (i / 6));
            Vector2 point = parent.getPosition().cpy().add(1, 0);
            parent.receiveDmg(35, game, point, DmgType.ENERGY);
            parent.receiveDmg(150, game, point, DmgType.ENERGY);
            parent.update(game);
            parent.onRemove(game);
        }
        assertEquals(72, spawned.size());
        assertEquals(72, world.getBodyCount());
        for (int i = 0; i < 60; i++) {
            world.step(game.getTimeStep(), 6, 2);
            for (SolObject child : spawned) {
                child.update(game);
                assertFalse(child.shouldBeRemoved(game));
            }
        }
        assertEquals(72, world.getBodyCount());
    }
}
