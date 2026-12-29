package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.skills.BlockSense;
import com.cybersicilian.exile_core.skills.StillnessPerks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The court owns the debt. A short-lived clerk at the closed door gives the debtor time to hide. */
final class CollectorVisit {
    private static final String LEAVE = "exile_collection_end";
    private static final int WAIT = 80;
    private CollectorVisit() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof Villager v && !v.level().isClientSide && v.getPersistentData().contains(LEAVE)
                    && v.level().getGameTime() >= v.getPersistentData().getLong(LEAVE))
                v.discard();
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof Villager v && v.getPersistentData().contains(LEAVE))
                e.setCanceled(true);
        });
    }
    static boolean begin(ServerPlayer p, CompoundTag due, boolean returning) {
        var l = p.serverLevel();
        if (l != p.server.overworld() || !returning && l.canSeeSky(p.blockPosition()))
            return false;
        for (var door : BlockSense.near(l, p.blockPosition(), 9,
                     s
                     -> s.getBlock() instanceof DoorBlock && !s.getValue(DoorBlock.OPEN)
                             && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER,
                     12)) {
            var normal = l.getBlockState(door).getValue(DoorBlock.FACING);
            double side = p.position().subtract(door.getCenter()).dot(Vec3.atLowerCornerOf(normal.getNormal()));
            var out = door.relative(side < 0 ? normal : normal.getOpposite());
            if (!l.hasChunkAt(out) || !l.getBlockState(out.below()).isSolid()
                    || !l.getWorldBorder().isWithinBounds(out))
                continue;
            Villager v = EntityType.VILLAGER.create(l);
            if (v == null)
                return false;
            v.setPos(out.getBottomCenter());
            if (!l.noCollision(v) || !l.getFluidState(out).isEmpty())
                continue;
            v.setYRot((side < 0 ? normal.getOpposite() : normal).toYRot());
            v.setYHeadRot(v.getYRot());
            v.setNoAi(true);
            v.setInvulnerable(true);
            v.setCustomName(Component.literal("Tax Collector"));
            v.setCustomNameVisible(true);
            v.getPersistentData().putLong(LEAVE, l.getGameTime() + WAIT + 5);
            if (!l.addFreshEntity(v))
                continue;
            due.putLong("door", door.asLong());
            due.putLong("knock", l.getGameTime());
            due.putBoolean("return", returning);
            due.putUUID("visitor", v.getUUID());
            knock(p, door);
            return true;
        }
        return false;
    }
    private static void knock(ServerPlayer p, BlockPos b) {
        p.level().playSound(null, b, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.NEUTRAL, .45f, 1.2f);
    }
    enum Result { WAITING, DEFER, REPORT }
    static Result check(ServerPlayer p, CompoundTag due) {
        var l = p.server.overworld();
        var door = BlockPos.of(due.getLong("door"));
        long elapsed = l.getGameTime() - due.getLong("knock");
        if (l != p.level() || !l.hasChunkAt(door) || !p.blockPosition().closerThan(door, 12)
                || !(l.getEntity(due.getUUID("visitor")) instanceof Villager clerk) || !clerk.isAlive())
            return Result.REPORT;
        var s = l.getBlockState(door);
        if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.OPEN)
                || !due.getBoolean("return") && StillnessPerks.stillTicks(p) < Math.min(elapsed, WAIT) - 1) {
            clerk.discard();
            return Result.REPORT;
        }
        if (elapsed >= WAIT) {
            clerk.discard();
            return due.getBoolean("return") ? Result.REPORT : Result.DEFER;
        }
        if (elapsed >= 30 && !due.getBoolean("again")) {
            knock(p, door);
            due.putBoolean("again", true);
        }
        return Result.WAITING;
    }
}
