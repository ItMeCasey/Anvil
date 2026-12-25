package com.itmecasey.anvil.mixin.logic.explosions;

import com.itmecasey.anvil.logic.Blast;
import com.itmecasey.anvil.logic.Sight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private @Nullable Entity source;
    @Shadow @Final private float radius;
    @Shadow @Final private ExplosionDamageCalculator damageCalculator;

    @Unique private @Nullable Map<Blast.Place, Float> anvil$exposures;
    @Unique private int anvil$changes;

    /** The same 1352 rays with the same random values; each block is looked up once instead of once per ray and step. */
    @Inject(method = "calculateExplodedPositions", at = @At("HEAD"), cancellable = true)
    private void anvil$rays(CallbackInfoReturnable<List<BlockPos>> cir) {
        if (!Blast.plainRules(this.damageCalculator, this.source)) {
            return;
        }
        ServerExplosion self = (ServerExplosion) (Object) this;
        // Kept as in the game: the order of this set decides the order of the drops.
        Set<BlockPos> blown = new HashSet<>();
        Long2ObjectOpenHashMap<Blast.Cell> cells = new Long2ObjectOpenHashMap<>();
        for (int xx = 0; xx < 16; xx++) {
            for (int yy = 0; yy < 16; yy++) {
                for (int zz = 0; zz < 16; zz++) {
                    if (xx != 0 && xx != 15 && yy != 0 && yy != 15 && zz != 0 && zz != 15) {
                        continue;
                    }
                    double xd = xx / 15.0F * 2.0F - 1.0F;
                    double yd = yy / 15.0F * 2.0F - 1.0F;
                    double zd = zz / 15.0F * 2.0F - 1.0F;
                    double d = Math.sqrt(xd * xd + yd * yd + zd * zd);
                    xd /= d;
                    yd /= d;
                    zd /= d;
                    float power = this.radius * (0.7F + this.level.getRandom().nextFloat() * 0.6F);
                    double xp = this.center.x;
                    double yp = this.center.y;
                    double zp = this.center.z;
                    Blast.Cell cell = null;
                    int cellX = 0;
                    int cellY = 0;
                    int cellZ = 0;
                    for (; power > 0.0F; power -= 0.22500001F) {
                        int x = Mth.floor(xp);
                        int y = Mth.floor(yp);
                        int z = Mth.floor(zp);
                        if (cell == null || x != cellX || y != cellY || z != cellZ) {
                            cellX = x;
                            cellY = y;
                            cellZ = z;
                            long key = BlockPos.asLong(x, y, z);
                            cell = cells.get(key);
                            if (cell == null) {
                                cell = this.anvil$look(self, new BlockPos(x, y, z));
                                cells.put(key, cell);
                            }
                        }
                        if (cell.outside) {
                            break;
                        }
                        power -= cell.loss;
                        if (power > 0.0F && !cell.blown && this.damageCalculator.shouldBlockExplode(self, this.level, cell.pos, cell.state, power)) {
                            cell.blown = true;
                            blown.add(cell.pos);
                        }
                        xp += xd * 0.3F;
                        yp += yd * 0.3F;
                        zp += zd * 0.3F;
                    }
                }
            }
        }
        cir.setReturnValue(new ObjectArrayList<>(blown));
    }

    @Unique
    private Blast.Cell anvil$look(ServerExplosion self, BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        if (!this.level.isInWorldBounds(pos)) {
            return new Blast.Cell(pos, state, true, 0.0F);
        }
        Optional<Float> resistance = this.damageCalculator.getBlockExplosionResistance(self, this.level, pos, state, this.level.getFluidState(pos));
        return new Blast.Cell(pos, state, false, resistance.isPresent() ? (resistance.get() + 0.3F) * 0.3F : 0.0F);
    }

    @Inject(method = "getSeenPercent", at = @At("HEAD"), cancellable = true)
    private static void anvil$seen(Vec3 center, Entity entity, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(new Sight(entity.level(), entity).seenPercent(center, entity.getBoundingBox()));
    }

    @WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerExplosion;getSeenPercent(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;)F"))
    private float anvil$seenOnce(Vec3 center, Entity entity, Operation<Float> original) {
        if (entity.level() != this.level) {
            return original.call(center, entity);
        }
        if (this.anvil$exposures == null || this.anvil$changes != Blast.blockChanges) {
            this.anvil$exposures = new HashMap<>();
            this.anvil$changes = Blast.blockChanges;
        }
        Blast.Place place = new Blast.Place(entity.getClass(), entity.getBoundingBox());
        Float known = this.anvil$exposures.get(place);
        if (known != null) {
            return known;
        }
        Sight sight = new Sight(this.level, entity);
        float seen = sight.seenPercent(center, entity.getBoundingBox());
        if (!sight.dynamic) {
            this.anvil$exposures.put(place, seen);
        }
        return seen;
    }
}
