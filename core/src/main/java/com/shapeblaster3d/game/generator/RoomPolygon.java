package com.shapeblaster3d.game.generator;

public class RoomPolygon {

    public final int id;
    public final float[] verts; // alternating x,y pairs, CCW winding
    public final float cx, cy;  // centroid
    public boolean isSecretRoom;

    public RoomPolygon(int id, float[] verts) {
        this.id = id;
        this.verts = verts;
        float[] c = computeCentroid(verts);
        this.cx = c[0];
        this.cy = c[1];
    }

    private static float[] computeCentroid(float[] v) {
        float area = 0, cx = 0, cy = 0;
        int n = v.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float cross = v[i*2] * v[j*2+1] - v[j*2] * v[i*2+1];
            area += cross;
            cx += (v[i*2] + v[j*2]) * cross;
            cy += (v[i*2+1] + v[j*2+1]) * cross;
        }
        area *= 0.5f;
        if (Math.abs(area) < 1e-6f) {
            float sx = 0, sy = 0;
            for (int i = 0; i < v.length; i += 2) { sx += v[i]; sy += v[i+1]; }
            return new float[]{sx / n, sy / n};
        }
        return new float[]{cx / (6 * area), cy / (6 * area)};
    }

    public float boundingRadius() {
        float maxDist = 0;
        for (int i = 0; i < verts.length; i += 2) {
            float dx = verts[i] - cx;
            float dy = verts[i+1] - cy;
            float d = dx*dx + dy*dy;
            if (d > maxDist) maxDist = d;
        }
        return (float) Math.sqrt(maxDist);
    }

    /** Axis-aligned rectangle. cx/cy = center; halfW/halfH = half-extents. CCW winding. */
    public static RoomPolygon generateRect(int id, float cx, float cy, float halfW, float halfH) {
        float[] v = {
            cx - halfW, cy - halfH,
            cx + halfW, cy - halfH,
            cx + halfW, cy + halfH,
            cx - halfW, cy + halfH
        };
        return new RoomPolygon(id, v);
    }
}
