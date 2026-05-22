package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.shapeblaster3d.game.generator.MathUtils2D;
import com.shapeblaster3d.game.state.GameState;

public class WeaponUpgrade {

    public final float x, y;
    public boolean collected = false;
    public ModelInstance pedestal;
    public ModelInstance orb;
    private float totalTime = 0f;
    private final int levelNumber;

    private static final float BASE_DAMAGE = 10f;

    public WeaponUpgrade(float x, float y, int levelNumber, ModelInstance pedestal, ModelInstance orb) {
        this.x = x; this.y = y;
        this.levelNumber = levelNumber;
        this.pedestal = pedestal;
        this.orb = orb;
    }

    public void update(float delta, float playerX, float playerY, GameState gameState) {
        if (collected) return;
        totalTime += delta;

        // Rotate orb
        if (orb != null) {
            orb.transform.setToTranslation(x, y, 2.2f);
            orb.transform.rotate(0, 0, 1, totalTime * 90f);
        }

        // Player proximity pickup
        if (MathUtils2D.dist(playerX, playerY, x, y) < 1.5f) {
            gameState.weaponTier++;
            gameState.weaponDamage = BASE_DAMAGE * (1.0f + 0.5f * gameState.weaponTier) * (1.0f + levelNumber * 0.1f);
            collected = true;
        }
    }
}
