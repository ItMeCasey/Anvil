package com.itmecasey.anvil.mixin.worldgen.terrain_fill;

import com.itmecasey.anvil.worldgen.CellCursor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseChunk.NoiseInterpolator.class)
public abstract class NoiseInterpolatorMixin {
    @Shadow(aliases = "this$0") @Final private NoiseChunk this$0;
    @Shadow private double noise000;
    @Shadow private double noise001;
    @Shadow private double noise100;
    @Shadow private double noise101;
    @Shadow private double noise010;
    @Shadow private double noise011;
    @Shadow private double noise110;
    @Shadow private double noise111;
    @Shadow private double valueZ0;
    @Shadow private double valueZ1;
    @Unique private int anvil$stepX = -1;

    /** The value for the current block: the game works it out for every interpolator at every block, but few are read. */
    @Redirect(method = "compute", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/world/level/levelgen/NoiseChunk$NoiseInterpolator;value:D"))
    private double anvil$value(NoiseChunk.NoiseInterpolator self) {
        CellCursor cursor = (CellCursor) this.this$0;
        if (this.anvil$stepX != cursor.anvil$stepX()) {
            this.anvil$stepX = cursor.anvil$stepX();
            double x = cursor.anvil$factorX();
            double y = cursor.anvil$factorY();
            this.valueZ0 = Mth.lerp(x, Mth.lerp(y, this.noise000, this.noise010), Mth.lerp(y, this.noise100, this.noise110));
            this.valueZ1 = Mth.lerp(x, Mth.lerp(y, this.noise001, this.noise011), Mth.lerp(y, this.noise101, this.noise111));
        }
        return Mth.lerp(cursor.anvil$factorZ(), this.valueZ0, this.valueZ1);
    }

    /** A whole cell at once: only the last of the seven steps differs from block to block. */
    @Inject(method = "fillArray", at = @At("HEAD"), cancellable = true)
    private void anvil$fillCell(double[] output, DensityFunction.ContextProvider provider, CallbackInfo ci) {
        CellCursor cursor = (CellCursor) this.this$0;
        int width = cursor.anvil$cellWidth();
        int height = cursor.anvil$cellHeight();
        if (!cursor.anvil$fillsCell(provider) || output.length != width * width * height) {
            return;
        }
        for (int x = 0; x < width; x++) {
            double factorX = (double) x / width;
            double low0 = Mth.lerp(factorX, this.noise000, this.noise100);
            double high0 = Mth.lerp(factorX, this.noise010, this.noise110);
            double low1 = Mth.lerp(factorX, this.noise001, this.noise101);
            double high1 = Mth.lerp(factorX, this.noise011, this.noise111);
            for (int y = 0; y < height; y++) {
                double factorY = (double) y / height;
                double near = Mth.lerp(factorY, low0, high0);
                double far = Mth.lerp(factorY, low1, high1);
                int at = ((height - 1 - y) * width + x) * width;
                for (int z = 0; z < width; z++) {
                    output[at + z] = Mth.lerp((double) z / width, near, far);
                }
            }
        }
        cursor.anvil$endCell(output.length);
        ci.cancel();
    }
}
