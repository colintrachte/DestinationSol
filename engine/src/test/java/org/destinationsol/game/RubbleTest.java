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

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import org.destinationsol.assets.Assets;
import org.destinationsol.game.drawables.Drawable;
import org.destinationsol.game.drawables.DrawableManager;
import org.destinationsol.game.drawables.DrawableLevel;
import org.destinationsol.game.drawables.RectSprite;
import org.destinationsol.testingUtilities.BodyUtilities;
import org.destinationsol.testingUtilities.MockGL;
import org.destinationsol.testsupport.AssetsHelperInitializer;
import org.destinationsol.testsupport.Box2DInitializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RubbleTest implements AssetsHelperInitializer, Box2DInitializer {

    private ArrayList<Drawable> drawables;

    private SolObject subject;
    private SolGame game;

    @BeforeEach
    public void setUp() {
        MockGL.install();
        game = Mockito.mock(SolGame.class);
        subject = createRubble();
    }

    private SolObject createRubble() {
        drawables = new ArrayList<>(1);
        drawables.add(new RectSprite(Assets.listTexturesMatching("engine:rubble_.*").get(0), 1, 1, 1, new Vector2(), DrawableLevel.PART_FG_0, 0, 0, Color.WHITE, false));
        return new Rubble(BodyUtilities.createDummyBody(), drawables);
    }

    @Test
    void overlappingRemovalRequestsDisposeOneBodyOnlyOnce() throws Exception {
        SolCam camera = Mockito.mock(SolCam.class);
        Mockito.when(camera.getPosition()).thenReturn(new Vector2());
        DrawableManager renderer = Mockito.mock(DrawableManager.class);
        try (ObjectManager objects = new ObjectManager(null, null, renderer, camera)) {
            SolObject debris = Mockito.mock(Rubble.class);
            objects.addObjNow(game, debris);
            objects.addObjDelayed(debris);
            objects.removeObjDelayed(debris);
            objects.removeObjDelayed(debris);
            objects.update(game, 1f / 60);
            assertTrue(objects.getObjects().isEmpty());
            Mockito.verify(debris).onRemove(game);
            Mockito.verify(renderer).removeObject(debris);
        }
    }

    @Test
    public void getPosition() {
        // Default position of dummy bodies is (1f, 0f)
        // Epsilon testing because of float accuracy
        assertTrue(subject.getPosition().epsilonEquals(1f, 0f, 0.01f));
    }

    @Test
    public void toFarObject() {
        // For performance reasons, rubbles should not persist while offscreen.
        // They are pretty tiny in terms of gameplay, after all, so they don't even need to persist
        assertNull(subject.toFarObject());
    }

    @Test
    public void getDrawables() {
        assertEquals(subject.getDrawables(), drawables);
    }

    @Test
    public void getAngle() {
        // 30° is the default angle of dummyBody
        assertEquals(subject.getAngle(), 30f, 0.25f);
    }

    @Test
    public void getSpeed() {
        Body body = BodyUtilities.createDummyBody();
        body.setLinearVelocity(1f, 2f);
        final Rubble rubble = new Rubble(body, drawables);
        assertTrue(rubble.getVelocity().epsilonEquals(1f, 2f, 0.01f));
        assertTrue(subject.getVelocity().epsilonEquals(0f, 0f, 0.01f));
    }

    @Test
    public void handleContact() {
        // Rubbles are not big enough to cause damage or get damage or anything, so this just shouldn't crash
        subject.handleContact(new Rubble(BodyUtilities.createDummyBody(), drawables), 10f, game, new Vector2(0f, 0f));
    }

    @Test
    public void isMetal() {
        // Rubbles are so tiny that no sound should be played when one hits anything
        assertNull(subject.isMetal());
    }

    @Test
    public void hasBody() {
        assertTrue(subject.hasBody());
    }

    @Test
    public void update() {
        // Just should not throw exception - all the moving and stuff is handled by body, this has just to exist
        subject.update(game);
    }

    @Test
    public void shouldBeRemoved() {
        // This should persist for as long as seen/loaded
        assertFalse(subject.shouldBeRemoved(game));
    }

    @Test
    public void onRemove() {
        // I guess this just should not crash
        new Rubble(BodyUtilities.createDummyBody(), drawables).onRemove(game);
    }

    @Test
    public void receiveDmg() {
        // Rubbles have no health, and thus receiveDamage() just should not crash
        subject.receiveDmg(100, game, null, DmgType.BULLET);
    }

    @Test
    public void receivesGravity() {
        // When ship is shattered in gravity, its Rubbles should fall to the ground
        assertTrue(subject.receivesGravity());
    }

    @Test
    public void receiveForce() {
        Body body = BodyUtilities.createDummyBody();
        // The dummy bodies share a world and spawn at the same position.
        body.getFixtureList().first().setSensor(true);
        body.getFixtureList().first().setDensity(2f);
        body.resetMassData();
        Rubble rubble = new Rubble(body, drawables);
        rubble.receiveForce(new Vector2(2f, 0f), game, false);
        rubble.receiveForce(new Vector2(0f, 2f), game, true);
        body.getWorld().step(0.1f, 6, 2);
        // Force scales inversely with mass, acceleration does not.
        Vector2 velocity = rubble.getVelocity().cpy();
        rubble.onRemove(game);
        assertEquals(0.1f, velocity.x, 0.001f);
        assertEquals(0.2f, velocity.y, 0.001f);
    }

    @AfterEach
    public void finish() {
        subject.onRemove(game);
    }
}
