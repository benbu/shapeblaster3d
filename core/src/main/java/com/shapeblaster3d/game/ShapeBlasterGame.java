package com.shapeblaster3d.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.shapeblaster3d.game.screens.GameScreen;
import com.shapeblaster3d.game.state.GameState;
import com.shapeblaster3d.game.state.SaveManager;

public class ShapeBlasterGame extends Game {

    public BitmapFont font;
    private GameState gameState;
    private SaveManager saveManager;

    @Override
    public void create() {
        font = new BitmapFont(Gdx.files.internal("lsans-15.fnt"));
        font.getData().setScale(2.0f);

        gameState = new GameState();
        saveManager = new SaveManager();
        saveManager.load(gameState);

        setScreen(new GameScreen(this, font, gameState));
    }

    @Override
    public void render() {
        super.render();
    }

    @Override
    public void dispose() {
        if (getScreen() != null) getScreen().dispose();
        if (font != null) font.dispose();
    }
}
