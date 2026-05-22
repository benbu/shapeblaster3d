package com.shapeblaster3d.game.entities;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.shapeblaster3d.game.generator.*;
import com.shapeblaster3d.game.generator.EnemySpawnData.EnemyTypeId;
import com.shapeblaster3d.game.generator.ItemSpawnData.ItemType;
import com.shapeblaster3d.game.generator.MathUtils2D;
import com.shapeblaster3d.game.render.EnemyModelFactory;
import com.shapeblaster3d.game.state.GameState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class EntityManager {

    private static final Color WHITE = Color.WHITE;
    private static final Color[] KEY_COLORS = {
        Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.PURPLE
    };

    public final List<Enemy> enemies = new ArrayList<>();
    public final List<Key> keys = new ArrayList<>();
    public final List<Door> doors = new ArrayList<>();
    public final List<WeaponUpgrade> upgrades = new ArrayList<>();

    private static final float ATTACK_DIST    = 2.5f;
    private static final float MIN_ENEMY_DIST = 2.0f;

    private final EnemyModelFactory enemyFactory = new EnemyModelFactory();
    private final List<ModelInstance> keyModels = new ArrayList<>();
    private final List<ModelInstance> doorModels = new ArrayList<>();
    private final List<ModelInstance> upgradeModels = new ArrayList<>();


    public void populate(LevelData levelData, GameState gameState) {
        clear();
        Random rand = new Random(levelData.levelNumber * 31337L);

        // Enemies
        for (EnemySpawnData sd : levelData.enemySpawns) {
            EnemyType et = mapType(sd.type);
            Enemy e = new Enemy(et, sd.x, sd.y, sd.habitatCx, sd.habitatCy, sd.habitatRadius,
                levelData.levelNumber, rand);
            e.keyColorId = sd.keyColorId;
            enemies.add(e);
        }

        // Keys (spawned on enemy death — tracked in update)
        // Doors
        for (DoorData dd : levelData.doors) {
            Color doorColor = keyColor(dd.keyColorId);
            com.badlogic.gdx.graphics.g3d.Material mat = new com.badlogic.gdx.graphics.g3d.Material(
                com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(doorColor));
            com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
            ModelInstance doorInst = new ModelInstance(
                mb.createBox(4.0f, 0.3f, 10f, mat,
                    com.badlogic.gdx.graphics.VertexAttributes.Usage.Position |
                    com.badlogic.gdx.graphics.VertexAttributes.Usage.Normal));
            doorInst.transform.setToTranslation(dd.x, dd.y, 5f);
            doorModels.add(doorInst);

            // Door wall segments: two horizontal segments blocking the corridor opening
            List<float[]> segs = new ArrayList<>();
            float hw = 2.1f;
            segs.add(new float[]{dd.x - hw, dd.y, dd.x + hw, dd.y});
            levelData.allWallSegments.addAll(segs);

            Door door = new Door(dd.corridorId, dd.keyColorId, dd.x, dd.y, segs, levelData, doorInst);
            doors.add(door);
        }

        // Weapon upgrades
        for (ItemSpawnData isd : levelData.itemSpawns) {
            if (isd.type != ItemType.WEAPON_UPGRADE) continue;
            com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
            int usage = com.badlogic.gdx.graphics.VertexAttributes.Usage.Position |
                        com.badlogic.gdx.graphics.VertexAttributes.Usage.Normal;

            com.badlogic.gdx.graphics.g3d.Material pedMat = new com.badlogic.gdx.graphics.g3d.Material(
                com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(
                    new Color(0.2f, 0.2f, 0.2f, 1f)));
            ModelInstance pedestal = new ModelInstance(mb.createCylinder(0.8f, 1f, 0.8f, 8, pedMat, usage));
            pedestal.transform.setToTranslation(isd.x, isd.y, 0.5f);

            com.badlogic.gdx.graphics.g3d.Material orbMat = new com.badlogic.gdx.graphics.g3d.Material(
                com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(Color.WHITE));
            ModelInstance orb = new ModelInstance(mb.createSphere(0.5f, 0.5f, 0.5f, 6, 6, orbMat, usage));
            orb.transform.setToTranslation(isd.x, isd.y, 2.2f);

            upgradeModels.add(pedestal);
            upgradeModels.add(orb);

            upgrades.add(new WeaponUpgrade(isd.x, isd.y, levelData.levelNumber, pedestal, orb));
        }
    }

    public void update(float delta, Player player, LevelData levelData, GameState gameState) {
        float px = player.camera.position.x;
        float py = player.camera.position.y;

        // Handle weapon fire
        if (player.firedThisFrame) {
            Enemy hit = player.fireWeapon(enemies);
            if (hit != null) {
                hit.takeDamage(gameState.weaponDamage);
                if (hit.isDead) {
                    gameState.addExp(hit.type.expReward);
                    spawnKeyIfCarrier(hit, levelData);
                }
            }
        }

        // Update enemies
        for (Enemy e : enemies) {
            e.update(delta, px, py, player.firedThisFrame, levelData, levelData.levelNumber);

            if (!e.isDead) {
                float dist = MathUtils2D.dist(px, py, e.x, e.y);

                // Push enemy away if too close to player
                if (dist < MIN_ENEMY_DIST && dist > 1e-4f) {
                    float push = (MIN_ENEMY_DIST - dist) / dist;
                    e.x += (e.x - px) * push;
                    e.y += (e.y - py) * push;
                }

                // Contact damage
                if (dist < ATTACK_DIST) {
                    gameState.takeDamage(e.type.contactDamagePerSecond() * delta);
                }
            }
        }

        // Update keys
        for (Key k : keys) k.update(px, py, gameState);

        // Update doors
        for (Door d : doors) d.update(gameState);

        // Update upgrades
        for (WeaponUpgrade u : upgrades) u.update(delta, px, py, gameState);

        // Update enemy model transforms and flash
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            // model transform is set during render
        }
    }

    private void spawnKeyIfCarrier(Enemy e, LevelData levelData) {
        if (e.keyColorId == null || e.keyDropped) return;
        e.keyDropped = true;
        Color kColor = keyColor(e.keyColorId);
        com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
        com.badlogic.gdx.graphics.g3d.Material mat = new com.badlogic.gdx.graphics.g3d.Material(
            com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createDiffuse(kColor));
        ModelInstance inst = new ModelInstance(
            mb.createBox(0.4f, 0.4f, 0.4f, mat,
                com.badlogic.gdx.graphics.VertexAttributes.Usage.Position |
                com.badlogic.gdx.graphics.VertexAttributes.Usage.Normal));
        inst.transform.setToTranslation(e.x, e.y, 0.5f);
        keyModels.add(inst);
        keys.add(new Key(e.x, e.y, e.keyColorId, inst));
    }

    public void render(ModelBatch batch, Camera camera, float totalTime, Environment env) {
        // Enemies
        for (Enemy e : enemies) {
            if (e.isDead) continue;
            ModelInstance inst = getOrCreateEnemyModel(e);
            if (inst == null) continue;
            float rz = e.getRenderZ();
            inst.transform.setToTranslation(e.x, e.y, rz);
            // Rotate cone (PYRAMID) so its axis points along Z (up)
            if (e.type == EnemyType.PYRAMID) inst.transform.rotate(1, 0, 0, -90);
            if (e.flashTimer > 0) {
                EnemyModelFactory.setColor(inst, WHITE);
            } else {
                EnemyModelFactory.setColor(inst, e.type.color);
            }
            if (camera.frustum.sphereInFrustum(new Vector3(e.x, e.y, rz), e.type.collisionRadius + 1f)) {
                batch.render(inst, env);
            }
        }

        // Keys
        for (Key k : keys) {
            if (k.collected || k.modelInstance == null) continue;
            batch.render(k.modelInstance, env);
        }

        // Doors
        for (Door d : doors) {
            if (d.isOpen || d.modelInstance == null) continue;
            batch.render(d.modelInstance, env);
        }

        // Upgrades
        for (WeaponUpgrade u : upgrades) {
            if (u.collected) continue;
            if (u.pedestal != null) batch.render(u.pedestal, env);
            if (u.orb != null) batch.render(u.orb, env);
        }
    }

    // ---- Enemy model cache ----
    private final List<ModelInstance> enemyInstances = new ArrayList<>();

    private ModelInstance getOrCreateEnemyModel(Enemy e) {
        int idx = enemies.indexOf(e);
        while (enemyInstances.size() <= idx) enemyInstances.add(null);
        if (enemyInstances.get(idx) == null) {
            enemyInstances.set(idx, enemyFactory.createModel(e.type));
        }
        return enemyInstances.get(idx);
    }

    private static Color keyColor(int id) {
        if (id >= 0 && id < KEY_COLORS.length) return KEY_COLORS[id];
        return Color.WHITE;
    }

    private static EnemyType mapType(EnemyTypeId id) {
        switch (id) {
            case CUBE:    return EnemyType.CUBE;
            case PYRAMID: return EnemyType.PYRAMID;
            case SPHERE:  return EnemyType.SPHERE;
            default:      return EnemyType.CUBE;
        }
    }

    public void clear() {
        enemies.clear();
        keys.clear();
        doors.clear();
        upgrades.clear();
        enemyInstances.clear();
        keyModels.clear();
        doorModels.clear();
        upgradeModels.clear();
    }

    public void dispose() {
        enemyFactory.dispose();
        for (ModelInstance mi : doorModels)    if (mi.model != null) mi.model.dispose();
        for (ModelInstance mi : keyModels)     if (mi.model != null) mi.model.dispose();
        for (ModelInstance mi : upgradeModels) if (mi.model != null) mi.model.dispose();
        clear();
    }
}
