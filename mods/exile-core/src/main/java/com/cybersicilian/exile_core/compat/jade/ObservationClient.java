package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.ObservationPerks;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import snownee.jade.api.Accessor;
import snownee.jade.api.IWailaClientRegistration;

/** Observation's Long Look, client side ({@link ObservationJade} registers it): the panel looks twice as far. */
final class ObservationClient {
    static final double LONG = 2;

    private ObservationClient() {}

    /** Long Look: what lies along the look out to twice the usual reach, or null. */
    @Nullable
    static Accessor<?> farther(IWailaClientRegistration registration) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !FightSync.clientHas(ObservationPerks.LONG_LOOK)) return null;
        double reach = Math.max(p.blockInteractionRange(), p.entityInteractionRange()) * LONG;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        HitResult block = p.pick(reach, partial, false);
        Vec3 eye = p.getEyePosition(partial), look = p.getViewVector(partial);
        double blockDist = block.getType() == HitResult.Type.MISS ? reach : eye.distanceTo(block.getLocation());
        Vec3 end = eye.add(look.scale(blockDist));
        AABB sweep = p.getBoundingBox().expandTowards(look.scale(blockDist)).inflate(1);
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(p, eye, end, sweep,
                e -> !e.isSpectator() && e.isPickable() && !e.isInvisibleTo(p), blockDist * blockDist);
        if (entity != null) {
            Entity e = entity.getEntity();
            return registration.entityAccessor().level(mc.level).player(p).serverConnected(true).hit(entity).entity(e).build();
        }
        if (block instanceof BlockHitResult b && block.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(b.getBlockPos());
            if (state.isAir()) return null;
            return registration.blockAccessor().level(mc.level).player(p).serverConnected(true).hit(b).blockState(state)
                    .blockEntity(() -> mc.level.getBlockEntity(b.getBlockPos())).build();
        }
        return null;
    }
}
