package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.graphics.Color;

public enum EnemyType {
    CUBE(
        2.1f,          // collisionRadius (half of 4.2 box)
        5.0f,          // moveSpeedIdle
        11.0f,         // moveSpeedAlert
        60f,           // losAngleDegrees (half-angle)
        40f,           // losRange
        20f,           // hearingRange
        40,            // expReward
        new Color(1f, 0.25f, 0.25f, 1f)  // red
    ),
    PYRAMID(
        1.8f,
        7.0f,
        14.0f,
        25f,
        30f,
        50f,           // large hearing radius
        25,
        new Color(1f, 0.9f, 0.1f, 1f)   // yellow
    ),
    SPHERE(
        1.8f,
        8.0f,
        17.0f,
        360f,          // always sees (full circle)
        36f,
        12f,
        15,
        new Color(0.2f, 0.9f, 1f, 1f)   // cyan
    );

    public final float collisionRadius;
    public final float moveSpeedIdle;
    public final float moveSpeedAlert;
    public final float losAngleDegrees;
    public final float losRange;
    public final float hearingRange;
    public final int expReward;
    public final Color color;

    EnemyType(float collisionRadius, float moveSpeedIdle, float moveSpeedAlert,
              float losAngleDegrees, float losRange, float hearingRange,
              int expReward, Color color) {
        this.collisionRadius = collisionRadius;
        this.moveSpeedIdle = moveSpeedIdle;
        this.moveSpeedAlert = moveSpeedAlert;
        this.losAngleDegrees = losAngleDegrees;
        this.losRange = losRange;
        this.hearingRange = hearingRange;
        this.expReward = expReward;
        this.color = color;
    }

    public float baseHealth(int levelNumber) {
        switch (this) {
            case CUBE:    return 80 + levelNumber * 15;
            case PYRAMID: return 50 + levelNumber * 10;
            case SPHERE:  return 30 + levelNumber * 8;
            default: return 50;
        }
    }

    public float speedBonus(int levelNumber) {
        return Math.min(2.0f, 1.0f + levelNumber * 0.02f);
    }

    public float contactDamagePerSecond() {
        switch (this) {
            case CUBE:    return 12f;
            case PYRAMID: return 8f;
            case SPHERE:  return 6f;
            default: return 8f;
        }
    }
}
