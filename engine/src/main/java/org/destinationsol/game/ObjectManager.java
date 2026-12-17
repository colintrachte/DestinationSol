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

import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Box2DDebugRenderer;
import com.badlogic.gdx.physics.box2d.World;
import org.destinationsol.Const;
import org.destinationsol.common.DebugCol;
import org.destinationsol.common.SolColor;
import org.destinationsol.common.SolMath;
import org.destinationsol.game.asteroid.FarAsteroid;
import org.destinationsol.game.drawables.Drawable;
import org.destinationsol.game.drawables.DrawableManager;
import org.destinationsol.game.drawables.FarDrawable;
import org.destinationsol.game.ship.FarShip;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;

public class ObjectManager implements UpdateAwareSystem, AutoCloseable{
    private static final Logger logger = LoggerFactory.getLogger(ObjectManager.class);
    private static final float MAX_RADIUS_RECALC_AWAIT = 1f;
    private final List<SolObject> myObjs;
    private final LinkedHashSet<SolObject> myToRemove;
    private final List<SolObject> myToAdd;
    private final List<Runnable> myDelayedActions;
    private final List<FarObjData> myFarObjs;
    private final List<FarShip> myFarShips;
    private final List<StarPort.FarStarPort> myFarPorts;
    private final World myWorld;
    private Box2DDebugRenderer myDr;
    private final HashMap<SolObject, Float> myRadii;

    private float myFarEndDist;
    private float myFarBeginDist;
    private float myRadiusRecalcAwait;

    private final DrawableManager drawableManager;
    private final SolCam solCam;

    @Inject
    public ObjectManager(SolContactListener contactListener, FactionManager factionManager, DrawableManager drawableManager, SolCam solCam) {
        myObjs = new ArrayList<>();
        myToRemove = new LinkedHashSet<>();
        myToAdd = new ArrayList<>();
        myDelayedActions = new ArrayList<>();
        myFarObjs = new ArrayList<>();
        myFarShips = new ArrayList<>();
        myFarPorts = new ArrayList<>();
        myWorld = new World(new Vector2(0, 0), true);
        myWorld.setContactListener(contactListener);
        myWorld.setContactFilter(new SolContactFilter(factionManager));
        myRadii = new HashMap<>();

        this.drawableManager = drawableManager;
        this.solCam = solCam;
    }

    public boolean containsFarObj(FarObject fo) {
        for (FarObjData fod : myFarObjs) {
            if (fod.fo == fo) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void update(SolGame game, float timeStep) {
        addRemove(game);

        myWorld.step(timeStep, 6, 2);

        Vector2 camPos = solCam.getPosition();
        myFarEndDist = 1.5f * solCam.getViewDistance();
        myFarBeginDist = 1.33f * myFarEndDist;

        boolean recalcRad = false;
        if (myRadiusRecalcAwait > 0) {
            myRadiusRecalcAwait -= timeStep;
        } else {
            myRadiusRecalcAwait = MAX_RADIUS_RECALC_AWAIT;
            recalcRad = true;
        }

        for (SolObject o : myObjs) {
            // Another object may already have transferred this ship to a port.
            if (isPendingRemoval(o)) {
                continue;
            }
            o.update(game);
            SolMath.checkVectorsTaken(o);
            List<Drawable> drawables = o.getDrawables();
            for (Drawable drawable : drawables) {
                drawable.update(game, o);
            }

            final Hero hero = game.getHero();
            if (o.shouldBeRemoved(game)) {
                removeObjDelayed(o);
                if (hero.isAlive() && hero.isNonTranscendent() && o == hero.getShip()) {
                    hero.die();
                }
                continue;
            }
            if (isFar(o, camPos)) {
                if (hero.isAlive() && hero.isNonTranscendent() && o != hero.getShip()) {
                    FarObject fo = o.toFarObject();
                    if (fo != null) {
                        addFarObjNow(fo);
                    }
                    removeObjDelayed(o);
                    continue;
                }
            }
            if (recalcRad) {
                recalcRadius(o);
            }
        }

        for (Iterator<FarObjData> it = myFarObjs.iterator(); it.hasNext(); ) {
            FarObjData fod = it.next();
            FarObject fo = fod.fo;
            fo.update(game);
            SolMath.checkVectorsTaken(fo);
            if (fo.shouldBeRemoved(game)) {
                removeFo(it, fo);
                continue;
            }
            if (isNear(fod, camPos, timeStep)) {
                if (fo instanceof FarAsteroid asteroid && !asteroid.canActivate(game)) {
                    fod.delay = .25f;
                    continue;
                }
                SolObject o = fo.toObject(game);
                // Rarely a far object can produce a null sol object because the instance it references no longer exists.
                if (o != null) {
                    // Ensure that StarPorts are added straight away so that we can see if they overlap
                    if (o instanceof StarPort) {
                        addObjNow(game, o);
                    } else {
                        addObjDelayed(o);
                    }
                }
                removeFo(it, fo);
            }
        }
        addRemove(game);
    }

    private void removeFo(Iterator<FarObjData> it, FarObject fo) {
        it.remove();
        if (fo instanceof FarShip) {
            myFarShips.remove(fo);
        }
        if (fo instanceof StarPort.FarStarPort) {
            myFarPorts.remove(fo);
        }
    }

    private void recalcRadius(SolObject o) {
        float rad = DrawableManager.radiusFromDrawables(o.getDrawables());
        myRadii.put(o, rad);
    }

    public float getPresenceRadius(SolObject o) {
        Float res = getRadius(o);
        return res + Const.MAX_MOVE_SPD * (MAX_RADIUS_RECALC_AWAIT - myRadiusRecalcAwait);
    }

    // Shared by world placement and saved positions. The optional result holds
    // the exclusion circle for the candidate centre, including its own radius.
    boolean overlapsBody(Vector2 position, float radius, SolObject ignore, Circle result) {
        for (SolObject object : getObjects()) {
            if (object != ignore && object.hasBody()
                    && overlaps(position, object.getPosition(), radius + getRadius(object), result)) {
                return true;
            }
        }
        for (FarObjData data : getFarObjs()) {
            FarObject object = data.fo;
            if (object.hasBody() && overlaps(position, object.getPosition(), radius + object.getRadius(), result)) {
                return true;
            }
        }
        return false;
    }

    private static boolean overlaps(Vector2 position, Vector2 center, float distance, Circle result) {
        if (position.dst2(center) >= distance * distance) {
            return false;
        }
        if (result != null) {
            result.set(center, distance);
        }
        return true;
    }

    Vector2 clearSpawnPosition(Vector2 start, float radius, SolObject ignore) {
        Vector2 position = new Vector2(start);
        Circle obstacle = new Circle();
        Vector2 direction = null;
        // Keep moving along the first escape direction. Passing the far edge
        // of each circle means a second blocker cannot push us back into it.
        int remaining = getObjects().size() + getFarObjs().size();
        while (remaining-- > 0 && overlapsBody(position, radius, ignore, obstacle)) {
            if (direction == null) {
                Vector2 offset = new Vector2(position).sub(obstacle.x, obstacle.y);
                direction = offset.len2() < 0.001f ? new Vector2(1, 0) : offset.nor();
            }
            float projection = (position.x - obstacle.x) * direction.x + (position.y - obstacle.y) * direction.y;
            position.mulAdd(direction, obstacle.radius + 1f - projection);
        }
        return position;
    }

    public Float getRadius(SolObject o) {
        Float res = myRadii.get(o);
        if (res == null) {
            throw new AssertionError("no radius for " + o);
        }
        return res;
    }

    private void addRemove(SolGame game) {
        for (SolObject o : myToRemove) {
            removeObjNow(game, o);
        }
        myToRemove.clear();

        for (SolObject o : myToAdd) {
            addObjNow(game, o);
        }
        myToAdd.clear();

        if (!myDelayedActions.isEmpty()) {
            List<Runnable> actions = new ArrayList<>(myDelayedActions);
            myDelayedActions.clear();
            for (Runnable action : actions) {
                action.run();
            }
        }
    }

    private void removeObjNow(SolGame game, SolObject o) {
        // Contact, expiry and the far transition can request removal together.
        // A native body and its drawables have exactly one owner.
        if (!myObjs.remove(o)) {
            return;
        }
        myRadii.remove(o);
        if (game.getSoundManager() != null) {
            game.getSoundManager().stopSource(o);
        }
        o.onRemove(game);
        drawableManager.removeObject(o);
    }

    public void addObjNow(SolGame game, SolObject o) {
        //if (DebugOptions.ASSERTIONS && myObjs.contains(o)) {
        //    throw new AssertionError("This object is already contained in the list of objects to add now!");
       //}
        if (myRadii.containsKey(o)) {
            return;
        }
        myObjs.add(o);
        recalcRadius(o);
        drawableManager.addObject(o);
    }

    private boolean isNear(FarObjData fod, Vector2 camPos, float ts) {
        if (fod.delay > 0) {
            fod.delay -= ts;
            return false;
        }
        FarObject fo = fod.fo;
        float r = fo.getRadius() * fod.depth;
        float dst = fo.getPosition().dst(camPos) - r;
        if (dst < myFarEndDist) {
            return true;
        }
        fod.delay = (dst - myFarEndDist) / (2 * Const.MAX_MOVE_SPD);
        return false;
    }

    private boolean isFar(SolObject o, Vector2 camPos) {
        float r = getPresenceRadius(o);
        List<Drawable> drawables = o.getDrawables();
        if (drawables != null && drawables.size() > 0) {
            r *= drawables.get(0).getLevel().depth;
        }
        float dst = o.getPosition().dst(camPos) - r;
        return myFarBeginDist < dst;
    }

    public void drawDebug(GameDrawer drawer) {
        if (DebugOptions.DRAW_OBJ_BORDERS) {
            drawDebug0(drawer);
        }
        if (DebugOptions.OBJ_INFO) {
            drawDebugStrings(drawer);
        }

        if (DebugOptions.DRAW_PHYSIC_BORDERS) {
            drawer.end();
            if (myDr == null) {
                myDr = new Box2DDebugRenderer();
            }
            myDr.render(myWorld, solCam.getMtx());
            drawer.begin();
        }
    }

    private void drawDebugStrings(GameDrawer drawer) {
        float fontSize = solCam.getDebugFontSize();
        for (SolObject o : myObjs) {
            Vector2 position = o.getPosition();
            String ds = o.toDebugString();
            if (ds != null) {
                drawer.drawString(ds, position.x, position.y, fontSize, true, SolColor.WHITE);
            }
        }
        for (FarObjData fod : myFarObjs) {
            FarObject fo = fod.fo;
            Vector2 position = fo.getPosition();
            String ds = fo.toDebugString();
            if (ds != null) {
                drawer.drawString(ds, position.x, position.y, fontSize, true, SolColor.G);
            }
        }
    }

    private void drawDebug0(GameDrawer drawer) {
        float lineWidth = solCam.getRealLineWidth();
        float vh = solCam.getViewHeight();
        for (SolObject o : myObjs) {
            Vector2 position = o.getPosition();
            float r = getRadius(o);
            drawer.drawCircle(drawer.debugWhiteTexture, position, r, DebugCol.OBJ, lineWidth, vh);
            drawer.drawLine(drawer.debugWhiteTexture, position.x, position.y, o.getAngle(), r, DebugCol.OBJ, lineWidth);
        }
        for (FarObjData fod : myFarObjs) {
            FarObject fo = fod.fo;
            drawer.drawCircle(drawer.debugWhiteTexture, fo.getPosition(), fo.getRadius(), DebugCol.OBJ_FAR, lineWidth, vh);
        }
        drawer.drawCircle(drawer.debugWhiteTexture, solCam.getPosition(), myFarBeginDist, SolColor.WHITE, lineWidth, vh);
        drawer.drawCircle(drawer.debugWhiteTexture, solCam.getPosition(), myFarEndDist, SolColor.WHITE, lineWidth, vh);
    }

    public List<SolObject> getObjects() {
        return myObjs;
    }

    /**
     * Commits {@code action} to all (non-far) {@link SolObject}s whose squared distance to {@code fromObject} is less than {@code squaredDistance}.
     *
     * @param squaredDistance If the distance between any object and {@code fromObject} is less than this,
     *                        the {@code action} will be executed with that object as the argument.
     * @param fromObject      The point of reference. This is <b>not</b> exempt from the {@code action}.
     * @param action          The action to commit to {@code fromObject}.
     */
    public void doToAllCloserThan(float squaredDistance, SolObject fromObject, Consumer<SolObject> action) {
        for (SolObject obj : myObjs) {
            if (fromObject.getPosition().dst2(obj.getPosition()) < squaredDistance) {
                action.accept(obj);
            }
        }
    }

    public void addObjDelayed(SolObject p) {
        //if (DebugOptions.ASSERTIONS && myToAdd.contains(p)) {
        //    throw new AssertionError("This object is already contained in the list of objects to add!");
        //}
        if (!myRadii.containsKey(p)) {
            myToAdd.add(p);
        }
    }

    public boolean isPendingRemoval(SolObject object) {
        return myToRemove.contains(object);
    }

    public void removeObjDelayed(SolObject obj) {
        //if (DebugOptions.ASSERTIONS && myToRemove.contains(obj)) {
        //    throw new AssertionError("This object is already contained in the list of objects to remove!");
        //}
        myToRemove.add(obj);
    }

    /**
     * Queues an action to run once the physics world is guaranteed not to be stepping.
     * Box2D forbids creating/destroying bodies while {@code World.step()} is on the call
     * stack (e.g. from a {@code ContactListener} callback); use this to defer such work
     * from contact-driven code instead of mutating the world directly.
     */
    public void runDelayed(Runnable action) {
        myDelayedActions.add(action);
    }

    public World getWorld() {
        return myWorld;
    }

    public void resetDelays() {
        for (FarObjData data : myFarObjs) {
            data.delay = 0;
        }

    }

    public List<FarObjData> getFarObjs() {
        return myFarObjs;
    }

    public void addFarObjNow(FarObject fo) {
        float depth = 1f;
        if (fo instanceof FarDrawable) {
            List<Drawable> drawables = ((FarDrawable) fo).getDrawables();
            if (drawables != null && drawables.size() > 0) {
                depth = drawables.get(0).getLevel().depth;
            }
        }
        FarObjData fod = new FarObjData(fo, depth);
        myFarObjs.add(fod);
        if (fo instanceof FarShip) {
            myFarShips.add((FarShip) fo);
        }
        if (fo instanceof StarPort.FarStarPort) {
            myFarPorts.add((StarPort.FarStarPort) fo);
        }
    }

    public List<FarShip> getFarShips() {
        return myFarShips;
    }

    public List<StarPort.FarStarPort> getFarPorts() {
        return myFarPorts;
    }

    @Override
    public void close() throws Exception {
        logger.debug("Disposing physics world");
        if (myDr != null) {
            myDr.dispose();
        }
        myWorld.dispose();
    }
}
