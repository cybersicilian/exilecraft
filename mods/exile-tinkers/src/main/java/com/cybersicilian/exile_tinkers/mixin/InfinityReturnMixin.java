package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.infinity.InfinityTools;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** Replay measured positions, including deflections. Keep the original projectile and its native pickup rules. */
@Mixin(value = ThrownTool.class, remap = false)
abstract class InfinityReturnMixin {
    @Unique private static final String EXILE_PATH = "exileInfinityPath";
    @Unique private static final String EXILE_RETURN = "exileInfinityReturning";
    @Unique private final Set<UUID> exile$struck = new HashSet<>();

    @Inject(method = {"onHitEntity", "onHitBlock"}, at = @At("RETURN"))
    private void exile$reverse(CallbackInfo ci) {
        var thrown = (ThrownTool) (Object) this;
        if (!thrown.level().isClientSide && thrown.getPersistentData().contains(EXILE_PATH))
            thrown.getPersistentData().putBoolean(EXILE_RETURN, true);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$trace(CallbackInfo ci) {
        var thrown = (ThrownTool) (Object) this;
        if (!(thrown.level() instanceof ServerLevel level) || !(thrown.getOwner() instanceof ServerPlayer owner)) return;
        var data = thrown.getPersistentData();
        if (!data.contains(EXILE_PATH) && (thrown.tickCount > 0 || !InfinityTools.returning(thrown.getDisplayTool()))) return;
        var path = data.getList(EXILE_PATH, Tag.TAG_COMPOUND);
        if (!data.getBoolean(EXILE_RETURN) && path.size() < 200) {
            var point = new CompoundTag();
            point.putDouble("x", thrown.getX());
            point.putDouble("y", thrown.getY());
            point.putDouble("z", thrown.getZ());
            path.add(point);
            data.put(EXILE_PATH, path);
            return;
        }
        data.putBoolean(EXILE_RETURN, true);
        if (path.isEmpty()) {
            data.remove(EXILE_PATH);
            data.remove(EXILE_RETURN);
            thrown.setNoPhysics(true);
            thrown.setDeltaMovement(Vec3.ZERO);
            if (owner.distanceToSqr(thrown) < 9) thrown.playerTouch(owner);
            return;
        }
        var point = path.getCompound(path.size() - 1);
        path.remove(path.size() - 1);
        var from = thrown.position();
        var to = new Vec3(point.getDouble("x"), point.getDouble("y"), point.getDouble("z"));
        var bounds = new AABB(from, to).inflate(0.3);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds, e -> e instanceof Enemy
                && e.isAlive() && !e.isAlliedTo(owner) && !exile$struck.contains(e.getUUID()))) {
            var box = target.getBoundingBox().inflate(0.3);
            if (!box.contains(from) && box.clip(from, to).isEmpty()) continue;
            if (target.hurt(level.damageSources().trident(thrown, owner), (float) Math.max(1, thrown.getBaseDamage())))
                exile$struck.add(target.getUUID());
        }
        thrown.setNoPhysics(true);
        thrown.setDeltaMovement(Vec3.ZERO);
        thrown.setPos(to);
        thrown.hasImpulse = true;
        ci.cancel();
    }
}
