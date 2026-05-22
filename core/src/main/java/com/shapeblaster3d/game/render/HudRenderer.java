package com.shapeblaster3d.game.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Vector3;
import com.shapeblaster3d.game.entities.Enemy;
import com.shapeblaster3d.game.state.GameState;

import java.util.List;

public class HudRenderer {

    private static final int HEALTH_BAR_HEIGHT = 18;
    private static final int CROSSHAIR_HALF = 8;

    private final ShapeRenderer sr = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final OrthographicCamera hudCam;

    public HudRenderer(int width, int height) {
        hudCam = new OrthographicCamera(width, height);
        hudCam.position.set(width / 2f, height / 2f, 0);
        hudCam.update();
    }

    public void render(GameState gameState, List<Enemy> enemies, Camera worldCamera, int width, int height) {
        sr.setProjectionMatrix(hudCam.combined);

        // ---- Health bar ----
        sr.begin(ShapeType.Filled);
        sr.setColor(0.15f, 0.15f, 0.15f, 1f);
        sr.rect(0, 0, width, HEALTH_BAR_HEIGHT);

        float hp = (float) gameState.playerHealth / gameState.playerMaxHealth;
        hp = Math.max(0, Math.min(1, hp));
        Color hpColor = hp > 0.6f ? Color.GREEN : (hp > 0.3f ? Color.YELLOW : Color.RED);
        sr.setColor(hpColor);
        sr.rect(0, 0, width * hp, HEALTH_BAR_HEIGHT);

        // ---- Key inventory squares ----
        int keySize = 16;
        int keyPad = 4;
        int keysDrawn = 0;
        for (int colorId : gameState.heldKeyColors) {
            Color kc = keyColor(colorId);
            sr.setColor(kc);
            int kx = width - (keysDrawn + 1) * (keySize + keyPad);
            sr.rect(kx, HEALTH_BAR_HEIGHT + keyPad, keySize, keySize);
            keysDrawn++;
        }
        sr.end();

        // ---- Crosshair ----
        sr.begin(ShapeType.Line);
        sr.setColor(1f, 1f, 1f, 0.6f);
        float cx = width / 2f, cy = height / 2f;
        sr.rectLine(cx - CROSSHAIR_HALF, cy, cx + CROSSHAIR_HALF, cy, 1.5f);
        sr.rectLine(cx, cy - CROSSHAIR_HALF, cx, cy + CROSSHAIR_HALF, 1.5f);
        sr.end();

        // ---- Enemy health bars (screen-space projection) ----
        sr.begin(ShapeType.Filled);
        for (Enemy e : enemies) {
            if (e.isDead || !e.hasTakenDamage) continue;
            float hp2 = e.health / e.maxHealth;
            float topZ = e.getRenderZ() + e.type.collisionRadius * 1.1f;
            Vector3 worldPos = new Vector3(e.x, e.y, topZ);
            worldCamera.project(worldPos);
            if (worldPos.z < 0 || worldPos.z > 1) continue;
            float sx = worldPos.x, sy = worldPos.y;
            int bw = 60, bh = 8;
            sr.setColor(0.3f, 0.3f, 0.3f, 1f);
            sr.rect(sx - bw/2f, sy, bw, bh);
            Color hbc = hp2 > 0.6f ? Color.GREEN : (hp2 > 0.3f ? Color.YELLOW : Color.RED);
            sr.setColor(hbc);
            sr.rect(sx - bw/2f, sy, bw * hp2, bh);
        }
        sr.end();
    }

    private Color keyColor(int id) {
        switch (id) {
            case 0: return Color.RED;
            case 1: return Color.GREEN;
            case 2: return Color.BLUE;
            case 3: return Color.YELLOW;
            case 4: return Color.PURPLE;
            default: return Color.WHITE;
        }
    }

    public void resize(int width, int height) {
        hudCam.setToOrtho(false, width, height);
        hudCam.update();
    }

    public void dispose() {
        sr.dispose();
        batch.dispose();
    }
}
