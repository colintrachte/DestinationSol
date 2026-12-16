// Copyright 2026 The Destination Sol contributors
// SPDX-License-Identifier: Apache-2.0
package org.destinationsol.game.asteroid;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import org.destinationsol.game.GameDrawer;
import org.destinationsol.game.SolGame;
import org.destinationsol.game.SolObject;
import org.destinationsol.game.asteroid.procedural.RockMesh;
import org.destinationsol.game.drawables.Drawable;
import org.destinationsol.game.drawables.DrawableLevel;

// Renders a procedural rock as a filled, textured triangle-fan mesh (rather than
// a rectangular sprite), through GameDrawer's PolygonSpriteBatch pass. The same
// RockMesh doubles as the Box2D collision fixtures (see RockCollision), so the
// drawn silhouette and the physical one are identical.
public class ProceduralAsteroidDrawable implements Drawable {
    private RockMesh mesh;
    private final TextureAtlas.AtlasRegion texture;
    private final DrawableLevel level;
    private final Color tint;
    private float angleOffset;
    private float rotation;
    private float fade = 1;
    private float fadeDuration;

    // Packed PolygonSpriteBatch vertex format: x, y, colorFloatBits, u, v.
    // Color and UV are fixed for playfield rocks. Only fading debris and
    // foreground scenery need to update vertex opacity each frame.
    private float[] packedVertices;

    private final Vector2 position = new Vector2();
    private final Vector2 relativePosition = new Vector2();

    public ProceduralAsteroidDrawable(RockMesh mesh, TextureAtlas.AtlasRegion texture, Color tint, DrawableLevel level) {
        this.texture = texture;
        this.level = level;
        this.tint = tint;
        setMesh(mesh);
    }

    RockMesh mesh() {
        return mesh;
    }

    void setMesh(RockMesh mesh) {
        this.mesh = mesh;

        int vertexCount = mesh.vertices.length / 2;
        packedVertices = new float[vertexCount * 5];
        float u0 = texture.getU();
        float v0 = texture.getV();
        float uSpan = texture.getU2() - u0;
        float vSpan = texture.getV2() - v0;
        for (int i = 0; i < vertexCount; i++) {
            packedVertices[i * 5 + 2] = shade(i, 1);
            packedVertices[i * 5 + 3] = u0 + mesh.uvs[i * 2] * uSpan;
            packedVertices[i * 5 + 4] = v0 + mesh.uvs[i * 2 + 1] * vSpan;
        }
    }

    private float shade(int i, float opacity) {
        float x = mesh.vertices[i * 2] / mesh.radius;
        float y = mesh.vertices[i * 2 + 1] / mesh.radius;
        float light = MathUtils.clamp(1 - .32f * (x * x + y * y) + .23f * (y - x), .36f, 1f);
        return Color.toFloatBits(tint.r * light, tint.g * light, tint.b * light, tint.a * opacity);
    }

    void fadeOut(float angle, float seconds) {
        angleOffset = angle;
        fadeDuration = seconds;
    }

    @Override
    public TextureAtlas.AtlasRegion getTexture() {
        return texture;
    }

    @Override
    public DrawableLevel getLevel() {
        return level;
    }

    @Override
    public void update(SolGame game, SolObject o) {
        if (fadeDuration > 0) {
            fade = Math.max(0, fade - game.getTimeStep() / fadeDuration);
        }
    }

    @Override
    public void prepare(SolObject o) {
        position.set(o.getPosition());
        rotation = (o.getAngle() + angleOffset) * MathUtils.degRad;
    }

    @Override
    public Vector2 getPosition() {
        return position;
    }

    @Override
    public Vector2 getRelativePosition() {
        return relativePosition;
    }

    @Override
    public float getRadius() {
        return mesh.radius;
    }

    @Override
    public void draw(GameDrawer drawer, SolGame game) {
        float x = position.x;
        float y = position.y;
        float opacity = fade;
        if (level.depth != 1) {
            Vector2 camera = game.getCam().getPosition();
            x = camera.x + (x - camera.x) / level.depth;
            y = camera.y + (y - camera.y) / level.depth;
            if (level == DrawableLevel.NEAR_DECO) {
                // Fade before the projected silhouette crosses a ship or other
                // physical object. Never hide the player behind a nearby rock.
                for (SolObject object : game.getObjectManager().getObjects()) {
                    if (object.hasBody()) {
                        float gap = object.getPosition().dst(x, y) - mesh.radius / level.depth
                                - game.getObjectManager().getRadius(object);
                        if (gap <= 0) {
                            return;
                        }
                        opacity = Math.min(opacity, gap / .65f);
                    }
                }
            }
        }
        float cos = MathUtils.cos(rotation) / level.depth;
        float sin = MathUtils.sin(rotation) / level.depth;
        for (int i = 0; i < mesh.vertices.length / 2; i++) {
            if (fadeDuration > 0 || level == DrawableLevel.NEAR_DECO) {
                packedVertices[i * 5 + 2] = shade(i, opacity);
            }
            float lx = mesh.vertices[i * 2];
            float ly = mesh.vertices[i * 2 + 1];
            packedVertices[i * 5] = lx * cos - ly * sin + x;
            packedVertices[i * 5 + 1] = lx * sin + ly * cos + y;
        }
        drawer.drawMesh(texture, packedVertices, mesh.indices);
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public boolean okToRemove() {
        return fadeDuration == 0 || fade <= 0;
    }
}
