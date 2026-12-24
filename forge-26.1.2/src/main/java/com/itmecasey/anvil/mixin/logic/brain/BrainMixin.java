package com.itmecasey.anvil.mixin.logic.brain;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemorySlot;
import net.minecraft.world.entity.schedule.Activity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Behaviors and memories are kept in arrays in the order of the game's nested maps, which are walked four times per tick. */
@Mixin(Brain.class)
public abstract class BrainMixin<E extends LivingEntity> {
    @Shadow @Final private Map<MemoryModuleType<?>, MemorySlot<?>> memories;
    @Shadow @Final private Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> availableBehaviorsByPriority;
    @Shadow @Final private Set<Activity> activeActivities;

    @Unique private Activity @Nullable [] anvil$activities;
    @Unique private BehaviorControl<? super E>[][] anvil$behaviors;
    @Unique private MemorySlot<?> @Nullable [] anvil$slots;

    @Inject(method = {"addActivity", "removeAllBehaviors", "copyFromBuilder"}, at = @At("RETURN"))
    private void anvil$changed(CallbackInfo ci) {
        this.anvil$activities = null;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private Activity[] anvil$list() {
        Activity[] known = this.anvil$activities;
        if (known != null) {
            return known;
        }
        List<Activity> activities = new ArrayList<>();
        List<BehaviorControl<? super E>[]> behaviors = new ArrayList<>();
        for (Map<Activity, Set<BehaviorControl<? super E>>> byActivity : this.availableBehaviorsByPriority.values()) {
            byActivity.forEach((activity, set) -> {
                activities.add(activity);
                behaviors.add(set.toArray(new BehaviorControl[0]));
            });
        }
        this.anvil$behaviors = behaviors.toArray(new BehaviorControl[0][]);
        this.anvil$activities = activities.toArray(new Activity[0]);
        return this.anvil$activities;
    }

    @Inject(method = "forgetOutdatedMemories", at = @At("HEAD"), cancellable = true)
    private void anvil$tickMemories(CallbackInfo ci) {
        MemorySlot<?>[] slots = this.anvil$slots;
        // Memories are only ever added, and a slot stays the same object.
        if (slots == null || slots.length != this.memories.size()) {
            slots = this.memories.values().toArray(new MemorySlot<?>[0]);
            this.anvil$slots = slots;
        }
        for (MemorySlot<?> slot : slots) {
            slot.tick();
        }
        ci.cancel();
    }

    @Inject(method = "startEachNonRunningBehavior", at = @At("HEAD"), cancellable = true)
    private void anvil$start(ServerLevel level, E body, CallbackInfo ci) {
        long time = level.getGameTime();
        Activity[] activities = this.anvil$list();
        BehaviorControl<? super E>[][] behaviors = this.anvil$behaviors;
        for (int i = 0; i < activities.length; i++) {
            if (this.activeActivities.contains(activities[i])) {
                for (BehaviorControl<? super E> behavior : behaviors[i]) {
                    if (behavior.getStatus() == Behavior.Status.STOPPED) {
                        behavior.tryStart(level, body, time);
                    }
                }
            }
        }
        ci.cancel();
    }

    @Inject(method = "getRunningBehaviors", at = @At("HEAD"), cancellable = true)
    private void anvil$running(CallbackInfoReturnable<List<BehaviorControl<? super E>>> cir) {
        List<BehaviorControl<? super E>> running = new ObjectArrayList<>();
        this.anvil$list();
        for (BehaviorControl<? super E>[] group : this.anvil$behaviors) {
            for (BehaviorControl<? super E> behavior : group) {
                if (behavior.getStatus() == Behavior.Status.RUNNING) {
                    running.add(behavior);
                }
            }
        }
        cir.setReturnValue(running);
    }
}
