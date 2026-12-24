package com.itmecasey.anvil.mixin.culling.vertex_writing;

import com.itmecasey.anvil.culling.ModelVertices;
import com.itmecasey.anvil.culling.VertexWriter;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ModelPart.Cube.class)
public abstract class CubeMixin implements ModelVertices.Box {
    /** Three numbers for each of at most 120 places. */
    @Unique private static final float[] ANVIL$MOVED = new float[ModelVertices.MOST_PLACES * 3];

    @Shadow @Final public ModelPart.Polygon[] polygons;
    @Unique private @Nullable ModelVertices anvil$corners;

    /** Each corner is moved to its place once, and all vertices go into the buffer with one request for room. */
    @Override
    public boolean anvil$write(PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
        TextureAtlasSprite sprite = null; // Chests and the like: a part of a larger texture.
        if (builder.getClass() == SpriteCoordinateExpander.class) {
            sprite = ((SpriteCoordinateExpanderAccessor) builder).anvil$sprite();
            builder = ((SpriteCoordinateExpanderAccessor) builder).anvil$delegate();
        }
        if (!(builder instanceof VertexWriter writer) || !writer.anvil$takesBoxes()) {
            return false;
        }
        ModelPart.Polygon[] polygons = this.polygons;
        ModelVertices corners = this.anvil$corners;
        if (corners == null || !corners.fits(polygons)) {
            this.anvil$corners = corners = ModelVertices.of(polygons);
        }
        if (corners.places == null || polygons.length == 0) {
            return false;
        }
        Matrix4f matrix = pose.pose();
        Vector3f scratch = new Vector3f();
        float[] places = corners.places;
        float[] moved = RenderSystem.isOnRenderThread() ? ANVIL$MOVED : new float[ANVIL$MOVED.length];
        for (int i = 0; i < places.length; i += 3) {
            matrix.transformPosition(places[i], places[i + 1], places[i + 2], scratch);
            moved[i] = scratch.x;
            moved[i + 1] = scratch.y;
            moved[i + 2] = scratch.z;
        }
        byte[] place = corners.place;
        int abgr = ARGB.toABGR(color);
        int at = writer.anvil$reserve(polygons.length * 4);
        ByteBuffer out = writer.anvil$view();
        for (int i = 0; i < polygons.length; i++) {
            ModelPart.Polygon polygon = polygons[i];
            pose.transformNormal(polygon.normal(), scratch);
            int normal = anvil$byte(scratch.x) | anvil$byte(scratch.y) << 8 | anvil$byte(scratch.z) << 16;
            ModelPart.Vertex[] vertices = polygon.vertices();
            for (int j = 0; j < 4; j++) {
                int from = place[i * 4 + j] * 3;
                ModelPart.Vertex vertex = vertices[j];
                // DefaultVertexFormat.ENTITY; the last byte is padding.
                out.putFloat(at, moved[from]);
                out.putFloat(at + 4, moved[from + 1]);
                out.putFloat(at + 8, moved[from + 2]);
                out.putInt(at + 12, abgr);
                out.putFloat(at + 16, sprite == null ? vertex.u() : sprite.getU(vertex.u()));
                out.putFloat(at + 20, sprite == null ? vertex.v() : sprite.getV(vertex.v()));
                out.putInt(at + 24, overlay);
                out.putInt(at + 28, light);
                out.putInt(at + 32, normal);
                at += 36;
            }
        }
        return true;
    }

    @Unique
    private static int anvil$byte(float value) {
        return (int) (Mth.clamp(value, -1.0F, 1.0F) * 127.0F) & 0xFF;
    }
}
