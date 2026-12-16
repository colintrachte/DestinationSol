// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.asteroid.procedural;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.CircleShape;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.FixtureDef;
import com.badlogic.gdx.physics.box2d.PolygonShape;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.utils.FloatArray;

// Builds exact collision for a procedural rock by attaching one Box2D triangle
// fixture per fan triangle. Because each triangle is convex (and small), the
// union reproduces the rock's concave silhouette precisely - the drawn shape and
// the physical shape are literally the same geometry.
//
// Note: this creates triangleCount() fixtures, so keep the perimeter point count
// modest (roughly 8-16) for asteroids. For very small rubble a single circle
// fixture is cheaper; switch on size at the call site.
public final class RockCollision {

    // Roughly four pixels at the usual space zoom, independent of current zoom.
    public static final float GAP = .04f;

    private RockCollision() {
    }

    // Box2D's broad phase includes padded boxes. A nearby wall or another
    // fragment can occupy a corner of the box without touching the rock.
    public static boolean canPlace(World world, Body ignored, RockMesh mesh, Vector2 pos, float angle) {
        FloatArray outline = new FloatArray(mesh.perimeter.length);
        Vector2 point = new Vector2();
        for (int i = 0; i < mesh.perimeter.length; i += 2) {
            point.set(mesh.perimeter[i], mesh.perimeter[i + 1]).rotateRad(angle).add(pos);
            outline.add(point.x, point.y);
        }
        return canPlace(world, ignored, outline, pos, mesh.radius + GAP);
    }

    // Loot fixtures are axis-aligned squares at birth. Using the same polygon
    // test avoids rejecting the whole drop because a padded box grazes it.
    public static boolean canPlaceBox(World world, Body ignored, Vector2 pos, float halfSize) {
        FloatArray outline = new FloatArray(8);
        outline.add(pos.x - halfSize, pos.y - halfSize);
        outline.add(pos.x + halfSize, pos.y - halfSize);
        outline.add(pos.x + halfSize, pos.y + halfSize);
        outline.add(pos.x - halfSize, pos.y + halfSize);
        return canPlace(world, ignored, outline, pos, halfSize + GAP);
    }

    private static boolean canPlace(World world, Body ignored, FloatArray outline, Vector2 pos, float radius) {
        boolean[] free = {true};
        world.QueryAABB(fixture -> {
            free[0] = fixture.getBody() == ignored || fixture.isSensor() || !overlaps(outline, fixture);
            return free[0];
        }, pos.x - radius, pos.y - radius, pos.x + radius, pos.y + radius);
        return free[0];
    }

    private static boolean overlaps(FloatArray outline, Fixture fixture) {
        Body body = fixture.getBody();
        if (fixture.getShape() instanceof CircleShape circle) {
            Vector2 center = body.getWorldPoint(circle.getPosition());
            return Intersector.isPointInPolygon(outline.items, 0, outline.size, center.x, center.y)
                    || nearEdge(outline, center.x, center.y, circle.getRadius() + GAP);
        }
        if (!(fixture.getShape() instanceof PolygonShape polygon)) {
            // Edges and chains have no filled interior. Keep the conservative box.
            return true;
        }
        FloatArray other = new FloatArray(2 * polygon.getVertexCount());
        Vector2 point = new Vector2();
        for (int i = 0; i < polygon.getVertexCount(); i++) {
            polygon.getVertex(i, point);
            Vector2 vertex = body.getWorldPoint(point);
            if (nearEdge(outline, vertex.x, vertex.y, GAP)) {
                return true;
            }
            other.add(vertex.x, vertex.y);
        }
        for (int i = 0; i < outline.size; i += 2) {
            if (nearEdge(other, outline.items[i], outline.items[i + 1], GAP)) {
                return true;
            }
        }
        return Intersector.intersectPolygons(outline, other);
    }

    private static boolean nearEdge(FloatArray polygon, float x, float y, float gap) {
        float[] p = polygon.items;
        for (int i = 0; i < polygon.size; i += 2) {
            int j = (i + 2) % polygon.size;
            if (Intersector.distanceSegmentPoint(p[i], p[i + 1], p[j], p[j + 1], x, y) < gap) {
                return true;
            }
        }
        return false;
    }

    // Box2D accepts up to eight vertices. Use one fixture when the complete
    // outline is strictly convex, keeping the exact triangle fallback for dents.
    public static void attach(Body body, RockMesh mesh, float density, float friction) {
        if (mesh.perimeterCount > 8 || !isConvex(mesh.perimeter)) {
            attachTriangleFixtures(body, mesh, 1f, density, friction);
            return;
        }
        PolygonShape polygon = new PolygonShape();
        try {
            polygon.set(mesh.perimeter);
            body.createFixture(polygon, density).setFriction(friction);
        } finally {
            polygon.dispose();
        }
    }

    private static boolean isConvex(float[] xy) {
        for (int i = 0; i < xy.length; i += 2) {
            int j = (i + 2) % xy.length;
            int k = (i + 4) % xy.length;
            float cross = (xy[j] - xy[i]) * (xy[k + 1] - xy[j + 1])
                    - (xy[j + 1] - xy[i + 1]) * (xy[k] - xy[j]);
            if (cross <= 0) {
                return false;
            }
        }
        return true;
    }

    public static void attachTriangleFixtures(Body body, RockMesh mesh, float scale, float density, float friction) {
        float[] tri = new float[6];
        PolygonShape shape = new PolygonShape();
        for (int t = 0; t < mesh.triangleCount(); t++) {
            int i0 = mesh.indices[t * 3] * 2;
            int i1 = mesh.indices[t * 3 + 1] * 2;
            int i2 = mesh.indices[t * 3 + 2] * 2;

            tri[0] = mesh.vertices[i0] * scale;
            tri[1] = mesh.vertices[i0 + 1] * scale;
            tri[2] = mesh.vertices[i1] * scale;
            tri[3] = mesh.vertices[i1 + 1] * scale;
            tri[4] = mesh.vertices[i2] * scale;
            tri[5] = mesh.vertices[i2 + 1] * scale;

            shape.set(tri);
            FixtureDef fd = new FixtureDef();
            fd.shape = shape;
            // Density is applied after every fixture exists (see below), not here -
            // a nonzero density would make Box2D recompute the body's mass data
            // immediately inside this createFixture() call, against whatever lopsided
            // subset of triangles has been attached so far.
            fd.density = 0f;
            fd.friction = friction;
            body.createFixture(fd);
        }
        shape.dispose();

        // Box2D recomputes mass data (mass, center, rotational inertia) automatically
        // whenever a fixture with density > 0 is created. Each fan triangle has one
        // vertex pinned at the body origin, so a single early triangle's centroid sits
        // far off-center relative to its own tiny size - recomputing mass data against
        // that kind of lopsided, incomplete fixture set can trip Box2D's internal
        // "rotational inertia > 0" assertion via floating-point cancellation. Setting
        // density to 0 above and applying it here, once every triangle is attached,
        // means Box2D only ever computes mass data against the complete, balanced
        // shape.
        for (Fixture fixture : body.getFixtureList()) {
            fixture.setDensity(density);
        }
        body.resetMassData();
    }
}
