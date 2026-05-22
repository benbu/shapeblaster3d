package com.shapeblaster3d.game.render;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.Vector3;
import com.shapeblaster3d.game.entities.Player;
import com.shapeblaster3d.game.state.GameState;

public class WeaponOverlayRenderer {

    private static final float FLASH_DURATION = 0.07f;
    // Distance in front of the weapon camera to place the flash sphere
    private static final float FLASH_DIST = 1.5f;

    private final Model flashModel;
    private final ModelInstance flashInst;
    private final ModelBatch batch;
    private final PerspectiveCamera weaponCam;
    private float flashTimer = 0f;

    public WeaponOverlayRenderer(int width, int height) {
        int usage = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
        ModelBuilder mb = new ModelBuilder();

        flashModel = mb.createSphere(0.14f, 0.14f, 0.14f, 6, 6,
            new Material(ColorAttribute.createDiffuse(new Color(1f, 0.95f, 0.5f, 1f))), usage);
        flashInst = new ModelInstance(flashModel);

        weaponCam = new PerspectiveCamera(75f, width, height);
        weaponCam.near = 0.01f;
        weaponCam.far  = 20f;

        batch = new ModelBatch();
    }

    public void render(Camera worldCamera, GameState gameState, Player player, float delta) {
        if (player.firedThisFrame) flashTimer = FLASH_DURATION;
        else flashTimer = Math.max(0f, flashTimer - delta);

        if (flashTimer <= 0f) return;

        // Sync weapon camera to world camera orientation, positioned at origin
        weaponCam.position.set(0, 0, 0);
        weaponCam.direction.set(worldCamera.direction);
        weaponCam.up.set(worldCamera.up);
        weaponCam.viewportWidth  = worldCamera.viewportWidth;
        weaponCam.viewportHeight = worldCamera.viewportHeight;
        weaponCam.update();

        // Place flash at screen center (along cam direction from origin)
        Vector3 flashPos = new Vector3(worldCamera.direction).nor().scl(FLASH_DIST);
        float scale = 0.5f + (flashTimer / FLASH_DURATION) * 0.8f;
        flashInst.transform.setToTranslation(flashPos);
        flashInst.transform.scale(scale, scale, scale);

        com.badlogic.gdx.Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(weaponCam);
        batch.render(flashInst);
        batch.end();
    }

    public void resize(int width, int height) {
        weaponCam.viewportWidth  = width;
        weaponCam.viewportHeight = height;
        weaponCam.update();
    }

    public void dispose() {
        batch.dispose();
        flashModel.dispose();
    }
}
