package com.shapeblaster3d.game.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.shapeblaster3d.game.entities.EnemyType;

import java.util.ArrayList;
import java.util.List;

public class EnemyModelFactory {

    private final List<Model> ownedModels = new ArrayList<>();

    public ModelInstance createModel(EnemyType type) {
        ModelBuilder mb = new ModelBuilder();
        Material mat = new Material(ColorAttribute.createDiffuse(type.color));
        int usage = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
        Model model;
        switch (type) {
            case CUBE:
                model = mb.createBox(4.2f, 4.2f, 4.2f, mat, usage);
                break;
            case PYRAMID:
                model = mb.createCone(3.6f, 4.8f, 3.6f, 4, mat, usage);
                break;
            case SPHERE:
            default:
                model = mb.createSphere(3.6f, 3.6f, 3.6f, 8, 8, mat, usage);
                break;
        }
        ownedModels.add(model);
        return new ModelInstance(model);
    }

    /** Override a model instance's material color (for flash effect). */
    public static void setColor(ModelInstance inst, Color color) {
        for (Material m : inst.materials) {
            m.set(ColorAttribute.createDiffuse(color));
        }
    }

    public void dispose() {
        for (Model m : ownedModels) m.dispose();
        ownedModels.clear();
    }
}
