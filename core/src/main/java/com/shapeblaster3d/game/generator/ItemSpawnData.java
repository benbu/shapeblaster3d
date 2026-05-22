package com.shapeblaster3d.game.generator;

public class ItemSpawnData {
    public final float x, y;
    public final ItemType type;

    public ItemSpawnData(float x, float y, ItemType type) {
        this.x = x; this.y = y;
        this.type = type;
    }

    public enum ItemType { WEAPON_UPGRADE }
}
