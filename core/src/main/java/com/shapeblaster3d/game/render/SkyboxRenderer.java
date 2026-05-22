package com.shapeblaster3d.game.render;

import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

public class SkyboxRenderer {

    private static final float SIZE = 500f;
    private static final float HEIGHT = 200f;

    private final Model model;
    private final ModelInstance instance;
    private final ModelBatch batch;

    public SkyboxRenderer() {
        Color sideColor = new Color(0.08f, 0.06f, 0.12f, 1f);
        Color topColor  = new Color(0.04f, 0.03f, 0.08f, 1f);

        Material sideMat = new Material(ColorAttribute.createDiffuse(sideColor));
        Material topMat  = new Material(ColorAttribute.createDiffuse(topColor));

        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        // Top face (ceiling of sky — normals pointing down/inward)
        MeshPartBuilder mpb = mb.part("top", GL20.GL_TRIANGLES,
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal, topMat);
        mpb.vertex(-SIZE, -SIZE, HEIGHT,  0,0,-1);
        mpb.vertex( SIZE, -SIZE, HEIGHT,  0,0,-1);
        mpb.vertex( SIZE,  SIZE, HEIGHT,  0,0,-1);
        mpb.vertex(-SIZE,  SIZE, HEIGHT,  0,0,-1);
        mpb.index((short)0,(short)2,(short)1);
        mpb.index((short)0,(short)3,(short)2);

        // Bottom (ground plane below Z=0, not normally visible)
        mpb = mb.part("bot", GL20.GL_TRIANGLES,
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal, sideMat);
        mpb.vertex(-SIZE, -SIZE, -5f,  0,0,1);
        mpb.vertex( SIZE, -SIZE, -5f,  0,0,1);
        mpb.vertex( SIZE,  SIZE, -5f,  0,0,1);
        mpb.vertex(-SIZE,  SIZE, -5f,  0,0,1);
        mpb.index((short)0,(short)1,(short)2);
        mpb.index((short)0,(short)2,(short)3);

        // Four side walls (normals pointing inward)
        addSideWall(mb, sideMat, -SIZE,-SIZE, SIZE,-SIZE, HEIGHT);  // front
        addSideWall(mb, sideMat,  SIZE,-SIZE, SIZE, SIZE, HEIGHT);  // right
        addSideWall(mb, sideMat,  SIZE, SIZE,-SIZE, SIZE, HEIGHT);  // back
        addSideWall(mb, sideMat, -SIZE, SIZE,-SIZE,-SIZE, HEIGHT);  // left

        model = mb.end();
        instance = new ModelInstance(model);
        batch = new ModelBatch();
    }

    private void addSideWall(ModelBuilder mb, Material mat,
                              float x1, float y1, float x2, float y2, float h) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx*dx + dy*dy);
        float nx = dy / len, ny = -dx / len; // inward normal

        MeshPartBuilder mpb = mb.part("side", GL20.GL_TRIANGLES,
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal, mat);
        mpb.vertex(x1, y1, 0f, nx, ny, 0);
        mpb.vertex(x2, y2, 0f, nx, ny, 0);
        mpb.vertex(x2, y2, h,  nx, ny, 0);
        mpb.vertex(x1, y1, h,  nx, ny, 0);
        mpb.index((short)0,(short)1,(short)2);
        mpb.index((short)0,(short)2,(short)3);
    }

    public void render(Camera camera) {
        batch.begin(camera);
        batch.render(instance);
        batch.end();
    }

    public void dispose() {
        batch.dispose();
        model.dispose();
    }
}
