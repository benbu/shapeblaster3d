# Shape Blaster 3D — Implementation Task List

## Current Status
**Phases 1–9 implemented (plus Phase 10.1 EntityManager).** All core systems are written and compile cleanly for both desktop (LWJGL3) and GWT targets. The game runs end-to-end: level generation, 3D rendering, FPS camera, enemy AI, hitscan combat, keys/doors, weapon upgrades, HUD, level transitions, death/restart, and save/load. A press-M map overlay was added to inspect level layouts. Remaining work: Phase 10 polish (resource disposal audit, GWT compatibility sweep, performance pass, final deployment verification). Active issues being investigated: room scale may need tuning.

---


This document is ordered by dependency. Tasks within a phase may be worked in parallel where noted, but phases must be completed in order. All Java code lives under `core/src/main/java/com/shapeblaster3d/game/` unless otherwise specified. GWT web target is `html/`. Desktop (LWJGL3) target is used for fast iteration during all phases.

---

## PHASE 1 — Project Infrastructure & Boilerplate Cleanup

### TASK 1.1 ✅ — Clean Up Default libGDX Boilerplate
The generated `ShapeBlasterGame.java` currently contains placeholder code (texture loading, SpriteBatch, etc.). Replace the body of `create()`, `render()`, and `dispose()` with stubs that compile cleanly but do nothing yet. Remove all references to the default libGDX logo image from game logic (the asset files themselves can stay). This creates a clean baseline for building the real game.

### TASK 1.2 ✅ — Define the Package Structure
Create the following empty Java packages (directories) under `core/src/main/java/com/shapeblaster3d/game/`:
- `generator` — level generation pipeline
- `entities` — player, enemies, items
- `render` — rendering helpers
- `screens` — libGDX Screen implementations
- `state` — game state, save data

Do not create any classes yet; just establish the directories so future tasks have a home.

### TASK 1.3 ✅ — Verify GWT Build Pipeline
Run `gradlew html:dist` and confirm the output in `html/build/dist/` is a valid, loading web page. Fix any existing build errors before adding any new code. The goal is a green baseline build (even if the game is blank) that you can return to as a regression check throughout development.

### TASK 1.4 ✅ — Add BitmapFont Asset for HUD Text
The HUD and level splash screen require a font. The project already has `lsans-15` font files copied into the war assets from the default libGDX project setup. Confirm these `.fnt` and `.png` files exist in `assets/` at the project root, and add the font loading inside `ShapeBlasterGame` (or a dedicated `AssetManager` holder) so it is available globally. Use the `BitmapFont` loaded from the `.fnt` file. This is the only non-programmatic asset in the entire game.

---

## PHASE 2 — Core Data Structures & Math Utilities

### TASK 2.1 ✅ — Create `RoomPolygon` Class
Create `generator/RoomPolygon.java`. This class holds the 2D vertex array (as a `float[]` of alternating x,y pairs) that defines a single room's floor outline. It must also store:
- A center point (the geometric centroid of the polygon)
- A unique integer ID assigned during generation
- A `boolean isSecretRoom` flag

Include a static factory method `generateStar(float cx, float cy, int points, float outerR, float innerR, Random rand)` that builds the vertex array for a star polygon by alternating between outer and inner radii around a center at a randomized rotation offset.

Include a static factory method `generateCrescent(float cx, float cy, float outerR, float innerR, float offsetFraction, Random rand)` that approximates a crescent by sampling points along two offset circles and building a closed polygon. The inner circle center is offset from the outer circle center by `offsetFraction * outerR` along a random angle.

Include a static factory method `generateNgon(float cx, float cy, int sides, float radius, Random rand)` for regular or slightly randomized n-gons (pentagon, hexagon, dodecahedron-like shapes) with optional per-vertex radius jitter.

Include a static factory method `generateRectRoom(float cx, float cy, float halfW, float halfH)` for plain rectangular rooms.

All factory methods accept a `Random` instance seeded externally so generation is deterministic.

### TASK 2.2 ✅ — Create `MathUtils2D` Utility Class
Create `generator/MathUtils2D.java` (or place it in a `util/` sub-package). This is a static-methods-only class containing the raw 2D math needed throughout the game:

- `float distPointToSegment(float px, float py, float ax, float ay, float bx, float by)` — returns the shortest distance from point P to the finite line segment AB.
- `float[] closestPointOnSegment(float px, float py, float ax, float ay, float bx, float by)` — returns the nearest point on segment AB to P, as a `{x, y}` float array.
- `boolean circleIntersectsSegment(float cx, float cy, float radius, float ax, float ay, float bx, float by)` — returns true if a circle overlaps the segment.
- `float[] pushBackVector(float cx, float cy, float radius, float ax, float ay, float bx, float by)` — returns the displacement vector `{dx, dy}` to push the circle outside the segment. The direction is the segment's inward normal, magnitude is `radius - distance`.
- `boolean rayIntersectsCircle(float rx, float ry, float rdx, float rdy, float cx, float cy, float radius, float[] tOut)` — checks if an infinite ray from `(rx,ry)` in direction `(rdx,rdy)` hits the circle centered at `(cx,cy)`. Writes the parametric `t` of the nearest intersection into `tOut[0]`. Returns false if no intersection or if `t < 0`.
- `float[] polygonCentroid(float[] verts)` — computes the area-weighted centroid of a simple polygon given as alternating x,y pairs.
- `boolean polygonsOverlap(float[] vertsA, float[] vertsB)` — SAT-based (Separating Axis Theorem) overlap test for two convex polygons, or a simpler bounding-circle pre-check followed by edge-crossing test for concave polygons. Used during room placement to reject overlapping rooms.

### TASK 2.3 ✅ — Create `GameState` Class
Create `state/GameState.java`. This is a plain data container (no libGDX dependencies) holding:
- `int currentLevel` — which level the player is currently on
- `int playerMaxHealth` — the player's current maximum health pool
- `int playerHealth` — current health
- `int playerExp` — accumulated experience points
- `int playerLevel` — how many times the player has leveled up
- `float weaponDamage` — current weapon damage multiplier
- `int weaponTier` — integer tier (0 = base, increases with each upgrade found)
- `List<Integer> heldKeyColors` — list of color IDs for keys the player is currently carrying

Include constants for EXP thresholds per level-up (e.g., an array like `{100, 250, 500, 900, 1400, ...}` with a formula for levels beyond the array). Include a method `addExp(int amount)` that adds exp, checks the threshold, and if exceeded, increments player level, increases max health by a fixed amount (e.g., 25 HP), resets health to the new maximum, and returns `true` if a level-up occurred. Include a `takeDamage(int amount)` method that returns `true` if health drops to zero.

### TASK 2.4 ✅ — Create `SaveManager` Class
Create `state/SaveManager.java`. This class wraps `Gdx.app.getPreferences("ShapeBlaster3DSaves")` and provides:
- `void save(GameState state)` — writes all persistent fields (currentLevel, playerMaxHealth, playerExp, playerLevel, weaponDamage, weaponTier) to Preferences and calls `preferences.flush()`.
- `void load(GameState state)` — reads those same fields back, using sensible defaults if the key is absent (level 1, 100 max health, 0 exp, 1.0 weapon damage, tier 0).
- `void reset()` — clears all keys from the Preferences store and flushes.

Note: `heldKeyColors` is session-only (keys are lost on death/level restart) and must not be persisted.

---

## PHASE 3 — Procedural Level Generation

### TASK 3.1 ✅ — Create `LevelGraph` Class
Create `generator/LevelGraph.java`. This class is responsible for the MST and flood-fill logic. It receives a list of `RoomPolygon` objects and must provide:

**MST Construction:** Implement Kruskal's or Prim's algorithm over the room center points. The edge weight between two rooms is the Euclidean distance between their centroids. The output is a list of pairs of room IDs representing the minimum set of connections needed to link all rooms. The MST guarantees no room is isolated and no unnecessary loops exist.

**Corridor Specification:** For each MST edge, produce a `CorridorSpec` inner class or record containing: the two endpoint room IDs, the start point (on the boundary of room A, closest to room B's centroid), the end point (on the boundary of room B, closest to room A's centroid), and a corridor half-width constant (e.g., 2.0 units). The corridor is the rectangle between these two endpoints extruded by the half-width.

**Flood-Fill Reachability:** Accept a player spawn room ID and a set of locked door positions (added after the fact). Walk the graph from the spawn room using BFS, treating locked door corridors as impassable. Return the set of room IDs reachable from spawn. This is used to verify key/door placement is solvable.

### TASK 3.2 ✅ — Create `LevelData` Class
Create `generator/LevelData.java`. This is an output container produced by the level generator. It holds all data needed for both rendering and gameplay:
- `List<RoomPolygon> rooms`
- `List<CorridorSpec> corridors`
- `float[] combinedFloorVerts` — the merged 2D vertex array for the entire floor (rooms + corridors as a single compound polygon, or as separate meshes — see triangulation task)
- `List<float[]> allWallSegments` — every individual 2D line segment `{x1,y1,x2,y2}` making up room boundaries and corridor sides, used for collision checks
- `Vector2 playerSpawn` — starting position
- `List<EnemySpawnData> enemySpawns` — each entry holds position, enemy type enum, habitat center, habitat radius, and optionally a key color ID if this enemy carries a key
- `List<DoorData> doors` — each entry holds the corridor ID it blocks, position, and key color ID
- `List<ItemSpawnData> itemSpawns` — weapon upgrade pedestal positions, one per secret room
- `int levelNumber`

### TASK 3.3 ✅ — Create `LevelGenerator` Class (Main Pipeline)
Create `generator/LevelGenerator.java`. This is the central orchestrator. Its single public method is `LevelData generate(int levelNumber)`. It executes the following steps in strict order:

**Step 1 — Seed the RNG:** Instantiate `java.util.Random(levelNumber)`. Every subsequent random decision uses this instance exclusively, ensuring Level 1 is always identical.

**Step 2 — Place Rooms:** Determine the number of rooms to place (e.g., base 6 + `levelNumber / 2`, capped at ~20). For each room, pick a random shape type (rectangle, star, crescent, ngon) and random size parameters from level-scaled ranges. Attempt to place the room at a random position. Use the `polygonsOverlap` check from `MathUtils2D` (with a small padding buffer, e.g., 3 units) to reject placements that collide with already-placed rooms. After a fixed number of rejection attempts (e.g., 30 tries), reduce the size and retry. Designate the first successfully placed room as the player spawn room.

**Step 3 — Build MST and Corridors:** Pass the placed rooms to `LevelGraph` to get the MST edge list and the corridor specifications.

**Step 4 — Build Wall Segments:** For each room polygon, iterate its vertices pairwise to extract all boundary line segments. Also extract the long sides of each corridor rectangle as wall segments. Store everything in `LevelData.allWallSegments`.

**Step 5 — Place Secret Room:** Choose an exterior wall segment of a room that is far from the spawn room (sort by distance from spawn centroid and pick from the top 25%). Cut an opening in that wall (remove the segment, replace with two shorter segments flanking a 4-unit gap). Generate a new corridor rectangle pointing outward from the gap for 8–12 units. At the end of the corridor, place a new `RoomPolygon` (always a simple rectangle or n-gon for secret rooms) verified not to overlap anything. Mark it `isSecretRoom = true`. Place a `DoorData` at the entrance of the corridor. Assign a unique color ID to the door. Add the secret room's wall segments to the list.

**Step 6 — Place Enemies:** For each non-secret room, spawn 1–3 enemies (count scales with `levelNumber`). Pick enemy type by weighted random (heavier cubes at low levels, more spheres and pyramids at higher levels). Set each enemy's habitat center to the room's centroid and habitat radius to approximately 60% of the room's bounding radius. Place one enemy per secret room (a harder variant: pick a higher-HP configuration using a level-scaled health multiplier). 

**Step 7 — Assign Keys:** Run `LevelGraph.floodFillReachability` from the spawn room, marking the locked secret corridor as blocked. Collect all enemy spawns in reachable rooms. Pick one at random and assign it the key color matching the secret room's door.

**Step 8 — Place Item Pedestal:** In each secret room, place one `ItemSpawnData` at the room's centroid representing a weapon upgrade.

**Step 9 — Record Player Spawn:** Set `playerSpawn` to a point inside the spawn room, offset from the centroid by a small amount away from the nearest wall.

**Step 10 — Return `LevelData`.**

### TASK 3.4 ✅ — Verify Level Generator with Debug Rendering (2D)
Before building any 3D rendering, add a temporary `DebugScreen.java` in the `screens/` package that uses libGDX's `ShapeRenderer` to draw the generated level in 2D (top-down view). Render:
- Each room polygon outline in white
- Corridor rectangles in gray
- Player spawn as a green dot
- Enemy spawn positions as colored dots (cube=red, pyramid=yellow, sphere=cyan)
- Door positions as magenta lines
- Key-holder enemies with a circle around them
- Secret room in a distinct color (e.g., gold outline)

This screen is only for development verification and will be removed or toggled off later. Run it for level numbers 1–5 and visually confirm the layout is logical, connected, and non-overlapping. Fix any bugs found in `LevelGenerator` before proceeding.

---

## PHASE 4 — 3D World Construction

### TASK 4.1 ✅ — Create `WorldMeshBuilder` Class
Create `render/WorldMeshBuilder.java`. This class takes a `LevelData` and produces a set of libGDX `ModelInstance` objects ready to render. It has one public method: `List<ModelInstance> buildWorld(LevelData data)`.

**Floor Mesh:** Feed each room's vertex array (as a `FloatArray`) into `EarClippingTriangulator.computeTriangles()`. This returns a `ShortArray` of triangle indices. Use `ModelBuilder` and a `MeshPartBuilder` to construct a flat horizontal `Mesh` at Z=0 from these vertices and indices. Assign a flat, unlit floor color material (a dark gray or deep charcoal, e.g., `Color(0.15f, 0.15f, 0.18f, 1f)`). Build a separate floor mesh for each room (not one giant merged mesh) to keep the triangulation straightforward.

**Corridor Floor Mesh:** Each corridor rectangle is a simple quad. Build it as two triangles manually without needing the triangulator. Use the same floor color material.

**Wall Mesh:** For every 2D wall segment `{x1,y1,x2,y2}` in `LevelData.allWallSegments`, create a vertical quad with corners at `(x1, y1, 0)`, `(x2, y2, 0)`, `(x2, y2, 10)`, `(x1, y1, 10)`. Assign a contrasting wall color (e.g., a vivid saturated hue like `Color(0.2f, 0.5f, 1.0f, 1f)` — this can be a tunable constant). All walls share one material instance.

**Material Setup:** All materials must use `ColorAttribute.createDiffuse(color)` only. The `Environment` object passed to `ModelBatch.render()` must have no `DirectionalLight` or `AmbientLight` sources — set environment to null or use an environment with only a full-white ambient light that effectively means "no shading". The goal is flat, unlit colors.

**Disposal:** Store all created `Model` objects in a list for `dispose()` later. The `WorldMeshBuilder` must expose a `dispose()` method that disposes all models it created.

### TASK 4.2 ✅ — Create `SkyboxRenderer` Class
Create `render/SkyboxRenderer.java`. The skybox is a large box (cube) surrounding the entire level, rendered with its faces pointing inward (normals flipped). Use `ModelBuilder` to create a box model with dimensions large enough to enclose any level (e.g., 500x500x200 units). Apply a solid dark color to the top face (deep navy or dark purple) and a slightly different shade to the side faces (slightly lighter). The skybox renders before everything else in the frame. It does not need a depth-write.

Since the skybox is a cube, it uses `ModelBatch.render()` with the same `PerspectiveCamera`, so no special shader is needed. Ensure the camera's far-clip plane extends at least to 600 units to avoid the skybox clipping.

### TASK 4.3 ✅ — Set Up `PerspectiveCamera` with FPS Controls
In the `screens/GameScreen.java` (create this class), set up a `PerspectiveCamera` with:
- Field of view: 75 degrees
- Near clip: 0.1
- Far clip: 600 (to see the skybox)

Create `entities/Player.java` which holds the camera reference and manages all first-person movement. Controls:
- **W/A/S/D** — move forward/strafe left/backward/strafe right. Movement direction is derived from the camera's horizontal forward vector (ignore Z component, normalize on XY). Movement speed: 8 units/second.
- **Mouse movement** — rotate camera yaw (left/right) proportionally to mouse delta X. Rotate camera pitch (up/down) proportionally to mouse delta Y. Clamp pitch to ±80 degrees to prevent gimbal flip.
- **Mouse capture** — call `Gdx.input.setCursorCatched(true)` when the game screen activates. Release on Escape.

Player is treated as a 2D circle on the XY plane with radius 0.4 units. After computing the desired new position from WASD input, run the push-back collision loop (described in Phase 5) against all wall segments before updating the camera's position. Camera Z (height) is fixed at 5.0 units.

### TASK 4.4 ✅ — Create `GameScreen` and Wire Up Rendering
Create `screens/GameScreen.java` implementing `Screen`. In `show()`, load a `LevelData` from `LevelGenerator`, build world meshes via `WorldMeshBuilder`, and set up the skybox, camera, and player. In `render(float delta)`, execute the render loop in this exact order:
1. Clear the screen with `Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT)`.
2. Enable depth testing via `Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)`.
3. Render skybox via `SkyboxRenderer`.
4. Begin `ModelBatch`, render all world `ModelInstance` objects, end `ModelBatch`.
5. (Later phases: render enemies, items, HUD overlay.)

In `dispose()`, call dispose on `WorldMeshBuilder`, skybox, model batch, and all entities.

Hook `GameScreen` into `ShapeBlasterGame.create()` — set it as the initial screen.

---

## PHASE 5 — Collision System

### TASK 5.1 ✅ — Implement Wall Collision Push-Back for Player
In `Player.update(float delta, LevelData levelData)`, after computing the raw desired position from input:

Iterate over every segment in `levelData.allWallSegments`. For each segment, call `MathUtils2D.circleIntersectsSegment()` with the player's new position and radius. If it returns true, call `MathUtils2D.pushBackVector()` and add the resulting displacement to the position. Repeat the entire wall segment loop twice (two iterations of all walls) to handle corner cases where the player is simultaneously near two walls. After the loops, update `camera.position.x` and `camera.position.y` to the corrected position.

This is intentionally simple — no spatial partitioning needed given the level sizes.

### TASK 5.2 ✅ — Implement Hitscan Ray Casting
In `Player.java`, add a method `fireWeapon(LevelData levelData, List<Enemy> enemies)` triggered on left mouse button press. It must:

1. Extract the player's 2D forward direction from the camera's direction vector (normalize the XY components).
2. Iterate all living enemies. For each, call `MathUtils2D.rayIntersectsCircle()` using the player position as ray origin, the 2D forward as direction, and the enemy's position and collision radius.
3. Collect all enemies where a valid intersection exists (t > 0). Find the minimum t value — that enemy is the hit target.
4. If a hit was found, call `enemy.takeDamage(playerWeaponDamage)`. Start the enemy's `flashTimer` (set to 0.1 seconds).
5. Note: hitscan does not check for wall occlusion. Shots pass through walls. This is an acceptable simplification per the PRD.

### TASK 5.3 ✅ — Implement Enemy Wall Collision
Enemies also push back from walls. In `Enemy.update()`, after computing the enemy's desired movement step, apply the same circle-vs-segment push-back loop used by the player. Use the enemy's collision radius (varies by type: cube 0.7, pyramid 0.45, sphere 0.5). Sphere enemies also need push-back since they navigate on the 2D plane even though they render higher.

---

## PHASE 6 — Enemy System

### TASK 6.1 ✅ — Create `EnemyType` Enum
Create `entities/EnemyType.java` with values `CUBE`, `PYRAMID`, `SPHERE`. Include per-type constants accessible as methods or fields:
- `float baseHealth(int levelNumber)` — returns base HP scaled by level (e.g., cube: 80 + levelNumber*15; pyramid: 50 + levelNumber*10; sphere: 30 + levelNumber*8).
- `float moveSpeedIdle` — movement speed during habitat mosey.
- `float moveSpeedAlert` — movement speed when pursuing player.
- `float collisionRadius`
- `float losAngleDegrees` — half-angle of line-of-sight cone.
- `float losRange` — how far the LOS cone extends.
- `float hearingRange` — radius for sound-based alerting (pyramids primarily).
- `int expReward` — experience points dropped on death.
- `Color color` — the flat render color for this enemy type.

### TASK 6.2 ✅ — Create `Enemy` Class
Create `entities/Enemy.java`. Fields:
- `EnemyType type`
- `Vector2 position` — current 2D position
- `float angle` — current facing angle in radians
- `float health`, `float maxHealth`
- `Vector2 habitatCenter`, `float habitatRadius`
- `EnemyState state` — enum: `IDLE`, `MOSEY`, `ALERTED`, `RETURNING`
- `float stateTimer` — seconds remaining in current state (used for idle wait duration and alert cooldown)
- `float flashTimer` — seconds remaining for white flash on hit
- `boolean isDead`
- `Integer keyColorId` — null unless this enemy drops a key
- `boolean keyDropped` — becomes true after death if it carried a key

**FSM Logic in `update(float delta, Vector2 playerPos, boolean playerFired, LevelData levelData)`:**

IDLE: decrement stateTimer. When it hits zero, transition to MOSEY. Pick a random target point within `habitatCenter + habitatRadius` circle. Set stateTimer to a random time (1.5–4.0 seconds).

MOSEY: move toward the mosey target at `moveSpeedIdle`. On arrival (distance < 0.3), transition to IDLE with a new random wait duration (1.0–3.0 seconds). Sphere enemies skip IDLE entirely — they continuously pick new mosey targets on arrival.

ALERTED: move toward player at `moveSpeedAlert`. Apply the type-specific movement modifier — for PYRAMID, compute a perpendicular offset using `sin(totalTime * zigzagFrequency) * zigzagAmplitude` applied to the movement vector's perpendicular. For CUBE and SPHERE, move directly. Decrement the "out-of-detection" timer only when the player is outside detection ranges; reset it whenever the player is detected. When the timer reaches 15 seconds continuously with no detection, transition to RETURNING.

RETURNING: move toward `habitatCenter` at `moveSpeedIdle`. On arrival, transition to IDLE.

**Detection Check (called every frame in MOSEY/IDLE/RETURNING):** 
- LOS cone check: compute the vector from the enemy to the player. If its magnitude is less than `losRange` and the angle between it and the enemy's facing direction is less than `losAngleDegrees`, trigger ALERTED.
- Sound check (for PYRAMID only): if `playerFired` is true this frame and the distance to the player is less than `hearingRange`, trigger ALERTED.

**Damage:** `takeDamage(float amount)` — reduce health, set `flashTimer = 0.1f`. If health <= 0, set `isDead = true`.

**Collision with Player:** In `GameScreen.update()` (or later refactored into `EntityManager`), if a living enemy's distance to the player is less than `(enemy.collisionRadius + playerRadius)`, deal contact damage to the player (e.g., 5–15 HP per second depending on enemy type, using delta time). This check runs every frame. Implement it directly in `GameScreen` during Phase 6; TASK 10.1 will extract it into `EntityManager`.

### TASK 6.3 ✅ — Build Enemy 3D Models Programmatically
Create `render/EnemyModelFactory.java`. This class provides static methods to create `ModelInstance` objects for each enemy type using `ModelBuilder`:
- **CUBE:** Use `ModelBuilder.createBox(w, h, d, material, usage)`. Scale: 1.4 x 1.4 x 1.4 units. Apply the cube's flat color material.
- **PYRAMID:** Build a cone or custom pyramid mesh. Use `ModelBuilder.createCone(diameter, height, diameter, divisions, material, usage)` with 4 divisions for a proper square-base pyramid look. Scale: diameter 1.2, height 1.6.
- **SPHERE:** Use `ModelBuilder.createSphere(diameter, diameter, diameter, divisions_u, divisions_v, material, usage)` with modest divisions (8x8) for performance. Diameter: 1.2 units.

Each enemy's `ModelInstance` is positioned each frame based on `enemy.position.x`, `enemy.position.y`, and a base Z offset. The sphere's Z offset includes the bobbing formula: `renderZ = 4.5f + sin(totalTime * 1.8f) * 0.6f`. Cube and Pyramid Z offset: `renderZ = 0.7f` (half their height).

**Flash Effect:** When `enemy.flashTimer > 0`, override the `ModelInstance`'s material with a white `ColorAttribute`. When it expires, restore the original color. Do this by modifying `modelInstance.materials.get(0)` each frame before rendering.

### TASK 6.4 ✅ — Build Enemy Health Bar Rendering
Each enemy that has taken at least one point of damage renders a floating health bar above their model. The health bar is a pair of flat colored quads rendered via `ModelBatch` (or alternatively via `ShapeRenderer` in screen-space — choose the simplest approach):

**Approach using `ShapeRenderer` in screen-space:** Each frame, for each enemy with `maxHealth > health` (i.e., has taken damage):
1. Project the enemy's world position (at Z=11, i.e., above the wall height) to screen coordinates using `camera.project()`.
2. In a `ShapeRenderer.begin(ShapeType.Filled)` block, draw a gray background rectangle (e.g., 60px wide, 8px tall) at the projected screen coords.
3. Draw a colored foreground rectangle whose width is proportional to `health/maxHealth`, colored green above 60% health, yellow from 30–60%, red below 30%.
4. Draw this in a screen-space pass after the 3D `ModelBatch` is ended (the `ShapeRenderer` uses its own projection matrix set to an orthographic screen-space one).

This approach avoids building individual 3D meshes per enemy health bar, which is simpler and GWT-friendly.

---

## PHASE 7 — Items & Doors

### TASK 7.1 ✅ — Create `Key` and `Door` Classes
Create `entities/Key.java`. A key is a small floating 3D shape (use `ModelBuilder.createBox(0.4, 0.4, 0.4, ...)`) rendered at a fixed position on the floor (Z=0.5) with a color matching its `colorId`. Keys are picked up when the player walks within 1.0 units of their position. On pickup, add the `colorId` to `GameState.heldKeyColors` and mark the key as collected.

Create `entities/Door.java`. A door is a flat vertical quad spanning the corridor opening (matching corridor width and wall height). Its material color matches its `colorId`. Each frame, check if `GameState.heldKeyColors` contains the matching `colorId`. If yes, remove the door's wall segments from the active collision list and stop rendering it (mark `isOpen = true`). The door transitions instantly (no animation). When a door opens, remove its segments from `LevelData.allWallSegments` so enemies and the player can pass through.

Define a color mapping for key/door colors. Use a fixed palette of 4–6 distinct vivid colors (e.g., red=0, green=1, blue=2, yellow=3, purple=4). Reference these by integer ID throughout.

### TASK 7.2 ✅ — Create `WeaponUpgrade` Item
Create `entities/WeaponUpgrade.java`. This is a pedestal item sitting in the center of each secret room. Render it as a small glowing shape — a `ModelBuilder.createCylinder()` pedestal (height 1, diameter 0.8, charcoal color) with a floating `ModelBuilder.createSphere()` on top (diameter 0.5, bright white/yellow). Note: `createOctahedron()` does not exist in libGDX's ModelBuilder — use `createSphere` with low divisions (4x4) for a faceted look if desired. The top piece rotates slowly each frame (apply a Y-axis rotation to its transform matrix using `totalTime * rotationSpeed`).

When the player walks within 1.5 units, auto-collect it:
- Increment `GameState.weaponTier` by 1.
- Set `GameState.weaponDamage` = `baseDamage * (1.0 + 0.5 * weaponTier) * (1.0 + levelNumber * 0.1)`.
- Mark the item as collected and stop rendering it.

### TASK 7.3 ✅ — Build Weapon Model (Player HUD Overlay)
Create `render/WeaponOverlayRenderer.java`. The weapon is a 3D shape rendered in a separate `ModelBatch` pass using an orthographic-style setup that pins it to the bottom-right corner of the viewport. 

The technique: create a secondary `PerspectiveCamera` (or use a fixed local transform) that always renders the weapon model at a fixed offset from the camera center, ignoring world coordinates. The simplest approach: after the main world render, call a new `ModelBatch.begin()`, render the weapon `ModelInstance` with a transform that positions it at a fixed local offset (e.g., translate right 0.6, down 0.5, forward 1.5 from the camera), and call `ModelBatch.end()`. Clear the depth buffer (`Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)`) before this pass so the weapon always draws on top of the world.

The weapon model is built programmatically as a low-poly gun shape — use a `ModelBuilder` with multiple parts: a rectangular box body and a small cylinder barrel. Build it once in `create()` and update its color material when `GameState.weaponTier` changes. Color progression: tier 0 = gray, tier 1 = blue, tier 2 = green, tier 3 = yellow, tier 4 = orange, tier 5+ = red/magenta.

---

## PHASE 8 — HUD & UI Screens

### TASK 8.1 ✅ — Create `HudRenderer` Class
Create `render/HudRenderer.java`. This renders all 2D HUD elements using `SpriteBatch` and `ShapeRenderer` in a screen-space orthographic pass (after all 3D rendering). It must draw:

**Health Bar:** A full-width rectangle at the very bottom of the screen. Height: 18 pixels. First draw a dark gray background rectangle spanning the full viewport width. Then draw a colored foreground rectangle whose width is `(playerHealth / playerMaxHealth) * viewportWidth`. Color: green when above 60%, yellow 30–60%, red below 30%. Do not show text on the health bar — just the color bar.

**Crosshair:** A small plus symbol drawn at the exact screen center. Use two `ShapeRenderer.rectLine()` calls (one horizontal, one vertical), each 16px long and 1.5px thick, in white with 50% alpha.

**Key Inventory:** For each key color in `GameState.heldKeyColors`, draw a small colored square (16x16 px) in the bottom-right corner area, stacked horizontally from right to left above the health bar.

### TASK 8.2 ✅ — Create `LevelSplashScreen` (Transition Overlay)
Create `screens/LevelSplashScreen.java`. This is not a full libGDX `Screen` — it is a lightweight overlay rendered by `GameScreen` for the first 2.5 seconds of each new level load. It:
1. Draws a full-screen black overlay rectangle using `ShapeRenderer` with alpha that fades from 1.0 to 0.0 over the duration.
2. Draws the centered level name text (e.g., "LEVEL 3") using the loaded `BitmapFont` at large scale (GlyphLayout for centering). Font color is white.
3. Once `timer >= 2.5f`, the splash is done and `GameScreen` stops calling it.

The splash activates automatically whenever a new `LevelData` is loaded (both on fresh level entry and on death/restart).

### TASK 8.3 ✅ — Create `GameOverScreen`
Create `screens/GameOverScreen.java` implementing `Screen`. This shows when the player's health reaches zero. Display "GAME OVER" in large centered text, and below it "Press SPACE to retry" in smaller text. On Space press, switch back to `GameScreen` with the same level number (same seed, same layout). Do not save progress on game over — the `SaveManager` only saves on successful level completion.

---

## PHASE 9 — Level Transitions & Progression

### TASK 9.1 ✅ — Implement Level Exit Trigger
The player advances to the next level by reaching a designated exit point. The exit is placed at the far end of the cleared secret room (after the weapon upgrade is collected). Add an `ExitTrigger` position to `LevelData` placed at the room's centroid, which becomes active only after the weapon upgrade in that room has been collected. When the player moves within 1.5 units of the active exit trigger:
1. Save progress via `SaveManager.save(gameState)` — increment `gameState.currentLevel`, save all persistent stats.
2. Clear all session-only state: empty `heldKeyColors`, leave weapon stats intact.
3. Load a new `GameScreen` (or call `GameScreen.loadLevel(currentLevel)` if reusing the screen) with `levelNumber = gameState.currentLevel`.
4. The level splash screen fires immediately on load.

Note: enemies do not need to all be dead to exit. The player just needs the weapon upgrade and physical proximity.

### TASK 9.2 ✅ — Implement Death and Restart Flow
In `GameScreen.update()`, after calling `player.update()` and the enemy contact damage check, test `gameState.playerHealth <= 0`. If true:
1. Call `gameState.takeDamage(0)` just to verify (already handled by `takeDamage` returning true).
2. Transition immediately to `GameOverScreen`.
3. `GameOverScreen`, on Space press, creates a new `GameScreen` using the same `gameState.currentLevel` (not incrementing it). The `SaveManager` does not save on death — the player level and max health are persistent but the current level is the level they died on.

### TASK 9.3 ✅ — Implement Difficulty Scaling per Level
Difficulty is driven entirely by the level number seeded into `LevelGenerator` and the level-scaled formulas already referenced in TASK 3.3. Specifically verify these scale correctly:
- Enemy count: increases per level (TASK 3.3 Step 6 formula).
- Enemy health: `EnemyType.baseHealth(levelNumber)` formulas from TASK 6.1.
- Enemy move speed: add a small multiplicative bonus of `1.0 + levelNumber * 0.02` to both idle and alert speeds — cap at 2x base.
- Number of rooms: increases up to a cap.
- No new enemy types are added at higher levels — just more and tougher ones.
- Weapon damage formula scales with level found (TASK 7.2).

---

## PHASE 10 — Polish & Final Integration

### TASK 10.1 ✅ — Implement `EntityManager` Class
Create `entities/EntityManager.java`. This class owns lists of all `Enemy`, `Key`, `Door`, and `WeaponUpgrade` instances for the current level. It exposes:
- `void update(float delta, Player player, LevelData levelData, GameState gameState)` — iterates all entities, calls their update methods, checks player-enemy contact damage, checks player-key proximity, checks player-item proximity, checks door open conditions.
- `void render(ModelBatch batch, Camera camera)` — iterates all enemies and items, calls their render methods with the batch.
- `void dispose()` — disposes all model instances.
- Population method: `void populate(LevelData levelData, GameState gameState)` — creates all entity objects from `LevelData` spawn data.

This consolidates entity logic that was previously scattered across individual entity classes.

### TASK 10.2 — Remove `DebugScreen` from Build
Delete or permanently disable the `DebugScreen.java` created in TASK 3.4. Ensure it is not referenced anywhere in the codebase. Confirm the GWT build is not including it (check imports in `GwtLauncher.java` and the GWT module XML files).

### TASK 10.3 — Dispose All Resources Correctly
Audit every class that creates a libGDX resource (`Model`, `ModelBatch`, `SpriteBatch`, `ShapeRenderer`, `BitmapFont`) and ensure every one has a corresponding `dispose()` call when the screen is destroyed. The chain must be:
- `ShapeBlasterGame.dispose()` calls `currentScreen.dispose()`.
- Each `Screen.dispose()` calls `EntityManager.dispose()`, `WorldMeshBuilder.dispose()`, `HudRenderer.dispose()`, etc.
- `EntityManager.dispose()` calls dispose on all enemy and item model instances.
- `WorldMeshBuilder.dispose()` disposes all created `Model` objects.

GWT/WebGL has limited GPU memory. Resource leaks will cause the browser tab to crash after a few level transitions.

### TASK 10.4 — Fix GWT-Incompatible Code
Before the final GWT compile, audit for these known GWT-incompatible patterns:
- No `java.io.*` file classes anywhere.
- No `System.out.println()` — use `Gdx.app.log("TAG", "message")` instead.
- No Java reflection (`Class.forName()`, etc.).
- No `Thread` creation. No `java.util.Timer`.
- No external `.g3db`/`.obj` model loading.
- `java.util.Random` is fine (GWT-emulated). `java.util.ArrayList`, `HashMap` are fine.
- `java.awt.*` is completely banned — do not import it.

Compile with `gradlew html:dist` and fix all GWT compile errors. These are often more cryptic than standard Java errors; examine the output in `html/build/gwt/` for specific class names.

### TASK 10.5 — Performance Pass for GWT Target
After achieving a working GWT build, measure frame time in-browser (use browser DevTools Performance tab). Target: 60 FPS on a mid-range desktop browser. Likely bottlenecks and fixes:
- **Too many individual model instances:** If each wall segment is its own `ModelInstance`, batch them. In `WorldMeshBuilder`, combine all wall quads into a single `Mesh` (single `ModelInstance`) rather than one per segment. Use `MeshPartBuilder` to add all quads to one part.
- **Wall collision loop:** The push-back iterates all wall segments every frame per entity. If there are 200+ segments, this can be slow. Pre-build a list of segments per room and only check segments within nearby rooms (determine which room each entity is in using a bounding-box lookup). This is optional if performance is acceptable.
- **Enemy health bar projection:** Project only enemies visible to the camera. Use `camera.frustum.sphereInFrustum()` to cull off-screen enemies.
- **ModelBatch sorting:** `ModelBatch` by default sorts by shader then by distance. This is fine for opaque geometry. Ensure no transparent materials are used (except the HUD fade-in overlay) — transparency sorting is expensive.

### TASK 10.6 — Final GWT Deployment Verification
Run `gradlew html:dist`. Verify the output in `html/build/dist/`:
- `index.html` loads correctly in a local browser (use a local HTTP server, e.g., `python -m http.server` in the `dist/` directory, since GWT requires HTTP for asset loading).
- Total payload size is under 3MB (expected: mainly the GWT-compiled JS).
- The game runs at stable framerate.
- LocalStorage saves and loads correctly (progress survives a browser refresh).
- Mouse capture (`setCursorCatched(true)`) works in the browser (may require a click to focus first — this is standard browser behavior and not a bug).
- The GWT module XML (`GdxDefinition.gwt.xml`) includes all necessary source modules. If any new packages were added, ensure they are covered by the `<source path='...'>` entries.

---

## Appendix: Dependency Order Summary

The following is a quick reference for the required order:

1. Phase 1 (infrastructure) — no dependencies
2. Phase 2 (data structures) — requires Phase 1
3. Phase 3 (level generator) — requires Phase 2; TASK 3.4 debug view is self-contained
4. Phase 4 (3D world) — requires Phase 3 for `LevelData`; TASK 4.3/4.4 require Phase 1 screen setup
5. Phase 5 (collision) — requires Phase 4 for wall segment data and Phase 4.3 for Player class
6. Phase 6 (enemies) — requires Phase 5 for wall collision; TASK 6.4 health bars require Phase 4.4 render loop
7. Phase 7 (items/doors) — requires Phase 6 (key carriers are enemies); requires Phase 4.1 for rendering
8. Phase 8 (HUD/UI) — requires Phase 6 for health data; requires Phase 2.3 for GameState
9. Phase 9 (progression) — requires Phases 6, 7, 8 to be complete
10. Phase 10 (polish) — requires all prior phases

Within each phase, tasks numbered sequentially should generally be done in order due to class dependencies, except where noted as parallel-safe.
