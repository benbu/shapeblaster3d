package com.shapeblaster3d.game.screens;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;

public class LevelSplashOverlay {

    private static final float DURATION = 2.5f;

    private final ShapeRenderer sr = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final GlyphLayout layout = new GlyphLayout();
    private OrthographicCamera cam;
    private BitmapFont font;

    private float timer = 0f;
    private boolean active = false;
    private String text = "";

    public LevelSplashOverlay(BitmapFont font, int width, int height) {
        this.font = font;
        cam = new OrthographicCamera(width, height);
        cam.position.set(width / 2f, height / 2f, 0);
        cam.update();
    }

    public void trigger(int levelNumber) {
        text = "LEVEL " + levelNumber;
        timer = 0f;
        active = true;
    }

    public boolean isActive() { return active; }

    public void update(float delta) {
        if (!active) return;
        timer += delta;
        if (timer >= DURATION) active = false;
    }

    public void render(int width, int height) {
        if (!active) return;
        float progress = Math.min(1f, timer / DURATION);
        float alpha = 1.0f - progress;

        sr.setProjectionMatrix(cam.combined);
        sr.begin(ShapeType.Filled);
        sr.setColor(0f, 0f, 0f, alpha);
        sr.rect(0, 0, width, height);
        sr.end();

        // Text
        batch.setProjectionMatrix(cam.combined);
        batch.begin();
        font.setColor(1f, 1f, 1f, alpha);
        layout.setText(font, text);
        float tx = (width - layout.width) / 2f;
        float ty = (height + layout.height) / 2f;
        font.draw(batch, text, tx, ty);
        batch.end();
    }

    public void resize(int width, int height) {
        cam.setToOrtho(false, width, height);
        cam.update();
    }

    public void dispose() {
        sr.dispose();
        batch.dispose();
    }
}
