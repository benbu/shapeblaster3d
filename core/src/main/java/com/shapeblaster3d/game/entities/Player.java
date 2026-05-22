package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.shapeblaster3d.game.generator.LevelData;
import com.shapeblaster3d.game.generator.MathUtils2D;
import com.shapeblaster3d.game.state.GameState;

import java.util.List;

public class Player {

    public static final float RADIUS = 0.4f;
    private static final float MOVE_SPEED = 24f;
    private static final float CAMERA_Z = 5.0f;
    private static final float MOUSE_SENSITIVITY = 0.2f;
    private static final float MAX_PITCH = 80f;

    public final PerspectiveCamera camera;
    private float yaw = 0f;
    private float pitch = 0f;
    private Sound shootSound;

    public boolean firedThisFrame = false;

    public Player(float spawnX, float spawnY) {
        camera = new PerspectiveCamera(75f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        camera.near = 0.1f;
        camera.far = 600f;
        camera.position.set(spawnX, spawnY, CAMERA_Z);
        camera.direction.set(1, 0, 0);
        camera.up.set(0, 0, 1);
        camera.update();
        try { shootSound = Gdx.audio.newSound(Gdx.files.internal("shoot.wav")); } catch (Exception e) { shootSound = null; }
    }

    public void update(float delta, LevelData levelData, GameState gameState) {
        firedThisFrame = false;

        // Mouse look
        if (Gdx.input.isCursorCatched()) {
            float dx = Gdx.input.getDeltaX() * MOUSE_SENSITIVITY;
            float dy = Gdx.input.getDeltaY() * MOUSE_SENSITIVITY;
            yaw -= dx;
            pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, pitch - dy));
        }

        // Rebuild direction from yaw/pitch
        float cosPitch = (float) Math.cos(Math.toRadians(pitch));
        float sinPitch = (float) Math.sin(Math.toRadians(pitch));
        float cosYaw   = (float) Math.cos(Math.toRadians(yaw));
        float sinYaw   = (float) Math.sin(Math.toRadians(yaw));
        camera.direction.set(cosYaw * cosPitch, sinYaw * cosPitch, sinPitch).nor();
        camera.up.set(0, 0, 1);

        // WASD movement (on XY plane only)
        float forwardX = cosYaw;
        float forwardY = sinYaw;
        float rightX =  sinYaw;
        float rightY = -cosYaw;

        float moveX = 0, moveY = 0;
        if (Gdx.input.isKeyPressed(Input.Keys.W)) { moveX += forwardX; moveY += forwardY; }
        if (Gdx.input.isKeyPressed(Input.Keys.S)) { moveX -= forwardX; moveY -= forwardY; }
        if (Gdx.input.isKeyPressed(Input.Keys.A)) { moveX -= rightX;   moveY -= rightY; }
        if (Gdx.input.isKeyPressed(Input.Keys.D)) { moveX += rightX;   moveY += rightY; }

        float len = (float) Math.sqrt(moveX*moveX + moveY*moveY);
        if (len > 1e-4f) {
            moveX = moveX / len * MOVE_SPEED * delta;
            moveY = moveY / len * MOVE_SPEED * delta;
        }

        float newX = camera.position.x + moveX;
        float newY = camera.position.y + moveY;

        // Wall collision — two passes
        for (int pass = 0; pass < 2; pass++) {
            for (float[] seg : levelData.allWallSegments) {
                float[] push = MathUtils2D.pushBackVector(newX, newY, RADIUS,
                    seg[0], seg[1], seg[2], seg[3]);
                newX += push[0];
                newY += push[1];
            }
        }

        camera.position.x = newX;
        camera.position.y = newY;
        camera.position.z = CAMERA_Z;
        camera.update();

        // Capture cursor on first click (browser requires user gesture for pointer lock)
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            if (!Gdx.input.isCursorCatched()) {
                Gdx.input.setCursorCatched(true);
            } else {
                firedThisFrame = true;
                if (shootSound != null) shootSound.play(0.7f);
            }
        }

        // Release cursor on Escape
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.input.setCursorCatched(false);
        }
    }

    public void dispose() {
        if (shootSound != null) { shootSound.dispose(); shootSound = null; }
    }

    public void resize(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        camera.update();
    }

    /** Fires hitscan. Returns the enemy hit, or null. */
    public Enemy fireWeapon(List<Enemy> enemies) {
        float rx = camera.position.x;
        float ry = camera.position.y;
        // Forward direction projected to XY
        float flen = (float) Math.sqrt(camera.direction.x*camera.direction.x + camera.direction.y*camera.direction.y);
        if (flen < 1e-4f) return null;
        float rdx = camera.direction.x / flen;
        float rdy = camera.direction.y / flen;

        Enemy closest = null;
        float minT = Float.MAX_VALUE;
        float[] tOut = new float[1];
        for (Enemy e : enemies) {
            if (e.isDead) continue;
            if (MathUtils2D.rayIntersectsCircle(rx, ry, rdx, rdy, e.x, e.y, e.type.collisionRadius, tOut)) {
                if (tOut[0] < minT) { minT = tOut[0]; closest = e; }
            }
        }
        return closest;
    }
}
