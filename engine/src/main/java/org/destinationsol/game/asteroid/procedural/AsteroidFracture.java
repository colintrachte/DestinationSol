// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.asteroid.procedural;

import com.badlogic.gdx.math.EarClippingTriangulator;
import com.badlogic.gdx.math.GeometryUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;

// A straight cut produces two matching faces and a known separating direction.
// All coordinates (including offsets) are local to the uncut body's origin.
public record AsteroidFracture(Piece remainder, Piece chip, Vector2 normal) {
    public record Piece(RockMesh mesh, Vector2 offset) { }

    // A cut through a concavity can produce disconnected islands. Try nearby
    // angles, then leave the shape alone rather than joining islands or feeding
    // short edges and needle triangles to Box2D.
    public static AsteroidFracture cut(RockMesh mesh, Vector2 direction, float depth) {
        if (direction.isZero() || !(depth > 0 && depth < 1)) {
            return null;
        }
        for (int degrees : new int[]{0, 5, -5, 12, -12}) {
            Vector2 normal = direction.cpy().nor().rotateDeg(degrees);
            float min = Float.POSITIVE_INFINITY;
            float max = Float.NEGATIVE_INFINITY;
            float[] points = mesh.perimeter;
            for (int i = 0; i < points.length; i += 2) {
                float projection = normal.dot(points[i], points[i + 1]);
                min = Math.min(min, projection);
                max = Math.max(max, projection);
            }
            AsteroidFracture result = split(mesh, normal, max - depth * (max - min));
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static AsteroidFracture split(RockMesh mesh, Vector2 normal, float line) {
        Outline inside = new Outline();
        Outline outside = new Outline();
        int crossings = 0;
        float[] xy = mesh.perimeter;
        int uvOffset = mesh.vertices.length - xy.length;
        for (int i = 0; i < xy.length; i += 2) {
            int j = (i + 2) % xy.length;
            float a = normal.dot(xy[i], xy[i + 1]) - line;
            float b = normal.dot(xy[j], xy[j + 1]) - line;
            (a > 0 ? outside : inside).add(xy, mesh.uvs, uvOffset, i, j, 0);
            if ((a > 0) != (b > 0)) {
                crossings++;
                float t = a / (a - b);
                outside.add(xy, mesh.uvs, uvOffset, i, j, t);
                inside.add(xy, mesh.uvs, uvOffset, i, j, t);
            }
        }
        if (crossings != 2) {
            return null;
        }
        Piece remainder = inside.build();
        Piece chip = outside.build();
        return remainder == null || chip == null ? null : new AsteroidFracture(remainder, chip, normal);
    }

    private static final class Outline {
        private final FloatArray vertices = new FloatArray();
        private final FloatArray texCoords = new FloatArray();

        void add(float[] xy, float[] uv, int offset, int i, int j, float t) {
            for (int axis = 0; axis < 2; axis++) {
                int a = i + axis;
                int b = j + axis;
                vertices.add(xy[a] + t * (xy[b] - xy[a]));
                texCoords.add(uv[offset + a] + t * (uv[offset + b] - uv[offset + a]));
            }
        }

        Piece build() {
            float[] xy = vertices.toArray();
            if (xy.length < 6 || GeometryUtils.polygonArea(xy, 0, xy.length) < .0005f) {
                return null;
            }
            Vector2 center = GeometryUtils.polygonCentroid(xy, 0, xy.length, new Vector2());
            float radius = 0;
            for (int i = 0; i < xy.length; i += 2) {
                xy[i] -= center.x;
                xy[i + 1] -= center.y;
                radius = Math.max(radius, Vector2.len(xy[i], xy[i + 1]));
            }

            short[] triangles = new EarClippingTriangulator().computeTriangles(xy).toArray();
            for (int k = 0; k < triangles.length; k += 3) {
                int a = 2 * triangles[k];
                int b = 2 * triangles[k + 1];
                int c = 2 * triangles[k + 2];
                float longest = Math.max(Math.max(distance(xy, a, b), distance(xy, b, c)), distance(xy, c, a));
                float area = GeometryUtils.triangleArea(xy[a], xy[a + 1], xy[b], xy[b + 1], xy[c], xy[c + 1]);
                // Minimum altitude also bounds the shortest edge. Reject zero-area ears.
                if (2 * area <= .006f * longest) {
                    return null;
                }
            }
            return new Piece(new RockMesh(xy, xy, texCoords.toArray(), triangles, xy.length / 2, radius), center);
        }

        private static float distance(float[] xy, int a, int b) {
            return Vector2.dst(xy[a], xy[a + 1], xy[b], xy[b + 1]);
        }
    }
}
