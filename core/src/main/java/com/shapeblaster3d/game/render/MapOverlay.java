package com.shapeblaster3d.game.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.shapeblaster3d.game.entities.Enemy;
import com.shapeblaster3d.game.entities.Key;
import com.shapeblaster3d.game.entities.WeaponUpgrade;
import com.shapeblaster3d.game.generator.*;

import java.util.List;

public class MapOverlay {

    private final ShapeRenderer sr = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font;
    private final GlyphLayout layout = new GlyphLayout();
    private final OrthographicCamera cam = new OrthographicCamera();

    private boolean visible = false;

    // Key colors matching EntityManager palette
    private static final Color[] KEY_COLORS = {
        Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.PURPLE
    };

    public MapOverlay(BitmapFont font) {
        this.font = font;
    }

    public boolean isVisible() { return visible; }

    public void toggle() { visible = !visible; }

    /** Call every frame; handles M key toggle and renders if visible. */
    public void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.M)) toggle();
    }

    public void render(LevelData data, float playerX, float playerY,
                       List<Enemy> enemies, List<Key> keys, List<WeaponUpgrade> upgrades,
                       int screenW, int screenH) {
        if (!visible || data == null) return;

        // Compute world bounds for auto-zoom
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (RoomPolygon r : data.rooms) {
            for (int i = 0; i < r.verts.length; i += 2) {
                if (r.verts[i]   < minX) minX = r.verts[i];
                if (r.verts[i]   > maxX) maxX = r.verts[i];
                if (r.verts[i+1] < minY) minY = r.verts[i+1];
                if (r.verts[i+1] > maxY) maxY = r.verts[i+1];
            }
        }
        float worldW = maxX - minX + 20f;
        float worldH = maxY - minY + 20f;
        float worldCx = (minX + maxX) / 2f;
        float worldCy = (minY + maxY) / 2f;

        // Map panel: 80% of the smaller screen dimension, centered
        float mapSize = Math.min(screenW, screenH) * 0.85f;
        float scale = mapSize / Math.max(worldW, worldH);

        // Camera covers the world bounds
        cam.setToOrtho(false, screenW, screenH);
        cam.update();

        // Map origin in screen space (center of screen)
        float ox = screenW / 2f;
        float oy = screenH / 2f;

        // Helper lambdas replaced by inline math
        // worldToScreen: sx = ox + (wx - worldCx) * scale,  sy = oy + (wy - worldCy) * scale

        Gdx.gl.glEnable(GL20.GL_BLEND);

        sr.setProjectionMatrix(cam.combined);

        // Semi-transparent dark background
        sr.begin(ShapeType.Filled);
        sr.setColor(0f, 0f, 0f, 0.82f);
        sr.rect(0, 0, screenW, screenH);
        sr.end();

        // ---- Corridor fills ----
        sr.begin(ShapeType.Filled);
        sr.setColor(0.22f, 0.22f, 0.28f, 1f);
        for (CorridorSpec c : data.corridors) {
            float[] corners = c.cornerVerts();
            float[] s = w2s(corners, ox, oy, worldCx, worldCy, scale);
            sr.triangle(s[0], s[1], s[2], s[3], s[4], s[5]);
            sr.triangle(s[0], s[1], s[4], s[5], s[6], s[7]);
        }
        sr.end();

        // ---- Room fills ----
        sr.begin(ShapeType.Filled);
        for (RoomPolygon room : data.rooms) {
            if (room.isSecretRoom) sr.setColor(0.3f, 0.25f, 0.05f, 1f);
            else                   sr.setColor(0.18f, 0.18f, 0.24f, 1f);
            drawFilledPoly(sr, room.verts, ox, oy, worldCx, worldCy, scale);
        }
        sr.end();

        // ---- Room outlines ----
        sr.begin(ShapeType.Line);
        for (RoomPolygon room : data.rooms) {
            if (room.isSecretRoom) sr.setColor(Color.GOLD);
            else                   sr.setColor(0.5f, 0.6f, 1f, 1f);
            float[] v = room.verts;
            int n = v.length / 2;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float sx1 = ox + (v[i*2]   - worldCx) * scale;
                float sy1 = oy + (v[i*2+1] - worldCy) * scale;
                float sx2 = ox + (v[j*2]   - worldCx) * scale;
                float sy2 = oy + (v[j*2+1] - worldCy) * scale;
                sr.line(sx1, sy1, sx2, sy2);
            }
        }

        // Corridor outlines
        sr.setColor(0.35f, 0.35f, 0.45f, 1f);
        for (CorridorSpec c : data.corridors) {
            float[] corners = c.cornerVerts();
            float[] s = w2s(corners, ox, oy, worldCx, worldCy, scale);
            sr.line(s[0], s[1], s[2], s[3]);
            sr.line(s[2], s[3], s[4], s[5]);
            sr.line(s[4], s[5], s[6], s[7]);
            sr.line(s[6], s[7], s[0], s[1]);
        }
        sr.end();

        // ---- Doors ----
        sr.begin(ShapeType.Filled);
        for (DoorData d : data.doors) {
            Color dc = d.keyColorId >= 0 && d.keyColorId < KEY_COLORS.length
                ? KEY_COLORS[d.keyColorId] : Color.WHITE;
            sr.setColor(dc);
            float sx = ox + (d.x - worldCx) * scale;
            float sy = oy + (d.y - worldCy) * scale;
            float r = Math.max(3f, scale * 1.5f);
            sr.rect(sx - r, sy - r/2f, r*2, r);
        }
        sr.end();

        // ---- Enemies ----
        sr.begin(ShapeType.Filled);
        for (Enemy e : enemies) {
            if (e.isDead) continue;
            sr.setColor(e.type.color);
            float sx = ox + (e.x - worldCx) * scale;
            float sy = oy + (e.y - worldCy) * scale;
            float r = Math.max(3f, e.type.collisionRadius * scale);
            sr.circle(sx, sy, r, 8);
        }
        // Key carriers: ring around them
        sr.end();
        sr.begin(ShapeType.Line);
        sr.setColor(Color.ORANGE);
        for (Enemy e : enemies) {
            if (e.isDead || e.keyColorId == null) continue;
            float sx = ox + (e.x - worldCx) * scale;
            float sy = oy + (e.y - worldCy) * scale;
            sr.circle(sx, sy, Math.max(5f, e.type.collisionRadius * scale + 3f), 12);
        }
        sr.end();

        // ---- Keys on ground ----
        sr.begin(ShapeType.Filled);
        for (Key k : keys) {
            if (k.collected) continue;
            Color kc = k.colorId >= 0 && k.colorId < KEY_COLORS.length ? KEY_COLORS[k.colorId] : Color.WHITE;
            sr.setColor(kc);
            float sx = ox + (k.x - worldCx) * scale;
            float sy = oy + (k.y - worldCy) * scale;
            sr.circle(sx, sy, 4f, 8);
        }
        sr.end();

        // ---- Weapon upgrade ----
        sr.begin(ShapeType.Filled);
        sr.setColor(1f, 0.85f, 0.1f, 1f);
        for (WeaponUpgrade u : upgrades) {
            if (u.collected) continue;
            float sx = ox + (u.x - worldCx) * scale;
            float sy = oy + (u.y - worldCy) * scale;
            drawStar4(sr, sx, sy, 6f, 3f);
        }
        sr.end();

        // ---- Exit ----
        sr.begin(ShapeType.Filled);
        sr.setColor(Color.LIME);
        float exsx = ox + (data.exitX - worldCx) * scale;
        float exsy = oy + (data.exitY - worldCy) * scale;
        sr.circle(exsx, exsy, 5f, 10);
        sr.end();

        // ---- Spawn ----
        sr.begin(ShapeType.Filled);
        sr.setColor(Color.CYAN);
        float spsx = ox + (data.spawnX - worldCx) * scale;
        float spsy = oy + (data.spawnY - worldCy) * scale;
        sr.circle(spsx, spsy, 4f, 8);
        sr.end();

        // ---- Player position ----
        sr.begin(ShapeType.Filled);
        sr.setColor(Color.WHITE);
        float psx = ox + (playerX - worldCx) * scale;
        float psy = oy + (playerY - worldCy) * scale;
        float pr = Math.max(4f, 0.4f * scale);
        sr.circle(psx, psy, pr, 10);
        sr.end();

        // ---- Legend ----
        batch.setProjectionMatrix(cam.combined);
        batch.begin();
        font.setColor(0.7f, 0.7f, 0.7f, 1f);
        font.draw(batch, "[M] Close map", 12, screenH - 8);

        font.setColor(Color.WHITE);
        font.draw(batch, "YOU", psx + pr + 3, psy + 6);

        font.setColor(Color.LIME);
        font.draw(batch, "EXIT", exsx + 6, exsy + 6);
        batch.end();

        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    // World coords array (x0,y0,x1,y1,...) -> screen coords array
    private float[] w2s(float[] world, float ox, float oy, float wcx, float wcy, float scale) {
        float[] s = new float[world.length];
        for (int i = 0; i < world.length; i += 2) {
            s[i]   = ox + (world[i]   - wcx) * scale;
            s[i+1] = oy + (world[i+1] - wcy) * scale;
        }
        return s;
    }

    // Fan-triangulate a polygon for filled rendering
    private void drawFilledPoly(ShapeRenderer sr, float[] verts,
                                 float ox, float oy, float wcx, float wcy, float scale) {
        int n = verts.length / 2;
        if (n < 3) return;
        float x0 = ox + (verts[0] - wcx) * scale;
        float y0 = oy + (verts[1] - wcy) * scale;
        for (int i = 1; i < n - 1; i++) {
            float x1 = ox + (verts[i*2]     - wcx) * scale;
            float y1 = oy + (verts[i*2+1]   - wcy) * scale;
            float x2 = ox + (verts[(i+1)*2]   - wcx) * scale;
            float y2 = oy + (verts[(i+1)*2+1] - wcy) * scale;
            sr.triangle(x0, y0, x1, y1, x2, y2);
        }
    }

    private void drawStar4(ShapeRenderer sr, float cx, float cy, float outer, float inner) {
        for (int i = 0; i < 4; i++) {
            float a1 = (float)(Math.PI / 2 * i);
            float a2 = a1 + (float)(Math.PI / 4);
            float a3 = a1 + (float)(Math.PI / 2);
            sr.triangle(
                cx + outer * (float)Math.cos(a1), cy + outer * (float)Math.sin(a1),
                cx + inner * (float)Math.cos(a2), cy + inner * (float)Math.sin(a2),
                cx + outer * (float)Math.cos(a3), cy + outer * (float)Math.sin(a3)
            );
        }
    }

    public void resize(int w, int h) {
        cam.setToOrtho(false, w, h);
        cam.update();
    }

    public void dispose() {
        sr.dispose();
        batch.dispose();
    }
}
