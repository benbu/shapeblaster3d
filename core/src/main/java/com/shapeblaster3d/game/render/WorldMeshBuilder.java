package com.shapeblaster3d.game.render;

import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.shapeblaster3d.game.generator.CorridorSpec;
import com.shapeblaster3d.game.generator.LevelData;
import com.shapeblaster3d.game.generator.RoomPolygon;

import java.util.ArrayList;
import java.util.List;

public class WorldMeshBuilder {

    private static final Color WALL_COLOR   = new Color(0.2f, 0.5f, 1.0f, 1f);
    private static final float WALL_HEIGHT  = 10f;
    private static final float TILE_SIZE    = 20f; // world units per UV repeat

    // Ambient + point light parameters
    private static final Color AMBIENT_COLOR = new Color(0.08f, 0.08f, 0.12f, 1f);
    private static final Color LIGHT_COLOR   = new Color(1.0f, 0.88f, 0.72f, 1f);
    private static final float LIGHT_INTENS  = 1200f;

    private final List<Model> ownedModels = new ArrayList<>();
    private final List<ModelInstance> instances = new ArrayList<>();
    private Texture floorTexture;
    private Environment environment;

    public List<ModelInstance> buildWorld(LevelData data) {
        ownedModels.clear();
        instances.clear();

        floorTexture = buildTileTexture();
        buildFloors(data);
        buildWalls(data);

        return instances;
    }

    public Environment buildEnvironment(LevelData data) {
        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, AMBIENT_COLOR));
        for (RoomPolygon room : data.rooms) {
            PointLight light = new PointLight();
            light.set(LIGHT_COLOR, room.cx, room.cy, WALL_HEIGHT, LIGHT_INTENS);
            environment.add(light);
        }
        return environment;
    }

    // ---- Floor Texture ----

    private Texture buildTileTexture() {
        int size = 64;
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean grout = (x % 16 < 2) || (y % 16 < 2);
                if (grout) {
                    pm.drawPixel(x, y, rgba(0.08f, 0.08f, 0.10f, 1f));
                } else {
                    // Subtle checker shade between tiles
                    boolean tileA = ((x / 16) + (y / 16)) % 2 == 0;
                    float base = tileA ? 0.22f : 0.19f;
                    pm.drawPixel(x, y, rgba(base, base, base + 0.02f, 1f));
                }
            }
        }
        Texture tex = new Texture(pm, true);
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private static int rgba(float r, float g, float b, float a) {
        return ((int)(r * 255) << 24) | ((int)(g * 255) << 16) |
               ((int)(b * 255) << 8)  |  (int)(a * 255);
    }

    // ---- Floor Meshes ----

    private void buildFloors(LevelData data) {
        Material floorMat = new Material(TextureAttribute.createDiffuse(floorTexture));

        // All rooms are axis-aligned rectangles — use simple quad, no triangulator needed
        for (RoomPolygon room : data.rooms) {
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int i = 0; i < room.verts.length; i += 2) {
                if (room.verts[i]   < minX) minX = room.verts[i];
                if (room.verts[i]   > maxX) maxX = room.verts[i];
                if (room.verts[i+1] < minY) minY = room.verts[i+1];
                if (room.verts[i+1] > maxY) maxY = room.verts[i+1];
            }
            // BL → BR → TR → TL (CCW from above, face normal +Z visible from player above)
            instances.add(buildFloorQuad(minX, minY, maxX, maxY, floorMat));
        }

        for (CorridorSpec c : data.corridors) {
            float[] k = c.cornerVerts();
            // k order: left-start, right-start, right-end, left-end
            instances.add(buildFloorQuad(k[0], k[1], k[2], k[3], k[4], k[5], k[6], k[7], floorMat));
        }
    }

    /** Axis-aligned floor quad from (minX,minY) to (maxX,maxY). */
    private ModelInstance buildFloorQuad(float minX, float minY, float maxX, float maxY, Material mat) {
        return buildFloorQuad(minX, minY, maxX, minY, maxX, maxY, minX, maxY, mat);
    }

    /** Arbitrary 4-corner floor quad. Corners must be in CCW order. */
    private ModelInstance buildFloorQuad(float x0, float y0, float x1, float y1,
                                          float x2, float y2, float x3, float y3, Material mat) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder mpb = mb.part("floor", GL20.GL_TRIANGLES,
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal |
            VertexAttributes.Usage.TextureCoordinates, mat);

        MeshPartBuilder.VertexInfo vi = new MeshPartBuilder.VertexInfo();
        float[][] pts = {{x0,y0},{x1,y1},{x2,y2},{x3,y3}};
        for (float[] p : pts) {
            vi.set(new Vector3(p[0], p[1], 0f), new Vector3(0, 0, 1),
                   null, new Vector2(p[0] / TILE_SIZE, p[1] / TILE_SIZE));
            mpb.vertex(vi);
        }
        mpb.index((short)0, (short)1, (short)2);
        mpb.index((short)0, (short)2, (short)3);

        Model model = mb.end();
        ownedModels.add(model);
        return new ModelInstance(model);
    }

    // ---- Wall Mesh ----

    private void buildWalls(LevelData data) {
        if (data.allWallSegments.isEmpty()) return;

        // IntAttribute.CullFace = 0 disables backface culling so walls render from both sides
        Material wallMat = new Material(
            ColorAttribute.createDiffuse(WALL_COLOR),
            new IntAttribute(IntAttribute.CullFace, 0));
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder mpb = mb.part("walls", GL20.GL_TRIANGLES,
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal, wallMat);

        short vertBase = 0;
        for (float[] seg : data.allWallSegments) {
            float x1 = seg[0], y1 = seg[1], x2 = seg[2], y2 = seg[3];
            float dx = x2 - x1, dy = y2 - y1;
            float len = (float) Math.sqrt(dx*dx + dy*dy);
            float nx = 0, ny = 0;
            if (len > 1e-4f) { nx = -dy / len; ny = dx / len; }

            mpb.vertex(x1, y1, 0f,          nx, ny, 0);
            mpb.vertex(x2, y2, 0f,          nx, ny, 0);
            mpb.vertex(x2, y2, WALL_HEIGHT, nx, ny, 0);
            mpb.vertex(x1, y1, WALL_HEIGHT, nx, ny, 0);
            mpb.index(vertBase, (short)(vertBase+1), (short)(vertBase+2));
            mpb.index(vertBase, (short)(vertBase+2), (short)(vertBase+3));
            vertBase += 4;
        }

        Model model = mb.end();
        ownedModels.add(model);
        instances.add(new ModelInstance(model));
    }

    public void dispose() {
        for (Model m : ownedModels) m.dispose();
        ownedModels.clear();
        instances.clear();
        if (floorTexture != null) { floorTexture.dispose(); floorTexture = null; }
    }
}
