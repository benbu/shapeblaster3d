package com.shapeblaster3d.game.generator;

import com.shapeblaster3d.game.generator.EnemySpawnData.EnemyTypeId;
import com.shapeblaster3d.game.generator.ItemSpawnData.ItemType;

import java.util.*;

public class LevelGenerator {

    private static final int   MAX_ROOMS        = 10;
    private static final int   MIN_ROOMS        = 3;
    private static final float CORR_WIDTH       = 8f;
    private static final float CORR_HALF        = 4f;
    private static final float CORR_LEN_MIN     = 10f;
    private static final float CORR_LEN_MAX     = 20f;
    private static final float MIN_DIM          = 100f;
    private static final float OPENING_MARGIN   = 10f;   // min gap between corridor edge and room corner
    private static final float OVERLAP_PAD      = 2f;
    private static final float SPACE_CAP        = 800f;
    private static final float SECRET_HALF      = 40f;   // 80×80 secret room
    private static final float SECRET_CORR_MIN  = 10f;
    private static final float SECRET_CORR_MAX  = 12f;

    private static final int NORTH = 0, SOUTH = 1, EAST = 2, WEST = 3;

    // Mutable per-generate state
    private final Map<Integer, Set<Integer>> blockedWalls = new HashMap<>();
    private int nextId;

    public LevelData generate(int levelNumber) {
        Random rand = new Random(levelNumber);
        LevelData data = new LevelData();
        data.levelNumber = levelNumber;
        blockedWalls.clear();
        nextId = 0;

        // Step 1 — seed done above
        // Step 2 — first room at origin
        float w0 = randRange(rand, roomMin(levelNumber), roomMax(levelNumber));
        float h0 = randRange(rand, roomMin(levelNumber), roomMax(levelNumber));
        RoomPolygon spawnRoom = makeRect(-w0 / 2, -h0 / 2, w0, h0);
        data.rooms.add(spawnRoom);
        blockedWalls.put(spawnRoom.id, new HashSet<>());

        // Step 3 — BFS expansion
        Queue<RoomPolygon> queue = new LinkedList<>();
        queue.add(spawnRoom);

        while (!queue.isEmpty() && data.rooms.size() < MAX_ROOMS) {
            RoomPolygon room = queue.poll();
            Set<Integer> blocked = blockedWalls.computeIfAbsent(room.id, k -> new HashSet<>());

            // Shuffle directions and pick 1–4 to attempt
            List<Integer> dirs = new ArrayList<>(Arrays.asList(NORTH, SOUTH, EAST, WEST));
            Collections.shuffle(dirs, rand);
            dirs.removeAll(blocked);
            int numTry = 1 + rand.nextInt(4);

            int tried = 0;
            for (int dir : dirs) {
                if (tried >= numTry || data.rooms.size() >= MAX_ROOMS) break;
                RoomPolygon newRoom = tryExpand(data, room, dir, levelNumber, rand);
                if (newRoom != null) queue.add(newRoom);
                tried++;
            }
        }

        // Step 5 — minimum room guarantee
        if (data.rooms.size() < MIN_ROOMS) {
            outer:
            for (RoomPolygon room : new ArrayList<>(data.rooms)) {
                for (int dir = 0; dir < 4; dir++) {
                    if (data.rooms.size() >= MIN_ROOMS) break outer;
                    Set<Integer> bl = blockedWalls.computeIfAbsent(room.id, k -> new HashSet<>());
                    if (!bl.contains(dir)) {
                        tryExpand(data, room, dir, levelNumber, rand);
                    }
                }
            }
        }

        // Step 7 — wall segments
        buildWallSegments(data);

        // Step 6 — secret room (appends to wall segments)
        placeSecretRoom(data, rand, spawnRoom.id);

        // Steps 8+ — entities and spawn
        placeEnemies(data, rand, levelNumber, spawnRoom.cx, spawnRoom.cy);
        assignKey(data, rand, spawnRoom.id);
        placeItems(data);
        data.spawnX = spawnRoom.cx;
        data.spawnY = spawnRoom.cy;

        return data;
    }

    // ---- Room size scaling ----

    private float roomMin(int level) { return Math.min(100 + level * 5, 200); }
    private float roomMax(int level) { return Math.min(200 + level * 20, 600); }

    // ---- Core expansion attempt ----

    private RoomPolygon tryExpand(LevelData data, RoomPolygon parent, int dir,
                                   int levelNumber, Random rand) {
        Set<Integer> blocked = blockedWalls.computeIfAbsent(parent.id, k -> new HashSet<>());
        if (blocked.contains(dir)) return null;

        float[] pb = bounds(parent);
        float px = pb[0], py = pb[1], pw = pb[2] - pb[0], ph = pb[3] - pb[1];

        // Wall length on the axis perpendicular to expansion
        float wallLen = (dir == NORTH || dir == SOUTH) ? pw : ph;
        // Corridor opening needs 10 margin on each side: min wall = 10 + 8 + 10 = 28
        if (wallLen < OPENING_MARGIN + CORR_WIDTH + OPENING_MARGIN) {
            blocked.add(dir);
            return null;
        }

        // 4a — opening offset: corridor left/bottom edge along wall
        float openingOff = randRange(rand, OPENING_MARGIN, wallLen - CORR_WIDTH - OPENING_MARGIN);

        // 4b — corridor rectangle and endpoint on parent wall
        float corrLen = randRange(rand, CORR_LEN_MIN, CORR_LEN_MAX);
        float corrX, corrY, corrW, corrH;
        float c1x, c1y; // center of opening on parent wall

        switch (dir) {
            case NORTH: default:
                corrX = px + openingOff; corrY = py + ph;
                corrW = CORR_WIDTH;      corrH = corrLen;
                c1x = corrX + CORR_HALF; c1y = corrY;
                break;
            case SOUTH:
                corrX = px + openingOff; corrY = py - corrLen;
                corrW = CORR_WIDTH;      corrH = corrLen;
                c1x = corrX + CORR_HALF; c1y = py;
                break;
            case EAST:
                corrX = px + pw; corrY = py + openingOff;
                corrW = corrLen; corrH = CORR_WIDTH;
                c1x = corrX;     c1y = corrY + CORR_HALF;
                break;
            case WEST:
                corrX = px - corrLen; corrY = py + openingOff;
                corrW = corrLen;      corrH = CORR_WIDTH;
                c1x = px;             c1y = corrY + CORR_HALF;
                break;
        }

        // Attachment point (far face of corridor) and perpendicular center of corridor
        float attachX = (dir == EAST)  ? corrX + corrW : corrX;
        float attachY = (dir == NORTH) ? corrY + corrH : corrY;
        float perpCenter = (dir == NORTH || dir == SOUTH) ? corrX + CORR_HALF : corrY + CORR_HALF;

        // 4c — blank space probe
        // All obstacles except parent room
        List<float[]> obs = gatherObstacles(data, parent.id);

        float availDepth, leftSpace, rightSpace;

        if (dir == NORTH || dir == SOUTH) {
            availDepth = probeForwardY(obs, attachY, dir == NORTH);
            float yMin = (dir == NORTH) ? attachY              : attachY - availDepth;
            float yMax = (dir == NORTH) ? attachY + availDepth : attachY;
            float[] lr = probeLateral(obs, perpCenter, true, yMin, yMax);
            leftSpace = lr[0]; rightSpace = lr[1];
        } else {
            availDepth = probeForwardX(obs, attachX, dir == EAST);
            float xMin = (dir == EAST) ? attachX              : attachX - availDepth;
            float xMax = (dir == EAST) ? attachX + availDepth : attachX;
            float[] lr = probeLateral(obs, perpCenter, false, xMin, xMax);
            leftSpace = lr[0]; rightSpace = lr[1];
        }

        float availWidth = leftSpace + rightSpace;
        if (availWidth < MIN_DIM || availDepth < MIN_DIM) {
            blocked.add(dir);
            return null;
        }

        // 4d — size new room
        float newW, newH;
        if (dir == NORTH || dir == SOUTH) {
            float maxW = Math.min(roomMax(levelNumber), availWidth  - OVERLAP_PAD * 2);
            float maxH = Math.min(roomMax(levelNumber), availDepth  - OVERLAP_PAD * 2);
            if (maxW < MIN_DIM || maxH < MIN_DIM) { blocked.add(dir); return null; }
            newW = randRange(rand, MIN_DIM, maxW);
            newH = randRange(rand, MIN_DIM, maxH);
        } else {
            float maxD = Math.min(roomMax(levelNumber), availDepth  - OVERLAP_PAD * 2);
            float maxP = Math.min(roomMax(levelNumber), availWidth  - OVERLAP_PAD * 2);
            if (maxD < MIN_DIM || maxP < MIN_DIM) { blocked.add(dir); return null; }
            newW = randRange(rand, MIN_DIM, maxD); // X extent = depth
            newH = randRange(rand, MIN_DIM, maxP); // Y extent = perp width
        }

        // Position: corridor perpCenter must be in [roomPerpStart+10, roomPerpStart+roomPerpLen-10]
        float newRoomX, newRoomY;
        float c2x, c2y;

        if (dir == NORTH || dir == SOUTH) {
            // perpCenter is on the X axis; slide room left/right
            float lBound = (perpCenter - leftSpace)  + OVERLAP_PAD;
            float rBound = (perpCenter + rightSpace) - OVERLAP_PAD;
            float xMin = Math.max(perpCenter - newW + OPENING_MARGIN, lBound);
            float xMax = Math.min(perpCenter - OPENING_MARGIN, rBound - newW);
            if (xMin > xMax) { blocked.add(dir); return null; }
            newRoomX = randRange(rand, xMin, xMax);
            newRoomY = (dir == NORTH) ? attachY : attachY - newH;
            c2x = perpCenter;
            c2y = (dir == NORTH) ? newRoomY : newRoomY + newH;
        } else {
            // perpCenter is on the Y axis; slide room up/down
            float bBound = (perpCenter - leftSpace)  + OVERLAP_PAD;
            float tBound = (perpCenter + rightSpace) - OVERLAP_PAD;
            float yMin = Math.max(perpCenter - newH + OPENING_MARGIN, bBound);
            float yMax = Math.min(perpCenter - OPENING_MARGIN, tBound - newH);
            if (yMin > yMax) { blocked.add(dir); return null; }
            newRoomX = (dir == EAST) ? attachX : attachX - newW;
            newRoomY = randRange(rand, yMin, yMax);
            c2x = (dir == EAST) ? newRoomX : newRoomX + newW;
            c2y = perpCenter;
        }

        // 4e — overlap check (new room + corridor vs all existing, with padding)
        if (roomOverlapsAny(newRoomX, newRoomY, newW, newH, data)) {
            blocked.add(dir);
            return null;
        }
        if (corridorOverlapsRooms(corrX, corrY, corrW, corrH, data, parent.id)) {
            blocked.add(dir);
            return null;
        }

        // 4f — commit
        RoomPolygon newRoom = makeRect(newRoomX, newRoomY, newW, newH);
        blockedWalls.put(newRoom.id, new HashSet<>());
        data.rooms.add(newRoom);
        data.corridors.add(new CorridorSpec(data.corridors.size(),
            parent.id, newRoom.id, c1x, c1y, c2x, c2y, CORR_HALF));
        return newRoom;
    }

    // ---- Blank-space probes ----

    private List<float[]> gatherObstacles(LevelData data, int excludeRoomId) {
        List<float[]> obs = new ArrayList<>();
        for (RoomPolygon r : data.rooms) {
            if (r.id != excludeRoomId) obs.add(bounds(r));
        }
        for (CorridorSpec c : data.corridors) obs.add(corridorBounds(c));
        return obs;
    }

    private float probeForwardY(List<float[]> obs, float attachY, boolean north) {
        float depth = SPACE_CAP;
        for (float[] b : obs) {
            if (north) {
                if (b[1] >= attachY) depth = Math.min(depth, b[1] - attachY);
            } else {
                if (b[3] <= attachY) depth = Math.min(depth, attachY - b[3]);
            }
        }
        return depth;
    }

    private float probeForwardX(List<float[]> obs, float attachX, boolean east) {
        float depth = SPACE_CAP;
        for (float[] b : obs) {
            if (east) {
                if (b[0] >= attachX) depth = Math.min(depth, b[0] - attachX);
            } else {
                if (b[2] <= attachX) depth = Math.min(depth, attachX - b[2]);
            }
        }
        return depth;
    }

    /** How far left and right of perpCenter within the forward range [fwdMin,fwdMax]. isY=true means perp axis is X. */
    private float[] probeLateral(List<float[]> obs, float perpCenter, boolean isY,
                                  float fwdMin, float fwdMax) {
        float leftBound  = perpCenter - SPACE_CAP;
        float rightBound = perpCenter + SPACE_CAP;
        for (float[] b : obs) {
            // fwd range check
            float bFwdMin = isY ? b[1] : b[0];
            float bFwdMax = isY ? b[3] : b[2];
            if (bFwdMax <= fwdMin || bFwdMin >= fwdMax) continue;
            // perp range
            float bPerpMin = isY ? b[0] : b[1];
            float bPerpMax = isY ? b[2] : b[3];
            if (bPerpMax <= perpCenter) leftBound  = Math.max(leftBound,  bPerpMax);
            if (bPerpMin >= perpCenter) rightBound = Math.min(rightBound, bPerpMin);
        }
        return new float[]{perpCenter - leftBound, rightBound - perpCenter};
    }

    // ---- Overlap helpers ----

    private boolean roomOverlapsAny(float nx, float ny, float nw, float nh, LevelData data) {
        float p = OVERLAP_PAD;
        float x1 = nx - p, y1 = ny - p, x2 = nx + nw + p, y2 = ny + nh + p;
        for (RoomPolygon r : data.rooms) {
            float[] b = bounds(r);
            if (aabbOverlap(x1, y1, x2, y2, b[0], b[1], b[2], b[3])) return true;
        }
        for (CorridorSpec c : data.corridors) {
            float[] b = corridorBounds(c);
            if (aabbOverlap(x1, y1, x2, y2, b[0], b[1], b[2], b[3])) return true;
        }
        return false;
    }

    private boolean corridorOverlapsRooms(float cx, float cy, float cw, float ch,
                                           LevelData data, int excludeId) {
        for (RoomPolygon r : data.rooms) {
            if (r.id == excludeId) continue;
            float[] b = bounds(r);
            if (aabbOverlap(cx, cy, cx + cw, cy + ch, b[0], b[1], b[2], b[3])) return true;
        }
        return false;
    }

    private boolean aabbOverlap(float ax1, float ay1, float ax2, float ay2,
                                 float bx1, float by1, float bx2, float by2) {
        return ax1 < bx2 && ax2 > bx1 && ay1 < by2 && ay2 > by1;
    }

    // ---- Geometry helpers ----

    private RoomPolygon makeRect(float x, float y, float w, float h) {
        return RoomPolygon.generateRect(nextId++, x + w / 2, y + h / 2, w / 2, h / 2);
    }

    private float[] bounds(RoomPolygon r) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < r.verts.length; i += 2) {
            if (r.verts[i]   < minX) minX = r.verts[i];
            if (r.verts[i]   > maxX) maxX = r.verts[i];
            if (r.verts[i+1] < minY) minY = r.verts[i+1];
            if (r.verts[i+1] > maxY) maxY = r.verts[i+1];
        }
        return new float[]{minX, minY, maxX, maxY};
    }

    private float[] corridorBounds(CorridorSpec c) {
        float[] k = c.cornerVerts();
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < k.length; i += 2) {
            if (k[i]   < minX) minX = k[i];
            if (k[i]   > maxX) maxX = k[i];
            if (k[i+1] < minY) minY = k[i+1];
            if (k[i+1] > maxY) maxY = k[i+1];
        }
        return new float[]{minX, minY, maxX, maxY};
    }

    private float randRange(Random rand, float min, float max) {
        if (max <= min) return min;
        return min + rand.nextFloat() * (max - min);
    }

    // ---- Wall Segment Extraction ----

    private void buildWallSegments(LevelData data) {
        data.allWallSegments.clear();
        for (RoomPolygon room : data.rooms) {
            float[] v = room.verts;
            int n = v.length / 2;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                addSegmentWithOpening(data, v[i*2], v[i*2+1], v[j*2], v[j*2+1],
                    room.id, data.corridors);
            }
        }
        for (CorridorSpec c : data.corridors) {
            float[] k = c.cornerVerts();
            data.allWallSegments.add(new float[]{k[0], k[1], k[6], k[7]});
            data.allWallSegments.add(new float[]{k[2], k[3], k[4], k[5]});
        }
    }

    private void addSegmentWithOpening(LevelData data, float sx1, float sy1, float sx2, float sy2,
                                        int roomId, List<CorridorSpec> corridors) {
        float segLen = MathUtils2D.dist(sx1, sy1, sx2, sy2);
        if (segLen < 0.01f) return;

        List<float[]> notches = new ArrayList<>();
        for (CorridorSpec c : corridors) {
            float px, py;
            if      (c.roomA == roomId) { px = c.x1; py = c.y1; }
            else if (c.roomB == roomId) { px = c.x2; py = c.y2; }
            else continue;

            float dist = MathUtils2D.distPointToSegment(px, py, sx1, sy1, sx2, sy2);
            if (dist > 1.5f) continue;

            float[] cp = MathUtils2D.closestPointOnSegment(px, py, sx1, sy1, sx2, sy2);
            float tFoot = MathUtils2D.dist(sx1, sy1, cp[0], cp[1]) / segLen;
            float tHW   = c.halfWidth / segLen;
            notches.add(new float[]{Math.max(0, tFoot - tHW), Math.min(1, tFoot + tHW)});
        }

        if (notches.isEmpty()) {
            data.allWallSegments.add(new float[]{sx1, sy1, sx2, sy2});
            return;
        }

        notches.sort((a, b) -> Float.compare(a[0], b[0]));

        float cur = 0f;
        float dx = sx2 - sx1, dy = sy2 - sy1;
        for (float[] notch : notches) {
            if (notch[0] > cur + 0.02f) {
                data.allWallSegments.add(new float[]{
                    sx1 + dx * cur,      sy1 + dy * cur,
                    sx1 + dx * notch[0], sy1 + dy * notch[0]
                });
            }
            cur = notch[1];
        }
        if (cur < 0.98f) {
            data.allWallSegments.add(new float[]{sx1 + dx * cur, sy1 + dy * cur, sx2, sy2});
        }
    }

    // ---- Secret Room ----

    private void placeSecretRoom(LevelData data, Random rand, int spawnRoomId) {
        if (data.rooms.size() < 2) return;

        RoomPolygon spawnRoom = getRoomById(data.rooms, spawnRoomId);
        if (spawnRoom == null) return;

        // Find farthest room from spawn
        RoomPolygon farRoom = null;
        float maxDist = -1;
        for (RoomPolygon r : data.rooms) {
            if (r.id == spawnRoomId) continue;
            float d = MathUtils2D.dist(r.cx, r.cy, spawnRoom.cx, spawnRoom.cy);
            if (d > maxDist) { maxDist = d; farRoom = r; }
        }
        if (farRoom == null) return;

        // Outward direction
        float dx = farRoom.cx - spawnRoom.cx, dy = farRoom.cy - spawnRoom.cy;
        float dlen = (float) Math.sqrt(dx*dx + dy*dy);
        if (dlen < 1e-4f) return;
        float nx = dx / dlen, ny = dy / dlen;

        // Boundary exit point on farRoom
        float[] exit = MathUtils2D.findPolygonBoundaryExit(
            farRoom.cx, farRoom.cy, farRoom.cx + nx * 200, farRoom.cy + ny * 200, farRoom.verts);

        float corrLen = randRange(rand, SECRET_CORR_MIN, SECRET_CORR_MAX);
        float endX = exit[0] + nx * corrLen;
        float endY = exit[1] + ny * corrLen;

        // 80×80 secret room, centered beyond corridor end
        int secretId = nextId++;
        RoomPolygon secret = RoomPolygon.generateRect(secretId,
            endX + nx * (SECRET_HALF + 2), endY + ny * (SECRET_HALF + 2),
            SECRET_HALF, SECRET_HALF);
        secret.isSecretRoom = true;

        for (RoomPolygon r : data.rooms) {
            if (MathUtils2D.polygonsOverlap(secret.verts, r.verts)) return;
        }

        data.rooms.add(secret);

        int corrId = data.corridors.size();
        // Corridor endpoint on new room: approach face center
        float sx2 = secret.cx - nx * SECRET_HALF;
        float sy2 = secret.cy - ny * SECRET_HALF;
        CorridorSpec sc = new CorridorSpec(corrId, farRoom.id, secretId,
            exit[0], exit[1], sx2, sy2, CORR_HALF);
        data.corridors.add(sc);

        // Corridor long-side walls
        float[] k = sc.cornerVerts();
        data.allWallSegments.add(new float[]{k[0], k[1], k[6], k[7]});
        data.allWallSegments.add(new float[]{k[2], k[3], k[4], k[5]});

        // Secret room walls (with opening cut)
        addRoomWalls(data, secret, Collections.singletonList(sc));

        // Also cut opening in the farRoom wall that the corridor attaches to
        // Rebuild farRoom's affected segment (add opening to existing walls)
        // Simpler: re-add farRoom walls for this corridor by checking existing segments
        // Actually addSegmentWithOpening is called during buildWallSegments before this,
        // so the farRoom already has its opening cut if the corridor was in data.corridors.
        // The secret corridor was added AFTER buildWallSegments, so we must patch farRoom now.
        patchRoomWallForCorridor(data, farRoom, sc);

        // Door
        int colorId = rand.nextInt(5);
        data.doors.add(new DoorData(corrId, exit[0] + nx * 2, exit[1] + ny * 2, colorId));

        data.exitX = secret.cx;
        data.exitY = secret.cy;
    }

    private void addRoomWalls(LevelData data, RoomPolygon room, List<CorridorSpec> corridors) {
        float[] v = room.verts;
        int n = v.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            addSegmentWithOpening(data, v[i*2], v[i*2+1], v[j*2], v[j*2+1], room.id, corridors);
        }
    }

    /**
     * After wall segments are built, the secret corridor is added late. We need to
     * remove the un-notched farRoom segment that now needs an opening and replace it
     * with the notched version.
     */
    private void patchRoomWallForCorridor(LevelData data, RoomPolygon room, CorridorSpec c) {
        float px = c.x1, py = c.y1; // corridor endpoint on farRoom
        float[] v = room.verts;
        int n = v.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float sx1 = v[i*2], sy1 = v[i*2+1], sx2 = v[j*2], sy2 = v[j*2+1];
            float dist = MathUtils2D.distPointToSegment(px, py, sx1, sy1, sx2, sy2);
            if (dist > 1.5f) continue;

            // Remove all existing wall-segment entries that lie on this room edge
            float segLen = MathUtils2D.dist(sx1, sy1, sx2, sy2);
            Iterator<float[]> it = data.allWallSegments.iterator();
            while (it.hasNext()) {
                float[] seg = it.next();
                // Check if both endpoints are on this room edge
                if (MathUtils2D.distPointToSegment(seg[0], seg[1], sx1, sy1, sx2, sy2) < 1.0f &&
                    MathUtils2D.distPointToSegment(seg[2], seg[3], sx1, sy1, sx2, sy2) < 1.0f) {
                    it.remove();
                }
            }

            // Re-add with the opening cut
            addSegmentWithOpening(data, sx1, sy1, sx2, sy2, room.id, Collections.singletonList(c));
            break;
        }
    }

    // ---- Enemy Placement ----

    private static final float SPAWN_GRID   = 30f; // approximate spacing between enemies
    private static final float SPAWN_MARGIN = 12f; // minimum distance from room walls
    private static final float SPAWN_JITTER = 10f; // random offset applied per spawn point

    private static final float SPAWN_SAFE_RADIUS = 30f;

    private void placeEnemies(LevelData data, Random rand, int levelNumber, float safeX, float safeY) {
        for (RoomPolygon room : data.rooms) {
            float[] b = bounds(room);
            float minX = b[0] + SPAWN_MARGIN, maxX = b[2] - SPAWN_MARGIN;
            float minY = b[1] + SPAWN_MARGIN, maxY = b[3] - SPAWN_MARGIN;

            if (maxX <= minX || maxY <= minY) continue;

            float habW = (b[2] - b[0]) * 0.5f;
            float habH = (b[3] - b[1]) * 0.5f;
            float habRadius = Math.min(habW, habH) * 0.9f;

            if (room.isSecretRoom) {
                float ex = room.cx, ey = room.cy;
                float d = (float) Math.sqrt((ex-safeX)*(ex-safeX) + (ey-safeY)*(ey-safeY));
                if (d >= SPAWN_SAFE_RADIUS) {
                    data.enemySpawns.add(new EnemySpawnData(ex, ey, pickEnemyType(rand, levelNumber),
                        room.cx, room.cy, habRadius));
                }
                continue;
            }

            for (float gx = minX + SPAWN_GRID * 0.5f; gx <= maxX; gx += SPAWN_GRID) {
                for (float gy = minY + SPAWN_GRID * 0.5f; gy <= maxY; gy += SPAWN_GRID) {
                    float ex = gx + (rand.nextFloat() - 0.5f) * SPAWN_JITTER * 2;
                    float ey = gy + (rand.nextFloat() - 0.5f) * SPAWN_JITTER * 2;
                    ex = Math.max(minX, Math.min(maxX, ex));
                    ey = Math.max(minY, Math.min(maxY, ey));
                    float d = (float) Math.sqrt((ex-safeX)*(ex-safeX) + (ey-safeY)*(ey-safeY));
                    if (d < SPAWN_SAFE_RADIUS) continue;
                    data.enemySpawns.add(new EnemySpawnData(ex, ey, pickEnemyType(rand, levelNumber),
                        room.cx, room.cy, habRadius));
                }
            }
        }
    }

    private EnemyTypeId pickEnemyType(Random rand, int levelNumber) {
        int roll = rand.nextInt(10);
        if      (levelNumber < 3) return roll < 7 ? EnemyTypeId.CUBE : (roll < 9 ? EnemyTypeId.PYRAMID : EnemyTypeId.SPHERE);
        else if (levelNumber < 7) return roll < 4 ? EnemyTypeId.CUBE : (roll < 7 ? EnemyTypeId.PYRAMID : EnemyTypeId.SPHERE);
        else                      return roll < 3 ? EnemyTypeId.CUBE : (roll < 6 ? EnemyTypeId.PYRAMID : EnemyTypeId.SPHERE);
    }

    // ---- Key Assignment ----

    private void assignKey(LevelData data, Random rand, int spawnRoomId) {
        if (data.doors.isEmpty()) return;
        DoorData door = data.doors.get(0);

        Set<Integer> locked = new HashSet<>();
        locked.add(door.corridorId);

        LevelGraph graph = new LevelGraph(data.rooms);
        Set<Integer> reachable = graph.floodFillReachability(spawnRoomId, locked, data.corridors);

        List<EnemySpawnData> candidates = new ArrayList<>();
        for (EnemySpawnData e : data.enemySpawns) {
            for (RoomPolygon room : data.rooms) {
                if (!reachable.contains(room.id) || room.isSecretRoom) continue;
                if (MathUtils2D.dist(e.x, e.y, room.cx, room.cy) < room.boundingRadius() + 2f) {
                    candidates.add(e);
                    break;
                }
            }
        }

        if (candidates.isEmpty()) {
            for (EnemySpawnData e : data.enemySpawns) {
                for (RoomPolygon room : data.rooms) {
                    if (!room.isSecretRoom && MathUtils2D.dist(e.x, e.y, room.cx, room.cy) < room.boundingRadius() + 2f) {
                        candidates.add(e);
                        break;
                    }
                }
            }
        }

        if (!candidates.isEmpty()) {
            candidates.get(rand.nextInt(candidates.size())).keyColorId = door.keyColorId;
        }
    }

    // ---- Item Placement ----

    private void placeItems(LevelData data) {
        for (RoomPolygon room : data.rooms) {
            if (room.isSecretRoom) {
                data.itemSpawns.add(new ItemSpawnData(room.cx, room.cy, ItemType.WEAPON_UPGRADE));
            }
        }
    }

    // ---- Helpers ----

    private RoomPolygon getRoomById(List<RoomPolygon> rooms, int id) {
        for (RoomPolygon r : rooms) if (r.id == id) return r;
        return null;
    }
}
