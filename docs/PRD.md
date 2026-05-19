# Product Requirement Document (PRD)

## Project Name: Shape Blaster 3D
**Version:** 1.0  
**Target Environment:** Web Browsers (HTML5 / GWT via libGDX)  
**Architecture Style:** Procedural 1st Person Geometric Action Game  

---

## 1. Executive Summary & Core Concept
**Shape Blaster 3D** is a minimalist, fast-paced first-person action game built with Java and libGDX, designed specifically to be hosted and played embedded within standard web browsers via GWT (GWT HTML5 compilation). 

The game features an infinite array of procedurally generated, open-air geometric arenas under a skybox. The player, lacking a visible character model but wielding a dynamic geometric weapon overlay, must navigate complex floorplans made of diverse shapes, hunting down aggressive geometric entities. The gameplay loop focuses on defeating enemies, securing colored keys to unlock matching doors, tracking down permanent weapon stat upgrades, accumulating experience to level up maximum vitality, and driving deeper into an infinite sequence of escalating difficulties.

---

## 2. Technical Stack & Deployment Constraints
* **Engine Framework:** libGDX (Core Java API).
* **Target Build Compilation:** GWT (Google Web Toolkit) backend to cross-compile Java into optimized HTML5/WebGL JavaScript.
* **Asset Strategy:** 100% Programmatic generation. No external 3D file formats (`.g3db`, `.fbx`, `.obj`) or heavy texture sheets are permitted. All meshes, collision boundaries, and material definitions are calculated at runtime via code to achieve an instantaneous web-loading payload (< 3MB package size).
* **Data Persistence:** Persistent player stats, unlocked depth, and progression are bound via the libGDX `Preferences` interface, routing natively to the browser's HTML5 `LocalStorage`. Standard Java File I/O operations are strictly omitted due to GWT compilation restrictions.
* **Rendering Paradigm:** Unlit, vibrant, flat solid colors utilizing the core libGDX `ModelBatch` and `DefaultShader`. Lighting environments are disabled to maximize rendering performance across lower-end browser platforms while ensuring a sharp, stylized vector aesthetic.

---

## 3. Procedural Level Generation (LevelGenerator)
The level layout pipeline executes deterministically utilizing the current Level Number directly as the initialization seed (`java.util.Random(levelNumber)`). Level 1 remains mathematically identical for every player worldwide due to this shared seed paradigm.

### 3.1 Layout Phase
1. **Room Layout Generation:** A designated array of randomized 2D shapes (e.g., standard boxes, circles, stars, dodecahedrons, crescent moons, and custom non-convex curves defined by randomized edge configurations) are strewn across a continuous 2D horizontal plane ($X, Y$ coordinate space).
2. **Minimum Spanning Tree (MST):** To prevent overlapping chaos and guarantee structural integrity, an MST algorithm evaluates the center positions of all isolated 2D shapes, establishing the optimal minimum network graph required to link every room.
3. **Corridor Construction:** Narrow 2D rectangles are injected along the generated edges of the MST graph, physically connecting the disparate shapes into a singular, complex, continuous 2D compound polygon footprint.
4. **Secret Room and Key Placement:** * A programmatic graph walk / flood-fill calculation executes from the player's initial spawn location to categorize all baseline accessible areas.
   * Following layout completion, the engine selects an exterior boundary wall far away from the spawn coordinates, cuts an opening, and injects a dedicated corridor leading into an isolated, non-overlapping secret reward room.
   * A colored Locked Door is positioned across the entryway to this corridor.
   * The generation algorithm selects a specific enemy instance residing strictly within the initial accessible region and flags it as the bearer of the color-matched key required to clear that specific threshold.

### 3.2 3D Extrusion Phase
* **Floor Triangulation:** The composite 2D polygon floorplan (containing potentially concave shapes like stars or crescents) is fed directly into the libGDX `EarClippingTriangulator`. This decomposes the complex 2D spatial layouts into clean index arrays of primitive triangles rendered via `ModelBuilder`.
* **Wall Extrusion:** The outer boundary vertices of the compound 2D floorplan are read sequentially. The generator creates vertical 3D quads (rectangles) extending upwards from a fixed base floor level ($Z = 0$) to a rigid ceiling baseline ($Z = 10$). 
* **Environment:** The floor and walls are rendered with flat, unlit, highly contrasting solid colors. The arena is completely open-air overhead, bounded externally by a lightweight skybox layout.

---

## 4. Entity Architecture & Systems

### 4.1 Player Character & Interaction
* **Perspective:** Fixed First-Person view utilizing a 3D camera (`PerspectiveCamera`). The player possesses no visible body or character meshes.
* **Weapon Manifestation:** A stylized, floating geometric 3D mesh overlay is locked to the bottom right of the camera viewport. The gun model does not alter its structural shape when superior tiers are collected; instead, it scales up in stat tracking and modifies its emissive color and glow intensity to visually reflect its damage level.
* **Combat Mechanics (Hitscan):** Weapons utilize an instant hitscan calculation. Activating the fire input casts a 2D mathematical ray outward along the player's forward orientation vector. The nearest enemy boundary intersected by the ray instantly receives damage.
* **Visual Hit Feedback:** Upon receiving hitscan damage, an enemy's material attributes are overridden with a solid white mask via a `flashTimer` flag for a brief duration (e.g., 0.1 seconds), providing distinct, instant player feedback.

### 4.2 Enemy System & FSM
All enemies operate on a 2D planar space ($X, Y$) for navigation logic, featuring distinct behaviors mapped to geometric archetypes. They possess a 3D health bar rectangle that renders floating directly above their geometric boundary coordinates *only after* they have sustained damage.

```
+---------------+------------------------+---------------------------------------+
| Shape Type    | Movement Style         | Aggression & Senses                   |
+---------------+------------------------+---------------------------------------+
| Cube (Ground) | Slow, high-health tank | Wide Line of Sight (LOS) cone;        |
|               | Direct straight line   | Pursues player linearly on alert.     |
+---------------+------------------------+---------------------------------------+
| Pyramid       | Fast, medium-health    | Small LOS cone but vast hearing range.|
| (Ground)      | Perpendicular sine wave| Alerts on nearby hitscan gun noise.    |
|               | Jagged zig-zag pattern |                                       |
+---------------+------------------------+---------------------------------------+
| Sphere (Air)  | Constant organic float | Ignores idle/wait patterns entirely.  |
|               | Continuous bobbing     | Always moving. Bee-lines on alert.    |
+---------------+------------------------+---------------------------------------+
```

* **The Idle/Mosey Cycle:** While unalerted, enemies execute a cyclic loop: move a short distance within their assigned "Habitat Point" (a defined center point matching the room's origin shape combined with an operational radius), stop and wait for a randomized duration, and repeat.
* **Alert & Path Loss Mechanics:** Enemies trigger alert states via independent visual detection cones or auditory hearing radii. Once alerted, they pursue the player continuously, damaging the player on physical intersection. If the player manages to break line-of-sight and remain completely outside the enemy's detection parameters for more than 15 continuous seconds, the enemy drops aggression and navigates back to its native Habitat Point.

---

## 5. Collision & Physics Mechanics
To maintain high performance and low complexity on web targets, full 3D physics frameworks (e.g., Bullet Physics) are completely banned.
* **Planar Boundaries:** The player and ground enemies are treated natively as 2D circle bounds on the horizontal floor plane.
* **Wall Collisions:** During updating phases, the position vectors are verified against every individual 2D line segment making up the room and corridor perimeters. If a character boundary circle intersects a wall segment, a push-back calculation projects the character outward along the segment's normal vector.
* **Enemy Obstacle Navigation:** Enemies utilize direct linear vector paths toward the player when tracking them. While this simple approach can cause entities to temporarily push up against protruding corridor wall corners, their dynamic behaviors (such as the Pyramid's zig-zag pathing matrix) provide organic self-correction.
* **Airborne Bobbing Logic:** The Sphere enemy calculates its actual physical movement coordinates on the flat 2D $X, Y$ coordinate layout. Its constant vertical bobbing behavior is purely a visual transformation handled during the rendering loop by translating its model draw matrix along the vertical $Z$ plane using a time-scaled trigonometric function:
  $$\	ext{Render}_Z = 	ext{Base}_Z + (\sin(	ext{TotalTime} \times 	ext{Speed}) \times 	ext{Amplitude})\\$$

---

## 6. Progression, Loop, & Meta Systems
* **The Key Economy:** Keys drop reliably from designated enemies located inside accessible zones. Players can accumulate and carry multiple keys simultaneously. Each key features a distinctive color attribute that uniquely maps to a matching colored door guarding a deep reward chamber.
* **Weapon Scaling:** Locked secret reward rooms contain a central pedestal displaying a permanent weapon upgrade. Collecting this item scales up the base damage output modifier of the player's hitscan weapon and advances its color/glow status indicators. The weapon damage formula scales deterministically relative to the level depth where it was secured.
* **Experience Points (EXP) & Leveling Up:** Defeating geometric entities yields fixed experience points. Upon reaching predefined EXP thresholds, the player levels up, which permanently boosts their maximum health pool and instantly fills their current health bar to full capacity.
* **Game Over & Reset Mechanics:** If the player's health pool drops to zero, they suffer a Game Over. The environment immediately reinitializes, forcing the player to restart the current level depth using the exact same world layout generated by that level's seed, preserving the tactical challenge.

---

## 7. Graphical User Interface & HUD
* **The HUD Layout:** Designed as a clean overlay. A continuous, full-width health bar spans horizontally across the absolute bottom edge of the browser viewport.
* **Level Transitions:** Upon initializing a new level or restarting after a failure, the level name (e.g., `"Level 1"`, `"Level 2"`) is displayed prominently across the center of the screen as a clean textual splash sequence before fading out to reveal the gameplay scene.
* **Enemy Diagnostics:** To maintain a clean visual aesthetic, pristine unlit 3D floating health rectangles render above individual enemies *only* after they have taken damage from player hitscan attacks.

---

## 8. Development Phases & Execution Strategy

### Phase 1: Core Math & Level Generator Proof of Concept
* Implement the random seed generator utilizing standard integer inputs.
* Generate randomized 2D polygons (rectangles, stars, crescents) on a flat plane.
* Build the MST and corridor intersection layouts.
* Validate the layout structure utilizing a simple 2D debug drawing canvas.

### Phase 2: 3D Triangulation & Web Rendering Layout
* Connect the generated shapes to the `EarClippingTriangulator`.
* Extrude floor meshes and build the 10-unit high boundary quad walls via `ModelBuilder`.
* Setup the `PerspectiveCamera` with basic mouse/keyboard input handlers for classic FPS movement controls.
* Configure the unlit flat color material array shader properties.

### Phase 3: Physics, Boundaries, & Collision Testing
* Write the 2D circle-to-line-segment wall intersection check routines.
* Implement hitscan ray casting against moving enemy bounding circles.
* Establish standard push-back vectors to ensure the camera cannot clip through walls.

### Phase 4: Enemy AI Mechanics & Weapon Loops
* Code the State Machine for the Cube, Pyramid, and Sphere archetypes.
* Integrate the visual flash routine and floating 3D health meters for damaged targets.
* Code the room graph walk/flood-fill logic to distribute colored keys and doors safely.
* Setup weapon pedestal upgrade items inside secret reward zones.

### Phase 5: HUD Overlay, LocalStorage, & GWT Web Target Verification
* Create the full-width bottom health bar and level splash screen text.
* Integrate `Gdx.app.getPreferences` save loops to preserve progression details.
* Run experimental GWT cross-compilations to optimize rendering performance, fix memory allocation limits, and verify fluid 60FPS browser execution.