package com.shapeblaster3d.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.shapeblaster3d.game.ShapeBlasterGame;
import com.shapeblaster3d.game.entities.EntityManager;
import com.shapeblaster3d.game.entities.Player;
import com.shapeblaster3d.game.generator.LevelData;
import com.shapeblaster3d.game.generator.LevelGenerator;
import com.shapeblaster3d.game.generator.MathUtils2D;
import com.shapeblaster3d.game.render.*;
import com.shapeblaster3d.game.state.GameState;
import com.shapeblaster3d.game.state.SaveManager;

import java.util.List;

public class GameScreen extends ScreenAdapter {

    private static final float EXIT_RADIUS = 1.5f;

    private final ShapeBlasterGame game;
    private final BitmapFont font;
    private final GameState gameState;
    private final SaveManager saveManager = new SaveManager();

    private LevelData levelData;
    private Player player;
    private EntityManager entityManager;
    private WorldMeshBuilder worldMeshBuilder;
    private SkyboxRenderer skybox;
    private WeaponOverlayRenderer weaponOverlay;
    private HudRenderer hud;
    private LevelSplashOverlay splash;
    private MapOverlay mapOverlay;
    private ModelBatch modelBatch;

    private List<com.badlogic.gdx.graphics.g3d.ModelInstance> worldInstances;
    private Environment environment;
    private float totalTime = 0f;

    public GameScreen(ShapeBlasterGame game, BitmapFont font, GameState gameState) {
        this.game = game;
        this.font = font;
        this.gameState = gameState;
    }

    @Override
    public void show() {
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        loadLevel(gameState.currentLevel, w, h);
        // Cursor is captured on first click (required by browser pointer lock policy)
    }

    private void loadLevel(int levelNumber, int w, int h) {
        // Dispose old resources
        if (player != null)           player.dispose();
        if (worldMeshBuilder != null) worldMeshBuilder.dispose();
        if (entityManager != null)    entityManager.dispose();
        if (modelBatch != null)       modelBatch.dispose();
        if (skybox != null)           skybox.dispose();
        if (weaponOverlay != null)    weaponOverlay.dispose();
        if (hud != null)              hud.dispose();
        if (splash != null)           splash.dispose();
        if (mapOverlay != null)       mapOverlay.dispose();

        LevelGenerator gen = new LevelGenerator();
        levelData = gen.generate(levelNumber);

        worldMeshBuilder = new WorldMeshBuilder();
        worldInstances = worldMeshBuilder.buildWorld(levelData);
        environment = worldMeshBuilder.buildEnvironment(levelData);

        player = new Player(levelData.spawnX, levelData.spawnY);

        entityManager = new EntityManager();
        entityManager.populate(levelData, gameState);

        DefaultShader.Config shaderConfig = new DefaultShader.Config();
        shaderConfig.numPointLights = 12;
        modelBatch = new ModelBatch(new DefaultShaderProvider(shaderConfig));
        skybox = new SkyboxRenderer();
        weaponOverlay = new WeaponOverlayRenderer(w, h);
        hud = new HudRenderer(w, h);
        splash = new LevelSplashOverlay(font, w, h);
        mapOverlay = new MapOverlay(font);
        splash.trigger(levelNumber);

        totalTime = 0f;
        gameState.currentLevel = levelNumber;
    }

    @Override
    public void render(float delta) {
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        totalTime += delta;

        // Map overlay toggle — pause game logic while map is open
        mapOverlay.update(delta);
        if (mapOverlay.isVisible()) {
            // Release cursor while map is open so M key registers
            if (Gdx.input.isCursorCatched()) Gdx.input.setCursorCatched(false);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
            mapOverlay.render(levelData,
                player.camera.position.x, player.camera.position.y,
                entityManager.enemies, entityManager.keys, entityManager.upgrades,
                w, h);
            return;
        }

        // Update
        player.update(delta, levelData, gameState);
        entityManager.update(delta, player, levelData, gameState);
        splash.update(delta);

        // Death check
        if (gameState.playerHealth <= 0) {
            game.setScreen(new GameOverScreen(game, font, gameState));
            return;
        }

        // Level exit check (only if weapon upgrade collected)
        boolean upgradeCollected = entityManager.upgrades.isEmpty() ||
            entityManager.upgrades.stream().allMatch(u -> u.collected);
        if (upgradeCollected) {
            float px = player.camera.position.x, py = player.camera.position.y;
            if (MathUtils2D.dist(px, py, levelData.exitX, levelData.exitY) < EXIT_RADIUS) {
                saveManager.save(gameState);
                gameState.currentLevel++;
                gameState.heldKeyColors.clear();
                gameState.healToFull();
                loadLevel(gameState.currentLevel, w, h);
                return;
            }
        }

        // Render
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);

        skybox.render(player.camera);

        modelBatch.begin(player.camera);
        for (com.badlogic.gdx.graphics.g3d.ModelInstance inst : worldInstances) {
            modelBatch.render(inst, environment);
        }
        entityManager.render(modelBatch, player.camera, totalTime, environment);
        modelBatch.end();

        weaponOverlay.render(player.camera, gameState, player, delta);
        hud.render(gameState, entityManager.enemies, player.camera, w, h);
        splash.render(w, h);
    }

    @Override
    public void resize(int width, int height) {
        if (player != null)       player.resize(width, height);
        if (hud != null)          hud.resize(width, height);
        if (splash != null)       splash.resize(width, height);
        if (weaponOverlay != null) weaponOverlay.resize(width, height);
        if (mapOverlay != null)   mapOverlay.resize(width, height);
    }

    @Override
    public void dispose() {
        if (player != null)           player.dispose();
        if (worldMeshBuilder != null) worldMeshBuilder.dispose();
        if (entityManager != null)    entityManager.dispose();
        if (modelBatch != null)       modelBatch.dispose();
        if (skybox != null)           skybox.dispose();
        if (weaponOverlay != null)    weaponOverlay.dispose();
        if (hud != null)              hud.dispose();
        if (splash != null)           splash.dispose();
        if (mapOverlay != null)       mapOverlay.dispose();
    }
}
