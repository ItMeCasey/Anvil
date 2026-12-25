package com.itmecasey.anvil.mixin.worldgen.surface_rules;

import com.itmecasey.anvil.worldgen.SurfacePlan;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$Context")
public abstract class ContextMixin implements SurfacePlan.Context {
    @Shadow @Final private RandomState randomState;
    @Shadow @Final private WorldGenerationContext context;
    @Shadow @Final private @Nullable Set<Holder<Biome>> possibleBiomes;
    @Shadow private int surfaceDepth;

    @Shadow
    protected abstract void updateXZ(int blockX, int blockZ);

    @Shadow
    protected abstract void updateY(int stoneDepthAbove, int stoneDepthBelow, int waterHeight, int blockY);

    @Shadow
    protected abstract double getSurfaceSecondary();

    @Shadow
    protected abstract int getMinSurfaceLevel();

    @Shadow
    public abstract int getSeaLevel();

    @Override
    public void anvil$updateXZ(int blockX, int blockZ) {
        this.updateXZ(blockX, blockZ);
    }

    @Override
    public void anvil$updateY(int stoneAbove, int stoneBelow, int waterHeight, int blockY) {
        this.updateY(stoneAbove, stoneBelow, waterHeight, blockY);
    }

    @Override
    public int anvil$surfaceDepth() {
        return this.surfaceDepth;
    }

    @Override
    public double anvil$surfaceSecondary() {
        return this.getSurfaceSecondary();
    }

    @Override
    public int anvil$minSurfaceLevel() {
        return this.getMinSurfaceLevel();
    }

    @Override
    public int anvil$seaLevel() {
        return this.getSeaLevel();
    }

    @Override
    public RandomState anvil$random() {
        return this.randomState;
    }

    @Override
    public @Nullable Set<Holder<Biome>> anvil$possibleBiomes() {
        return this.possibleBiomes;
    }

    @Override
    public WorldGenerationContext anvil$generation() {
        return this.context;
    }
}
