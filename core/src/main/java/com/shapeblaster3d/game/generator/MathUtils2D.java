package com.shapeblaster3d.game.generator;

public class MathUtils2D {

    public static float distPointToSegment(float px, float py, float ax, float ay, float bx, float by) {
        float[] cp = closestPointOnSegment(px, py, ax, ay, bx, by);
        float dx = px - cp[0];
        float dy = py - cp[1];
        return (float) Math.sqrt(dx*dx + dy*dy);
    }

    public static float[] closestPointOnSegment(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax;
        float dy = by - ay;
        float lenSq = dx*dx + dy*dy;
        if (lenSq < 1e-10f) return new float[]{ax, ay};
        float t = ((px - ax)*dx + (py - ay)*dy) / lenSq;
        t = Math.max(0, Math.min(1, t));
        return new float[]{ax + t*dx, ay + t*dy};
    }

    public static boolean circleIntersectsSegment(float cx, float cy, float radius, float ax, float ay, float bx, float by) {
        return distPointToSegment(cx, cy, ax, ay, bx, by) < radius;
    }

    /** Returns {dx, dy} to push a circle out of the given segment. Zero vector if no intersection. */
    public static float[] pushBackVector(float cx, float cy, float radius, float ax, float ay, float bx, float by) {
        float[] cp = closestPointOnSegment(cx, cy, ax, ay, bx, by);
        float dx = cx - cp[0];
        float dy = cy - cp[1];
        float dist = (float) Math.sqrt(dx*dx + dy*dy);
        if (dist >= radius || dist < 1e-6f) return new float[]{0, 0};
        float overlap = radius - dist;
        // normalize and scale
        float nx = dx / dist;
        float ny = dy / dist;
        return new float[]{nx * overlap, ny * overlap};
    }

    /**
     * Ray vs circle intersection. Ray starts at (rx,ry) in direction (rdx,rdy).
     * Writes smallest positive t into tOut[0]. Returns false if no hit or t<=0.
     */
    public static boolean rayIntersectsCircle(float rx, float ry, float rdx, float rdy,
                                               float cx, float cy, float radius, float[] tOut) {
        float fx = rx - cx;
        float fy = ry - cy;
        float a = rdx*rdx + rdy*rdy;
        float b = 2 * (fx*rdx + fy*rdy);
        float c = fx*fx + fy*fy - radius*radius;
        float disc = b*b - 4*a*c;
        if (disc < 0) return false;
        float sqrtDisc = (float) Math.sqrt(disc);
        float t1 = (-b - sqrtDisc) / (2*a);
        float t2 = (-b + sqrtDisc) / (2*a);
        float t = (t1 > 1e-4f) ? t1 : (t2 > 1e-4f ? t2 : Float.MAX_VALUE);
        if (t == Float.MAX_VALUE) return false;
        tOut[0] = t;
        return true;
    }

    public static float[] polygonCentroid(float[] v) {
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
        return new float[]{cx / (6*area), cy / (6*area)};
    }

    /**
     * Bounding-circle pre-check then edge-crossing (SAT-lite) overlap test.
     * Works for both convex and simple concave polygons.
     */
    public static boolean polygonsOverlap(float[] a, float[] b) {
        // Bounding-circle pre-check
        float[] ca = polygonCentroid(a);
        float[] cb = polygonCentroid(b);
        float ra = maxRadius(a, ca[0], ca[1]);
        float rb = maxRadius(b, cb[0], cb[1]);
        float dx = ca[0] - cb[0];
        float dy = ca[1] - cb[1];
        if (dx*dx + dy*dy > (ra + rb)*(ra + rb)) return false;

        // SAT edge normals for polygon A
        if (!satOverlap(a, b)) return false;
        if (!satOverlap(b, a)) return false;
        return true;
    }

    private static float maxRadius(float[] v, float cx, float cy) {
        float max = 0;
        for (int i = 0; i < v.length; i += 2) {
            float dx = v[i] - cx, dy = v[i+1] - cy;
            float d = dx*dx + dy*dy;
            if (d > max) max = d;
        }
        return (float) Math.sqrt(max);
    }

    private static boolean satOverlap(float[] proj, float[] other) {
        int n = proj.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float nx = -(proj[j*2+1] - proj[i*2+1]);
            float ny =   proj[j*2]   - proj[i*2];
            float minA = Float.MAX_VALUE, maxA = -Float.MAX_VALUE;
            for (int k = 0; k < proj.length; k += 2) {
                float d = proj[k]*nx + proj[k+1]*ny;
                if (d < minA) minA = d;
                if (d > maxA) maxA = d;
            }
            float minB = Float.MAX_VALUE, maxB = -Float.MAX_VALUE;
            for (int k = 0; k < other.length; k += 2) {
                float d = other[k]*nx + other[k+1]*ny;
                if (d < minB) minB = d;
                if (d > maxB) maxB = d;
            }
            if (maxA < minB || maxB < minA) return false;
        }
        return true;
    }

    public static float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx*dx + dy*dy);
    }

    /**
     * Ray-segment intersection. Returns {ix, iy, t} where t is distance along ray, or null if no hit.
     * u is the parameter along the segment (0-1).
     */
    public static float[] raySegmentIntersect(float rx, float ry, float rdx, float rdy,
                                               float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        float denom = rdx * dy - rdy * dx;
        if (Math.abs(denom) < 1e-8f) return null;
        float t = ((ax - rx) * dy - (ay - ry) * dx) / denom;
        float u = ((ax - rx) * rdy - (ay - ry) * rdx) / denom;
        if (t < 0 || u < 0 || u > 1) return null;
        return new float[]{rx + rdx * t, ry + rdy * t, t};
    }

    /**
     * Finds where the ray from (fromX,fromY) toward (toX,toY) first exits the polygon.
     * Returns the boundary intersection point, or a point 3 units along the ray if no intersection found.
     */
    public static float[] findPolygonBoundaryExit(float fromX, float fromY, float toX, float toY,
                                                   float[] polyVerts) {
        float dx = toX - fromX, dy = toY - fromY;
        float len = (float) Math.sqrt(dx*dx + dy*dy);
        if (len < 1e-4f) return new float[]{fromX, fromY};
        float rdx = dx / len, rdy = dy / len;

        int n = polyVerts.length / 2;
        float minT = Float.MAX_VALUE;
        float[] result = null;

        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float[] hit = raySegmentIntersect(fromX, fromY, rdx, rdy,
                polyVerts[i*2], polyVerts[i*2+1], polyVerts[j*2], polyVerts[j*2+1]);
            if (hit != null && hit[2] > 0.5f && hit[2] < minT) {
                minT = hit[2];
                result = new float[]{hit[0], hit[1]};
            }
        }
        return result != null ? result : new float[]{fromX + rdx * 3f, fromY + rdy * 3f};
    }
}
