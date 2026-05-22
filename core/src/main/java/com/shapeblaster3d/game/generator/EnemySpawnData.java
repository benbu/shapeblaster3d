package com.shapeblaster3d.game.generator;

public class EnemySpawnData {
    public final float x, y;
    public final EnemyTypeId type;
    public final float habitatCx, habitatCy, habitatRadius;
    public Integer keyColorId; // null if this enemy does not carry a key

    public EnemySpawnData(float x, float y, EnemyTypeId type,
                          float habitatCx, float habitatCy, float habitatRadius) {
        this.x = x; this.y = y;
        this.type = type;
        this.habitatCx = habitatCx;
        this.habitatCy = habitatCy;
        this.habitatRadius = habitatRadius;
    }

    public enum EnemyTypeId { CUBE, PYRAMID, SPHERE }
}
