package com.shapeblaster3d.game.generator;

import java.util.*;

public class LevelGraph {

    private final List<RoomPolygon> rooms;
    private List<int[]> mstEdges; // each int[]{roomA_id, roomB_id}

    public LevelGraph(List<RoomPolygon> rooms) {
        this.rooms = rooms;
    }

    /** Builds the MST using Kruskal's algorithm. Returns list of [idA, idB] edges. */
    public List<int[]> buildMST() {
        int n = rooms.size();
        // Build all edges sorted by distance
        List<float[]> edges = new ArrayList<>(); // {dist, idxA, idxB}
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                RoomPolygon a = rooms.get(i), b = rooms.get(j);
                float dist = MathUtils2D.dist(a.cx, a.cy, b.cx, b.cy);
                edges.add(new float[]{dist, i, j});
            }
        }
        edges.sort((a, b) -> Float.compare(a[0], b[0]));

        // Union-Find
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;

        mstEdges = new ArrayList<>();
        for (float[] e : edges) {
            int a = (int) e[1], b = (int) e[2];
            int ra = find(parent, a), rb = find(parent, b);
            if (ra != rb) {
                parent[ra] = rb;
                mstEdges.add(new int[]{rooms.get(a).id, rooms.get(b).id});
                if (mstEdges.size() == n - 1) break;
            }
        }
        return mstEdges;
    }

    private int find(int[] parent, int x) {
        while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x]; }
        return x;
    }

    /**
     * Builds CorridorSpec objects for each MST edge.
     * Corridor endpoints are placed at the room boundary (where the centroid-to-centroid
     * line exits each room polygon), so corridors connect between walls rather than
     * passing through room interiors.
     */
    public List<CorridorSpec> buildCorridors(List<int[]> edges) {
        return buildCorridors(edges, 4.0f);
    }

    public List<CorridorSpec> buildCorridors(List<int[]> edges, float halfWidth) {
        Map<Integer, RoomPolygon> byId = new HashMap<>();
        for (RoomPolygon r : rooms) byId.put(r.id, r);

        List<CorridorSpec> corridors = new ArrayList<>();
        for (int i = 0; i < edges.size(); i++) {
            int[] e = edges.get(i);
            RoomPolygon a = byId.get(e[0]);
            RoomPolygon b = byId.get(e[1]);

            // Find where the centroid-to-centroid line exits each room's boundary
            float[] ptA = MathUtils2D.findPolygonBoundaryExit(a.cx, a.cy, b.cx, b.cy, a.verts);
            float[] ptB = MathUtils2D.findPolygonBoundaryExit(b.cx, b.cy, a.cx, a.cy, b.verts);

            corridors.add(new CorridorSpec(i, a.id, b.id, ptA[0], ptA[1], ptB[0], ptB[1], halfWidth));
        }
        return corridors;
    }

    /**
     * BFS reachability from spawnRoomId. lockedCorridorIds are treated as impassable.
     * Returns set of reachable room IDs.
     */
    public Set<Integer> floodFillReachability(int spawnRoomId, Set<Integer> lockedCorridorIds,
                                               List<CorridorSpec> corridors) {
        // Build adjacency: roomId -> list of (neighborRoomId, corridorId)
        Map<Integer, List<int[]>> adj = new HashMap<>();
        for (RoomPolygon r : rooms) adj.put(r.id, new ArrayList<>());
        for (CorridorSpec c : corridors) {
            if (lockedCorridorIds.contains(c.id)) continue;
            adj.get(c.roomA).add(new int[]{c.roomB, c.id});
            adj.get(c.roomB).add(new int[]{c.roomA, c.id});
        }

        Set<Integer> visited = new HashSet<>();
        Queue<Integer> queue = new LinkedList<>();
        queue.add(spawnRoomId);
        visited.add(spawnRoomId);
        while (!queue.isEmpty()) {
            int cur = queue.poll();
            List<int[]> neighbors = adj.get(cur);
            if (neighbors == null) continue;
            for (int[] nb : neighbors) {
                if (!visited.contains(nb[0])) {
                    visited.add(nb[0]);
                    queue.add(nb[0]);
                }
            }
        }
        return visited;
    }
}
