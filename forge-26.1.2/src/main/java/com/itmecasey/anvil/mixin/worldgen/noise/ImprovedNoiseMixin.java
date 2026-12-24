package com.itmecasey.anvil.mixin.worldgen.noise;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ImprovedNoise.class)
public abstract class ImprovedNoiseMixin {
    /** The 16 gradients in one array, four numbers apart. */
    @Unique private static final double[] ANVIL$GRADIENTS = {
            1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0, 0, 1, 0, 1, 0, -1, 0, 1, 0, 1, 0, -1, 0, -1, 0, -1, 0,
            0, 1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0, 1, 1, 0, 0, 0, -1, 1, 0, -1, 1, 0, 0, 0, -1, -1, 0};
    @Shadow @Final private byte[] p;

    @Unique
    private static double anvil$dot(int hash, double x, double y, double z) {
        int at = (hash & 15) << 2;
        return ANVIL$GRADIENTS[at] * x + ANVIL$GRADIENTS[at + 1] * y + ANVIL$GRADIENTS[at + 2] * z;
    }

    /**
     * @author ItMeCasey
     * @reason The same sums, without an array per gradient
     */
    @Overwrite
    private double sampleAndLerp(int x, int y, int z, double xr, double yr, double zr, double yrOriginal) {
        byte[] p = this.p;
        int x0 = p[x & 255] + y;
        int x1 = p[x + 1 & 255] + y;
        int xy00 = p[x0 & 255] + z;
        int xy01 = p[x0 + 1 & 255] + z;
        int xy10 = p[x1 & 255] + z;
        int xy11 = p[x1 + 1 & 255] + z;
        double d000 = anvil$dot(p[xy00 & 255], xr, yr, zr);
        double d100 = anvil$dot(p[xy10 & 255], xr - 1.0, yr, zr);
        double d010 = anvil$dot(p[xy01 & 255], xr, yr - 1.0, zr);
        double d110 = anvil$dot(p[xy11 & 255], xr - 1.0, yr - 1.0, zr);
        double d001 = anvil$dot(p[xy00 + 1 & 255], xr, yr, zr - 1.0);
        double d101 = anvil$dot(p[xy10 + 1 & 255], xr - 1.0, yr, zr - 1.0);
        double d011 = anvil$dot(p[xy01 + 1 & 255], xr, yr - 1.0, zr - 1.0);
        double d111 = anvil$dot(p[xy11 + 1 & 255], xr - 1.0, yr - 1.0, zr - 1.0);
        return Mth.lerp3(Mth.smoothstep(xr), Mth.smoothstep(yrOriginal), Mth.smoothstep(zr), d000, d100, d010, d110, d001, d101, d011, d111);
    }
}
