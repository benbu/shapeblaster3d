package com.shapeblaster3d.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.shapeblaster3d.game.generator.*;
import com.shapeblaster3d.game.generator.EnemySpawnData.EnemyTypeId;

/** Temporary 2D top-down debug view of generated levels. Press 1-9 to load levels, Q to quit. */
public class DebugScreen extends ScreenAdapter {

    private final ShapeRenderer sr = new ShapeRenderer();
    private final OrthographicCamera cam = new OrthographicCamera();
    private final LevelGenerator gen = new LevelGenerator();
    private LevelData data;
    private int currentLevel = 1;

    @Override
    public void show() {
        loadLevel(currentLevel);
        cam.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        cam.zoom = 3.0f;
    }

    private void loadLevel(int n) {
        data = gen.generate(n);
        currentLevel = n;
        Gdx.app.log("DebugScreen", "Loaded level " + n + " rooms=" + data.rooms.size()
            + " enemies=" + data.enemySpawns.size() + " doors=" + data.doors.size());
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.05f, 0.05f, 0.1f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) loadLevel(1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) loadLevel(2);
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) loadLevel(3);
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4)) loadLevel(4);
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_5)) loadLevel(5);

        // Center camera on spawn
        cam.position.set(data.spawnX, data.spawnY, 0);
        cam.update();
        sr.setProjectionMatrix(cam.combined);

        // Draw corridors
        sr.begin(ShapeType.Filled);
        sr.setColor(0.25f, 0.25f, 0.25f, 1f);
        for (CorridorSpec c : data.corridors) {
            float[] corners = c.cornerVerts();
            sr.triangle(corners[0], corners[1], corners[2], corners[3], corners[4], corners[5]);
            sr.triangle(corners[0], corners[1], corners[4], corners[5], corners[6], corners[7]);
        }
        sr.end();

        // Draw room outlines
        sr.begin(ShapeType.Line);
        for (RoomPolygon room : data.rooms) {
            if (room.isSecretRoom) sr.setColor(Color.GOLD);
            else sr.setColor(Color.WHITE);
            float[] v = room.verts;
            int n = v.length / 2;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                sr.line(v[i*2], v[i*2+1], v[j*2], v[j*2+1]);
            }
        }
        sr.end();

        // Draw spawn
        sr.begin(ShapeType.Filled);
        sr.setColor(Color.GREEN);
        sr.circle(data.spawnX, data.spawnY, 1.5f, 12);

        // Draw enemies
        for (EnemySpawnData e : data.enemySpawns) {
            if (e.type == EnemyTypeId.CUBE)    sr.setColor(Color.RED);
            else if (e.type == EnemyTypeId.PYRAMID) sr.setColor(Color.YELLOW);
            else sr.setColor(Color.CYAN);
            sr.circle(e.x, e.y, 1.0f, 10);
        }
        sr.end();

        // Draw key carriers ring
        sr.begin(ShapeType.Line);
        sr.setColor(Color.ORANGE);
        for (EnemySpawnData e : data.enemySpawns) {
            if (e.keyColorId != null) sr.circle(e.x, e.y, 2.5f, 12);
        }

        // Draw doors
        sr.setColor(Color.MAGENTA);
        for (DoorData d : data.doors) {
            sr.circle(d.x, d.y, 2.0f, 12);
        }

        // Exit
        sr.setColor(Color.LIME);
        sr.circle(data.exitX, data.exitY, 1.5f, 12);
        sr.end();
    }

    @Override
    public void resize(int width, int height) {
        cam.setToOrtho(false, width, height);
        cam.zoom = 3.0f;
    }

    @Override
    public void dispose() {
        sr.dispose();
    }
}
