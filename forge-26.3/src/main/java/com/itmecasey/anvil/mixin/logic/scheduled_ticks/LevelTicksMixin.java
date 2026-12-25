package com.itmecasey.anvil.mixin.logic.scheduled_ticks;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Queue;
import java.util.function.LongPredicate;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block and fluid ticks. Vanilla scans every chunk with a pending tick each game tick; this skips the scan until the first one is due. */
@Mixin(LevelTicks.class)
public abstract class LevelTicksMixin<T> {
    @Shadow @Final private LongPredicate tickCheck;
    @Shadow @Final private Long2ObjectMap<LevelChunkTicks<T>> allContainers;
    @Shadow @Final private Long2LongMap nextTickForContainer;
    @Shadow @Final private Queue<LevelChunkTicks<T>> containersToTick;

    /** Never later than the earliest tick in nextTickForContainer. */
    @Unique private long anvil$firstDue = Long.MAX_VALUE;

    @Inject(method = "addContainer", at = @At("HEAD"))
    private void anvil$added(ChunkPos pos, LevelChunkTicks<T> container, CallbackInfo ci) {
        ScheduledTick<T> next = container.peek();
        if (next != null) {
            this.anvil$firstDue = Math.min(this.anvil$firstDue, next.triggerTick());
        }
    }

    @Inject(method = "updateContainerScheduling", at = @At("HEAD"))
    private void anvil$scheduled(ScheduledTick<T> next, CallbackInfo ci) {
        this.anvil$firstDue = Math.min(this.anvil$firstDue, next.triggerTick());
    }

    /**
     * @author ItMeCasey
     * @reason the vanilla scan, plus the earliest tick that is left so the next scans can be skipped
     */
    @Overwrite
    private void sortContainersToTick(long currentTick) {
        if (currentTick < this.anvil$firstDue) {
            return;
        }
        long firstDue = Long.MAX_VALUE;
        ObjectIterator<Long2LongMap.Entry> it = Long2LongMaps.fastIterator(this.nextTickForContainer);
        while (it.hasNext()) {
            Long2LongMap.Entry entry = it.next();
            long next = entry.getLongValue();
            if (next <= currentTick) {
                LevelChunkTicks<T> container = this.allContainers.get(entry.getLongKey());
                ScheduledTick<T> tick = container == null ? null : container.peek();
                if (tick == null) {
                    it.remove();
                    continue;
                }
                if (tick.triggerTick() > currentTick) {
                    next = tick.triggerTick();
                    entry.setValue(next);
                } else if (this.tickCheck.test(entry.getLongKey())) {
                    it.remove();
                    this.containersToTick.add(container);
                    continue;
                }
            }
            firstDue = Math.min(firstDue, next);
        }
        this.anvil$firstDue = firstDue;
    }
}
