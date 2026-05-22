package com.shapeblaster3d.game.state;

import java.util.ArrayList;
import java.util.List;

public class GameState {

    private static final int[] EXP_THRESHOLDS = {100, 250, 500, 900, 1400, 2000, 2700, 3500, 4400, 5400};
    private static final int HEALTH_PER_LEVEL = 25;
    private static final int BASE_MAX_HEALTH = 100;

    public int currentLevel = 1;
    public int playerMaxHealth = BASE_MAX_HEALTH;
    public int playerHealth = BASE_MAX_HEALTH;
    public int playerExp = 0;
    public int playerLevel = 0;
    public float weaponDamage = 10f;
    public int weaponTier = 0;
    public List<Integer> heldKeyColors = new ArrayList<>();

    /** Adds exp, levels up if threshold met. Returns true if a level-up occurred. */
    public boolean addExp(int amount) {
        playerExp += amount;
        int threshold = expThreshold(playerLevel);
        if (playerExp >= threshold) {
            playerLevel++;
            playerMaxHealth += HEALTH_PER_LEVEL;
            playerHealth = playerMaxHealth;
            return true;
        }
        return false;
    }

    private int expThreshold(int level) {
        if (level < EXP_THRESHOLDS.length) return EXP_THRESHOLDS[level];
        return EXP_THRESHOLDS[EXP_THRESHOLDS.length - 1] + (level - EXP_THRESHOLDS.length + 1) * 1200;
    }

    private float damageAccum = 0f;

    /** Deals damage (float accumulated to avoid per-frame truncation). Returns true if health hit zero. */
    public boolean takeDamage(float amount) {
        damageAccum += amount;
        int whole = (int) damageAccum;
        if (whole >= 1) {
            damageAccum -= whole;
            playerHealth -= whole;
            if (playerHealth < 0) playerHealth = 0;
        }
        return playerHealth <= 0;
    }

    /** Integer overload for instant/discrete damage sources. */
    public boolean takeDamage(int amount) {
        playerHealth -= amount;
        if (playerHealth < 0) playerHealth = 0;
        return playerHealth <= 0;
    }

    public void healToFull() {
        playerHealth = playerMaxHealth;
    }
}
