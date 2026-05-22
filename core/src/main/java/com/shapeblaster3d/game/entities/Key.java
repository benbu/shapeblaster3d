package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.shapeblaster3d.game.generator.MathUtils2D;
import com.shapeblaster3d.game.state.GameState;

public class Key {

    public final float x, y;
    public final int colorId;
    public boolean collected = false;
    public ModelInstance modelInstance;

    public Key(float x, float y, int colorId, ModelInstance modelInstance) {
        this.x = x; this.y = y;
        this.colorId = colorId;
        this.modelInstance = modelInstance;
    }

    public void update(float playerX, float playerY, GameState gameState) {
        if (collected) return;
        if (MathUtils2D.dist(playerX, playerY, x, y) < 1.0f) {
            gameState.heldKeyColors.add(colorId);
            collected = true;
        }
    }
}
