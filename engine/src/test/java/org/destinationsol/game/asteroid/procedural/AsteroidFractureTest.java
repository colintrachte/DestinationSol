// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.asteroid.procedural;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.World;
import org.destinationsol.testsupport.Box2DInitializer;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class AsteroidFractureTest implements Box2DInitializer {
    @Test
    void repeatedCutsPreserveAreaTextureAndFixtureMass() {
        World world = new World(Vector2.Zero, true);
        try {
            Random rng = new Random(412);
            int cuts = 0;
            for (int i = 0; i < 250; i++) {
                RockMesh rock = AsteroidShape.generate(1, .45f, 6 + i % 4, rng);
                Vector2 origin = new Vector2();
                for (int j = 0; j < 6; j++) {
                    Vector2 direction = Vector2.X.cpy().rotateDeg(rng.nextFloat() * 360);
                    AsteroidFracture cut = AsteroidFracture.cut(rock, direction, j == 5 ? .47f : .15f);
                    if (cut == null) {
                        continue;
                    }
                    cuts++;
                    assertEquals(rock.area(), cut.remainder().mesh().area() + cut.chip().mesh().area(), .00001f);
                    Body a = checkPiece(world, cut.remainder(), origin, 1);
                    Body b = checkPiece(world, cut.chip(), origin, 1);
                    b.setTransform(b.getPosition().cpy().mulAdd(cut.normal(), RockCollision.GAP), 0);
                    world.step(1f / 60, 6, 2);
                    world.step(1f / 60, 6, 2);
                    world.getContactList().forEach(contact -> assertFalse(contact.isTouching()));
                    world.destroyBody(a);
                    world.destroyBody(b);
                    rock = cut.remainder().mesh();
                    origin.add(cut.remainder().offset());
                }
            }
            assertTrue(cuts > 1300, "Too many rejected cuts: " + cuts);
        } finally {
            world.dispose();
        }
    }

    private Body checkPiece(World world, AsteroidFracture.Piece piece, Vector2 origin, float radius) {
        RockMesh mesh = piece.mesh();
        Vector2 offset = piece.offset().cpy().add(origin);
        for (int i = 0; i < mesh.vertices.length; i += 2) {
            assertEquals((mesh.vertices[i] + offset.x + radius) / (2 * radius), mesh.uvs[i], .00001f);
            assertEquals((mesh.vertices[i + 1] + offset.y + radius) / (2 * radius), mesh.uvs[i + 1], .00001f);
        }
        BodyDef def = new BodyDef();
        def.type = BodyDef.BodyType.DynamicBody;
        def.position.set(piece.offset());
        Body body = world.createBody(def);
        RockCollision.attach(body, mesh, 10, .3f);
        assertEquals(mesh.area() * 10, body.getMass(), .0001f);
        assertTrue(body.getInertia() > 0);
        return body;
    }

    @Test
    void obliqueSliversAtBeltScalesAreEitherRejectedOrHaveValidFixtures() {
        World world = new World(Vector2.Zero, true);
        try {
            Random random = new Random(12345);
            for (float radius : new float[]{.2f, .6f, 1.2f}) {
                int accepted = 0;
                for (int i = 0; i < 100; i++) {
                    RockMesh rock = AsteroidShape.generate(radius, .4f, 8, random);
                    var cut = AsteroidFracture.cut(rock, new Vector2(1, .7f), random.nextFloat(.001f, .12f));
                    if (cut != null) {
                        accepted++;
                        world.destroyBody(checkPiece(world, cut.chip(), Vector2.Zero, radius));
                        world.destroyBody(checkPiece(world, cut.remainder(), Vector2.Zero, radius));
                    }
                }
                assertTrue(accepted > 0);
            }
        } finally {
            world.dispose();
        }
    }

    @Test
    void unusableCutsLeaveTheRockIntact() {
        RockMesh rock = AsteroidShape.generate(1, 0, 8, new Random(1));
        assertNull(AsteroidFracture.cut(rock, Vector2.Zero, .5f));
        assertNull(AsteroidFracture.cut(rock, Vector2.X, .000001f));
        assertNull(AsteroidFracture.cut(rock, Vector2.X, 1));
    }
}
