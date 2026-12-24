package com.itmecasey.anvil.mixin.worldgen.noise;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PerlinNoise.class)
public abstract class PerlinNoiseMixin {
    @Shadow @Final private ImprovedNoise[] noiseLevels;
    @Shadow @Final private DoubleList amplitudes;
    @Shadow @Final private double lowestFreqValueFactor;
    @Shadow @Final private double lowestFreqInputFactor;
    /** Only the octaves that exist: the noise, and its input factor, amplitude and value factor. */
    @Unique private ImprovedNoise[] anvil$noises;
    @Unique private double[] anvil$factors;

    @Inject(method = "<init>(Lnet/minecraft/util/RandomSource;Lcom/mojang/datafixers/util/Pair;Z)V", at = @At("TAIL"))
    private void anvil$prepare(RandomSource random, Pair<Integer, DoubleList> pair, boolean useNewInitialization, CallbackInfo ci) {
        int count = 0;
        for (ImprovedNoise noise : this.noiseLevels) {
            count += noise == null ? 0 : 1;
        }
        ImprovedNoise[] noises = new ImprovedNoise[count];
        double[] factors = new double[count * 3];
        double factor = this.lowestFreqInputFactor;
        double valueFactor = this.lowestFreqValueFactor;
        int at = 0;
        for (int i = 0; i < this.noiseLevels.length; i++) {
            if (this.noiseLevels[i] != null) {
                noises[at] = this.noiseLevels[i];
                factors[at * 3] = factor;
                factors[at * 3 + 1] = this.amplitudes.getDouble(i);
                factors[at * 3 + 2] = valueFactor;
                at++;
            }
            factor *= 2.0;
            valueFactor /= 2.0;
        }
        this.anvil$noises = noises;
        this.anvil$factors = factors;
    }

    /**
     * @author ItMeCasey
     * @reason Skips octaves that do not exist and reads its numbers from arrays
     */
    @Overwrite
    @Deprecated
    public double getValue(double x, double y, double z, double yScale, double yFudge) {
        ImprovedNoise[] noises = this.anvil$noises;
        double[] factors = this.anvil$factors;
        double value = 0.0;
        for (int i = 0; i < noises.length; i++) {
            double factor = factors[i * 3];
            double noise = noises[i].noise(wrap(x * factor), wrap(y * factor), wrap(z * factor), yScale * factor, yFudge * factor);
            value += factors[i * 3 + 1] * noise * factors[i * 3 + 2];
        }
        return value;
    }

    /**
     * @author ItMeCasey
     * @reason Coordinates this close to zero never wrap
     */
    @Overwrite
    public static double wrap(double x) {
        return x > -1.6E7 && x < 1.6E7 ? x : x - Mth.lfloor(x / 3.3554432E7 + 0.5) * 3.3554432E7;
    }
}
