package com.shapeblaster3d.game.state;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

public class SaveManager {

    private static final String PREFS_NAME = "ShapeBlaster3DSaves";

    private Preferences prefs() {
        return Gdx.app.getPreferences(PREFS_NAME);
    }

    public void save(GameState state) {
        Preferences p = prefs();
        p.putInteger("currentLevel", state.currentLevel);
        p.putInteger("playerMaxHealth", state.playerMaxHealth);
        p.putInteger("playerExp", state.playerExp);
        p.putInteger("playerLevel", state.playerLevel);
        p.putFloat("weaponDamage", state.weaponDamage);
        p.putInteger("weaponTier", state.weaponTier);
        p.flush();
    }

    public void load(GameState state) {
        Preferences p = prefs();
        state.currentLevel   = p.getInteger("currentLevel",   1);
        state.playerMaxHealth= p.getInteger("playerMaxHealth",100);
        state.playerExp      = p.getInteger("playerExp",      0);
        state.playerLevel    = p.getInteger("playerLevel",    0);
        state.weaponDamage   = p.getFloat  ("weaponDamage",   10f);
        state.weaponTier     = p.getInteger("weaponTier",     0);
        state.playerHealth   = state.playerMaxHealth;
        state.heldKeyColors.clear();
    }

    public void reset() {
        Preferences p = prefs();
        p.clear();
        p.flush();
    }
}
