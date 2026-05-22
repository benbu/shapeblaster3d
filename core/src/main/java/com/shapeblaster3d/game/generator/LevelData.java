package com.shapeblaster3d.game.generator;

import java.util.ArrayList;
import java.util.List;

public class LevelData {
    public int levelNumber;
    public List<RoomPolygon> rooms = new ArrayList<>();
    public List<CorridorSpec> corridors = new ArrayList<>();
    public List<float[]> allWallSegments = new ArrayList<>(); // each float[]{x1,y1,x2,y2}
    public float spawnX, spawnY;
    public List<EnemySpawnData> enemySpawns = new ArrayList<>();
    public List<DoorData> doors = new ArrayList<>();
    public List<ItemSpawnData> itemSpawns = new ArrayList<>();
    public float exitX, exitY; // level exit trigger position (in secret room)
}
