// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.modules.vfx;

import com.badlogic.gdx.math.Vector2;

import java.util.List;

// The "find the nearest piece of metal" hook from draw_lightning_forked.gml,
// where half of all forks chase the closest metallic body via collision_circle.
// Implementations look up the nearest body whose Material isMetallic() within
// the given radius and return its position, or null if none. Kept as an
// interface so the lightning generator stays pure and unit-testable; the live
// implementation queries the game's bodies/entities.
@FunctionalInterface
public interface MetalLocator {

    // Returns the position of the nearest metallic target within radius of
    // (x, y), or null if there is none.
    Vector2 nearestMetal(float x, float y, float radius);

    // The caller supplies a snapshot owned by one bolt. Its forks can be
    // regenerated after the live objects move or a scratch list is reused.
    static MetalLocator fromSnapshot(List<Vector2> points) {
        return (x, y, radius) -> {
            Vector2 nearest = null;
            if (radius <= 0f) {
                return null;
            }
            float bestDistance2 = radius * radius;
            for (Vector2 point : points) {
                float distance2 = point.dst2(x, y);
                if (distance2 > 0.01f * 0.01f && distance2 < bestDistance2) {
                    nearest = point;
                    bestDistance2 = distance2;
                }
            }
            return nearest;
        };
    }

    // A locator that never finds metal - the default, and handy for tests.
    MetalLocator NONE = (x, y, radius) -> null;
}
