package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.shapeblaster3d.game.generator.LevelData;
import com.shapeblaster3d.game.state.GameState;

import java.util.List;

public class Door {

    public final int corridorId;
    public final int keyColorId;
    public final float x, y;
    public boolean isOpen = false;
    public ModelInstance modelInstance;

    // The wall segments belonging to this door (to remove on open)
    private final List<float[]> doorSegments;
    private final LevelData levelData;

    public Door(int corridorId, int keyColorId, float x, float y,
                List<float[]> doorSegments, LevelData levelData, ModelInstance modelInstance) {
        this.corridorId = corridorId;
        this.keyColorId = keyColorId;
        this.x = x; this.y = y;
        this.doorSegments = doorSegments;
        this.levelData = levelData;
        this.modelInstance = modelInstance;
    }

    public void update(GameState gameState) {
        if (isOpen) return;
        if (gameState.heldKeyColors.contains(keyColorId)) {
            isOpen = true;
            gameState.heldKeyColors.remove((Integer) keyColorId);
            // Remove door wall segments so player/enemies can pass
            levelData.allWallSegments.removeAll(doorSegments);
        }
    }
}
