package com.shapeblaster3d.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.shapeblaster3d.game.ShapeBlasterGame;
import com.shapeblaster3d.game.state.GameState;

public class GameOverScreen extends ScreenAdapter {

    private final ShapeRenderer sr = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final OrthographicCamera cam;
    private final BitmapFont font;
    private final GlyphLayout layout = new GlyphLayout();
    private final ShapeBlasterGame game;
    private final GameState gameState;

    public GameOverScreen(ShapeBlasterGame game, BitmapFont font, GameState gameState) {
        this.game = game;
        this.font = font;
        this.gameState = gameState;
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        cam = new OrthographicCamera(w, h);
        cam.position.set(w / 2f, h / 2f, 0);
        cam.update();
        Gdx.input.setCursorCatched(false);
    }

    @Override
    public void render(float delta) {
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        sr.setProjectionMatrix(cam.combined);
        sr.begin(ShapeType.Filled);
        sr.setColor(0.05f, 0.02f, 0.02f, 1f);
        sr.rect(0, 0, w, h);
        sr.end();

        batch.setProjectionMatrix(cam.combined);
        batch.begin();
        font.setColor(1f, 0.2f, 0.2f, 1f);
        String title = "GAME OVER";
        layout.setText(font, title);
        font.draw(batch, title, (w - layout.width) / 2f, h / 2f + 30);

        font.setColor(0.8f, 0.8f, 0.8f, 1f);
        String sub = "Press SPACE to retry";
        layout.setText(font, sub);
        font.draw(batch, sub, (w - layout.width) / 2f, h / 2f - 10);
        batch.end();

        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            game.setScreen(new GameScreen(game, font, gameState));
        }
    }

    @Override
    public void resize(int width, int height) {
        cam.setToOrtho(false, width, height);
        cam.update();
    }

    @Override
    public void dispose() {
        sr.dispose();
        batch.dispose();
    }
}
