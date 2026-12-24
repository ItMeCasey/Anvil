package com.itmecasey.anvil.mixin.culling.terrain_light;

import com.itmecasey.anvil.culling.DrawBatching;
import com.itmecasey.anvil.culling.LightMemory;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game remembers the light of the last 100 blocks in a linked hash map; a whole section and its border need 5,832. */
@Mixin(BlockModelLighter.Cache.class)
public abstract class CacheMixin {
    @Shadow private boolean enabled;
    @Shadow @Final @Mutable private LevelRenderer.BrightnessGetter cachedBrightnessGetter;
    @Unique private final LightMemory anvil$memory = new LightMemory();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void anvil$remember(CallbackInfo ci) {
        LevelRenderer.BrightnessGetter small = this.cachedBrightnessGetter;
        LightMemory memory = this.anvil$memory;
        this.cachedBrightnessGetter = (level, pos) -> {
            if (!DrawBatching.terrain) {
                return small.packedBrightness(level, pos);
            }
            long key = pos.asLong();
            int slot = LightMemory.slot(key);
            if (memory.lightKeys[slot] == key) {
                return memory.light[slot];
            }
            int light = LevelRenderer.BrightnessGetter.DEFAULT.packedBrightness(level, pos);
            memory.light[slot] = light;
            memory.lightKeys[slot] = key;
            return light;
        };
    }

    @WrapMethod(method = "getShadeBrightness")
    private float anvil$shade(BlockState state, BlockAndTintGetter level, BlockPos pos, Operation<Float> original) {
        if (!this.enabled || !DrawBatching.terrain) {
            return original.call(state, level, pos);
        }
        LightMemory memory = this.anvil$memory;
        long key = pos.asLong();
        int slot = LightMemory.slot(key);
        if (memory.shadeKeys[slot] != key) {
            memory.shade[slot] = state.getShadeBrightness(level, pos);
            memory.shadeKeys[slot] = key;
        }
        return memory.shade[slot];
    }

    @Inject(method = "disable", at = @At("TAIL"))
    private void anvil$forget(CallbackInfo ci) {
        this.anvil$memory.clear();
    }
}
