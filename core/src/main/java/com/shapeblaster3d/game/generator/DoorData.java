package com.shapeblaster3d.game.generator;

public class DoorData {
    public final int corridorId;
    public final float x, y;      // center position of the door
    public final int keyColorId;

    public DoorData(int corridorId, float x, float y, int keyColorId) {
        this.corridorId = corridorId;
        this.x = x;
        this.y = y;
        this.keyColorId = keyColorId;
    }
}
