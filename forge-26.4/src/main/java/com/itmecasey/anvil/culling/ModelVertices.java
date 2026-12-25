package com.itmecasey.anvil.culling;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;

/** The box of a mob model with every corner once: its up to 24 vertices use only 8 places. */
public final class ModelVertices {
    public static final int MOST_PLACES = 120;

    /** A cube of a model. */
    public interface Box {
        /** False: draw it the game's way. */
        boolean anvil$write(PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color);
    }

    /** x, y, z of each place, in blocks. */
    public final float[] places;
    /** For each vertex, in the order of the polygons, which place it uses. */
    public final byte[] place;
    private final ModelPart.Polygon[] polygons;

    /** Null when the shape is not made of quads or has more places than a byte can count. */
    public static ModelVertices of(ModelPart.Polygon[] polygons) {
        float[] places = new float[polygons.length * 12];
        byte[] place = new byte[polygons.length * 4];
        int count = 0;
        if (polygons.length * 4 > MOST_PLACES) {
            return new ModelVertices(null, null, polygons);
        }
        for (int i = 0; i < polygons.length; i++) {
            if (polygons[i] == null || polygons[i].vertices().length != 4) {
                return new ModelVertices(null, null, polygons);
            }
            for (int j = 0; j < 4; j++) {
                ModelPart.Vertex vertex = polygons[i].vertices()[j];
                int at = 0;
                while (at < count && !(same(places[at * 3], vertex.worldX()) && same(places[at * 3 + 1], vertex.worldY()) && same(places[at * 3 + 2], vertex.worldZ()))) {
                    at++;
                }
                if (at == count) {
                    places[at * 3] = vertex.worldX();
                    places[at * 3 + 1] = vertex.worldY();
                    places[at * 3 + 2] = vertex.worldZ();
                    count++;
                }
                place[i * 4 + j] = (byte) at;
            }
        }
        return new ModelVertices(java.util.Arrays.copyOf(places, count * 3), place, polygons);
    }

    private ModelVertices(float[] places, byte[] place, ModelPart.Polygon[] polygons) {
        this.places = places;
        this.place = place;
        this.polygons = polygons.clone();
    }

    private static boolean same(float a, float b) {
        return Float.floatToRawIntBits(a) == Float.floatToRawIntBits(b);
    }

    /** False once a mod has put other polygons in the cube. */
    public boolean fits(ModelPart.Polygon[] now) {
        ModelPart.Polygon[] then = this.polygons;
        if (now.length != then.length) {
            return false;
        }
        for (int i = 0; i < now.length; i++) {
            if (now[i] != then[i]) {
                return false;
            }
        }
        return true;
    }
}
