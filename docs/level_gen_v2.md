# Level Generation V2 — Planning Document

## Decisions Locked In
- All rooms: axis-aligned rectangles only
- All corridors: cardinal directions (N/S/E/W) only, 8 units wide
- Room sizes scale with level depth, capped at 200–600 units
- Secret room: always 80×80, generated as a post-process
- Seed: `levelNumber` used directly as RNG seed (Level 1 always identical)
- Enemy placement improvement deferred to a separate task

---

## Data Structures

```
Room {
    int id
    float x, y          // bottom-left corner (world space)
    float w, h           // width and height
    bool isSecretRoom
    Set<Direction> blockedWalls  // walls marked non-expandable after failed placement
}

Corridor {
    int id
    int roomA, roomB
    Direction direction  // which way it travels (N/S/E/W)
    float x, y           // bottom-left of the corridor rectangle
    float w, h           // always 8 wide in one axis
    int keyColorId       // -1 unless this is the secret corridor
}

Direction = { NORTH, SOUTH, EAST, WEST }
```

---

## Complete Generation Algorithm

### Step 1 — Seed
```
Random rand = new Random(levelNumber)
```

### Step 2 — First Room
- Width  = random(roomMinSize(level), roomMaxSize(level))
- Height = random(roomMinSize(level), roomMaxSize(level))
- Placed at world origin (0, 0) — or centered at (0,0), doesn't matter as long as it's consistent
- Added to `rooms` list
- Designated as `spawnRoom`

**Room size scaling:**
```
roomMinSize(level) = clamp(100 + level * 5,  100, 200)
roomMaxSize(level) = clamp(200 + level * 20, 200, 600)
```

### Step 3 — Expansion Loop
Maintain a queue of rooms to expand from. Start with `[spawnRoom]`.

```
while rooms.size() < MAX_ROOMS (10):
    room = dequeue next room to expand
    if no rooms left to expand: break

    wallsToTry = pick 1–4 walls at random, excluding blockedWalls
    if room == spawnRoom: ensure at least 1 wall is picked

    for each wall in wallsToTry:
        attempt to grow a corridor + room from this wall (see Step 4)
        if total rooms >= MAX_ROOMS: stop expanding entirely
    
    // Queue newly created rooms for expansion
    enqueue all rooms created this iteration
```

### Step 4 — Corridor + Room Placement Attempt (for one wall)

**4a. Choose corridor opening position**
- The selected wall has a length (either room.w or room.h).
- The corridor opening is 8 units wide. It must be at least 10 units from both ends of the wall.
- Valid range for the opening's left/bottom edge along the wall: `[10, wallLength - 8 - 10]`
- If `wallLength < 28` (10 + 8 + 10), mark wall as blocked and skip.
- Pick `openingOffset = random(10, wallLength - 18)` — the offset from the wall's start corner.

**4b. Place corridor rectangle**
Given the room's geometry and which wall was selected:

```
NORTH wall (y = room.y + room.h):
    corridorX = room.x + openingOffset
    corridorY = room.y + room.h
    corridorW = 8
    corridorH = random(10, 20)

SOUTH wall (y = room.y):
    corridorX = room.x + openingOffset
    corridorY = room.y - corridorH
    corridorW = 8
    corridorH = random(10, 20)

EAST wall (x = room.x + room.w):
    corridorX = room.x + room.w
    corridorY = room.y + openingOffset
    corridorW = random(10, 20)
    corridorH = 8

WEST wall (x = room.x):
    corridorX = room.x - corridorW
    corridorY = room.y + openingOffset
    corridorW = random(10, 20)
    corridorH = 8
```

The corridor's far end defines the attachment point for the new room.

**4c. Find blank space for the new room**

From the far end of the corridor, probe outward in the corridor direction and perpendicular to it to find how much unoccupied space exists.

```
Probe origin = far end of corridor rectangle (the face that will attach to the new room)
Probe direction = corridor travel direction

// Perpendicular sweep: how wide can the new room be?
Sweep left and right from the corridor centerline perpendicular to travel direction.
For each side, cast a ray and find the nearest existing room or corridor boundary.
availableWidth = distLeft + distRight  (minimum of both measured to nearest obstacle)
  → use a conservative step (e.g., check bounding boxes of all existing rooms/corridors)

// Forward depth: how deep can the new room be?
From the attachment face, cast a ray forward in the travel direction.
Find the nearest existing room or corridor boundary in that direction.
availableDepth = distance to nearest obstacle (or a large cap like 800 if nothing found)
```

If `availableWidth < 100` OR `availableDepth < 100`:
- Mark this wall as blocked on the parent room.
- Cancel this corridor (do not add it, do not add a room).
- Continue to the next wall.

**4d. Size and position the new room**

```
newRoomW = random(100, min(roomMaxSize(level), availableWidth  - 4))  // 4 units padding
newRoomH = random(100, min(roomMaxSize(level), availableDepth  - 4))

// The corridor attaches to one face of the new room.
// Perpendicular offset: the new room can be slid left/right (or up/down) so the
// corridor opening lands anywhere along the room's wall, with 10-unit margins.

// The corridor opening center (perpendicular axis):
corridorCenter = corridor left/bottom edge + 4  (the midpoint of the 8-wide corridor)

// Valid range for the new room's position on the perpendicular axis:
//   corridor center must fall within [newRoom.perpStart + 10, newRoom.perpStart + newRoomPerp - 10]
// So: newRoom.perpStart = random(corridorCenter - newRoomPerp + 10, corridorCenter - 10)
//   clamped so the room also fits within the availableWidth sweep bounds.

Place the new room flush against the far end of the corridor on the travel axis.
```

**4e. Overlap check**
After computing the new room's exact bounds, check it (with 2-unit padding) against ALL existing rooms AND all existing corridors. If any overlap is detected, mark this wall as blocked and cancel corridor + room (do not add them).

**4f. Commit**
If no overlap:
- Add corridor to `corridors` list.
- Add new room to `rooms` list.
- Enqueue new room for expansion.

---

### Step 5 — Minimum Room Guarantee
After the expansion loop, if `rooms.size() < 3`:
- Find any room with `blockedWalls.size() < 4` (has at least one un-tried wall).
- Clear one blocked wall at random on that room and retry Step 4 from it once.
- Repeat until `rooms.size() >= 3` or no more expandable walls remain anywhere.

---

### Step 6 — Secret Room (Post-Process)
1. Find the room farthest from `spawnRoom` (by distance between centroids).
2. On that room, find the wall that is farthest from the spawn room centroid and is not already used by a corridor.
3. Build a short corridor (10–12 units) outward from that wall at a random position (with 10-unit margins, same as Step 4a).
4. Place an 80×80 room at the far end (no blank-space check needed — just verify no overlap; if overlap, try the next farthest available wall on any room).
5. Assign a random key color (0–4) to this corridor's door.
6. The secret room contains: one weapon upgrade pedestal at its center, and the level exit trigger.
7. Assign one reachable enemy (via flood-fill from spawn, treating the locked secret corridor as impassable) to carry the matching key.

---

### Step 7 — Wall Segment Extraction (for rendering & collision)
For each room:
- Generate 4 wall segments (the 4 sides of the rectangle).
- For each corridor opening on that room, split the corresponding wall segment into up to 2 pieces with a precise 8-unit gap at the opening position.

For each corridor:
- Generate 2 wall segments: the two long sides parallel to the corridor direction.
- The short end-caps are NOT wall segments (rooms seal those ends).

---

### Step 8 — Spawn & Enemy Placement
- Player spawns at the center of `spawnRoom`.
- Enemy placement is deferred to a separate improvement task; for now, use the existing logic (random scatter near room centroid).

---

## Remaining Open Questions

**RQ1 — Corridor overlap check**
When checking if a new room (Step 4e) overlaps existing geometry, should corridor rectangles also be treated as occupied space? Intuition says yes — you don't want a new room to partially swallow an existing corridor.

**RQ2 — Room queue order**
Should rooms be expanded breadth-first (all rooms at depth N before depth N+1), depth-first (one branch grows to its max before backtracking), or random order? BFS naturally produces compact maps; DFS produces long branching chains.

**RQ3 — Wall-opening width**
The door/corridor opening in the room wall is exactly 8 units (matching corridor width). Should the visual rendering opening be slightly wider (e.g., 10 units) to feel less tight, or exact?
