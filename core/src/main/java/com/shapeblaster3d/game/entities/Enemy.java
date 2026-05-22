package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.math.Vector2;
import com.shapeblaster3d.game.generator.LevelData;
import com.shapeblaster3d.game.generator.MathUtils2D;

import java.util.Random;

public class Enemy {

    public enum EnemyState { IDLE, MOSEY, ALERTED, RETURNING }

    public final EnemyType type;
    public float x, y;
    public float angle = 0f;
    public float health, maxHealth;
    public final float habitatCx, habitatCy, habitatRadius;

    public EnemyState state = EnemyState.IDLE;
    public float stateTimer = 1.0f;
    public float flashTimer = 0f;
    public boolean isDead = false;
    public boolean hasTakenDamage = false;

    public Integer keyColorId = null;
    public boolean keyDropped = false;

    // Internal nav
    private float moseyCx, moseyCy; // current mosey target
    private float outOfDetectionTimer = 0f;
    private float totalTime = 0f;

    private final Random rand;

    public Enemy(EnemyType type, float x, float y,
                 float habitatCx, float habitatCy, float habitatRadius,
                 int levelNumber, Random rand) {
        this.type = type;
        this.x = x; this.y = y;
        this.habitatCx = habitatCx;
        this.habitatCy = habitatCy;
        this.habitatRadius = habitatRadius;
        this.rand = rand;
        this.maxHealth = type.baseHealth(levelNumber);
        this.health = maxHealth;
        pickMoseyTarget();
    }

    public void update(float delta, float playerX, float playerY, boolean playerFired,
                       LevelData levelData, int levelNumber) {
        if (isDead) return;
        totalTime += delta;
        flashTimer = Math.max(0, flashTimer - delta);

        float speedBonus = type.speedBonus(levelNumber);
        boolean playerDetected = checkDetection(playerX, playerY, playerFired);

        if (playerDetected && state != EnemyState.ALERTED) {
            state = EnemyState.ALERTED;
            outOfDetectionTimer = 0f;
        }

        switch (state) {
            case IDLE:
                stateTimer -= delta;
                if (stateTimer <= 0) {
                    pickMoseyTarget();
                    state = EnemyState.MOSEY;
                }
                break;

            case MOSEY:
                float dxM = moseyCx - x, dyM = moseyCy - y;
                float distM = (float) Math.sqrt(dxM*dxM + dyM*dyM);
                if (distM < 0.3f) {
                    if (type == EnemyType.SPHERE) {
                        pickMoseyTarget();
                    } else {
                        stateTimer = 1.0f + rand.nextFloat() * 2.0f;
                        state = EnemyState.IDLE;
                    }
                } else {
                    float speed = type.moveSpeedIdle * speedBonus * delta;
                    x += (dxM / distM) * speed;
                    y += (dyM / distM) * speed;
                    angle = (float) Math.atan2(dyM, dxM);
                }
                break;

            case ALERTED:
                if (!playerDetected) {
                    outOfDetectionTimer += delta;
                    if (outOfDetectionTimer >= 15f) {
                        state = EnemyState.RETURNING;
                        outOfDetectionTimer = 0f;
                        break;
                    }
                } else {
                    outOfDetectionTimer = 0f;
                }
                moveToward(playerX, playerY, type.moveSpeedAlert * speedBonus * delta);
                break;

            case RETURNING:
                float dxR = habitatCx - x, dyR = habitatCy - y;
                float distR = (float) Math.sqrt(dxR*dxR + dyR*dyR);
                if (distR < 0.5f) {
                    stateTimer = 1.0f + rand.nextFloat() * 2.0f;
                    state = EnemyState.IDLE;
                } else {
                    float speed = type.moveSpeedIdle * speedBonus * delta;
                    x += (dxR / distR) * speed;
                    y += (dyR / distR) * speed;
                    angle = (float) Math.atan2(dyR, dxR);
                }
                break;
        }

        // Wall collision push-back
        for (float[] seg : levelData.allWallSegments) {
            float[] push = MathUtils2D.pushBackVector(x, y, type.collisionRadius,
                seg[0], seg[1], seg[2], seg[3]);
            x += push[0];
            y += push[1];
        }
    }

    private void moveToward(float tx, float ty, float dist) {
        float dx = tx - x, dy = ty - y;
        float len = (float) Math.sqrt(dx*dx + dy*dy);
        if (len < 1e-4f) return;
        float nx = dx / len, ny = dy / len;

        if (type == EnemyType.PYRAMID) {
            // Perpendicular zig-zag
            float zigzag = (float) Math.sin(totalTime * 3.5f) * 3.0f;
            float px = -ny * zigzag, py = nx * zigzag;
            x += (nx + px / len) * dist;
            y += (ny + py / len) * dist;
        } else {
            x += nx * dist;
            y += ny * dist;
        }
        angle = (float) Math.atan2(dy, dx);
    }

    private boolean checkDetection(float playerX, float playerY, boolean playerFired) {
        float dx = playerX - x, dy = playerY - y;
        float dist = (float) Math.sqrt(dx*dx + dy*dy);

        // LOS cone
        if (dist < type.losRange) {
            if (type.losAngleDegrees >= 180f) return true; // sphere: omnidirectional
            float angleToPlayer = (float) Math.atan2(dy, dx);
            float diff = Math.abs(angleDiff(angle, angleToPlayer));
            if (Math.toDegrees(diff) < type.losAngleDegrees) return true;
        }

        // Hearing (primary for PYRAMID)
        if (playerFired && dist < type.hearingRange) return true;

        return false;
    }

    private float angleDiff(float a, float b) {
        float d = b - a;
        while (d > Math.PI)  d -= (float)(Math.PI * 2);
        while (d < -Math.PI) d += (float)(Math.PI * 2);
        return d;
    }

    private void pickMoseyTarget() {
        float angle = rand.nextFloat() * (float)(Math.PI * 2);
        float r = rand.nextFloat() * habitatRadius;
        moseyCx = habitatCx + r * (float)Math.cos(angle);
        moseyCy = habitatCy + r * (float)Math.sin(angle);
    }

    public void takeDamage(float amount) {
        health -= amount;
        flashTimer = 0.1f;
        hasTakenDamage = true;
        if (health <= 0) {
            health = 0;
            isDead = true;
        }
    }

    /** Render Z center of the enemy model. */
    public float getRenderZ() {
        switch (type) {
            case CUBE:    return 2.1f;
            case PYRAMID: return 2.4f;
            case SPHERE:  return 6.0f + (float) Math.sin(totalTime * 2.5f) * 0.6f;
            default:      return 2.1f;
        }
    }
}
