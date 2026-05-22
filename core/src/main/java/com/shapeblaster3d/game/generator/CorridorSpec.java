package com.shapeblaster3d.game.generator;

public class CorridorSpec {
    public final int roomA, roomB;
    public final float x1, y1; // start point (on boundary of roomA)
    public final float x2, y2; // end point (on boundary of roomB)
    public final float halfWidth;
    public int id;

    public CorridorSpec(int id, int roomA, int roomB, float x1, float y1, float x2, float y2, float halfWidth) {
        this.id = id;
        this.roomA = roomA;
        this.roomB = roomB;
        this.x1 = x1; this.y1 = y1;
        this.x2 = x2; this.y2 = y2;
        this.halfWidth = halfWidth;
    }

    /** Returns the four corner points of the corridor rectangle as {x0,y0, x1,y1, x2,y2, x3,y3} CCW. */
    public float[] cornerVerts() {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx*dx + dy*dy);
        if (len < 1e-6f) return new float[8];
        float nx = -dy / len * halfWidth;
        float ny =  dx / len * halfWidth;
        return new float[]{
            x1 + nx, y1 + ny,
            x1 - nx, y1 - ny,
            x2 - nx, y2 - ny,
            x2 + nx, y2 + ny
        };
    }
}
