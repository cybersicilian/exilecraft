package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FeatKit.*;

/** A single invisible seat anchors the folded body inside the container without editing its inventory. */
final class ContainerHide {
    private static final Component SEAT = Component.literal("exile.fold");
    private ContainerHide() {}
    static boolean seated(Player p) {
        return p.getVehicle() instanceof Interaction seat && SEAT.equals(seat.getCustomName());
    }
    static boolean closed(ServerPlayer p, BlockPos pos) {
        var l = p.serverLevel();
        var s = l.getBlockState(pos);
        if (s.getBlock() instanceof BarrelBlock)
            return !s.getValue(BarrelBlock.OPEN);
        return s.getBlock() instanceof ChestBlock
                && net.minecraft.world.level.block.entity.ChestBlockEntity.getOpenCount(l, pos) == 0
                && !ChestBlock.isChestBlockedAt(l, pos);
    }
    static boolean enter(PerkAction c) {
        if (!c.edit() || c.p.isVehicle() || c.p.isPassenger() || !closed(c.p, c.b)
                || !c.l.getEntitiesOfClass(Interaction.class, new AABB(c.b), e -> SEAT.equals(e.getCustomName()))
                        .isEmpty())
            return false;
        Interaction seat = EntityType.INTERACTION.create(c.l);
        if (seat == null)
            return false;
        var size = seat.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        size.putFloat("height", .05f);
        size.putFloat("width", .05f);
        seat.load(size);
        seat.setCustomName(SEAT);
        seat.setNoGravity(true);
        seat.setInvulnerable(true);
        seat.setPos(c.b.getBottomCenter());
        Vec3 from = c.p.position();
        if (!c.l.addFreshEntity(seat))
            return false;
        if (!c.p.startRiding(seat, true)) {
            seat.discard();
            return false;
        }
        c.p.refreshDimensions();
        c.data.putDouble("exitX", from.x);
        c.data.putDouble("exitY", from.y);
        c.data.putDouble("exitZ", from.z);
        pin(c.p, "inside", c.b);
        start(c.p, "folded", 1200);
        c.l.playSound(null, c.b, net.minecraft.sounds.SoundEvents.CHEST_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS,
                .5f, 1);
        return true;
    }
    static void leave(ServerPlayer p) {
        var d = state(p);
        if (!d.contains("folded"))
            return;
        d.remove("folded");
        var pos = pin(p, "inside");
        if (seated(p)) {
            var seat = p.getVehicle();
            p.stopRiding();
            seat.discard();
        }
        p.refreshDimensions();
        if (pos == null || !close(p, pos, 6) || !p.isAlive())
            return;
        if (step(p, new Vec3(d.getDouble("exitX"), d.getDouble("exitY"), d.getDouble("exitZ"))))
            return;
        for (var b : BlockPos.withinManhattan(pos, 2, 1, 2))
            if (!b.equals(pos) && step(p, b.getBottomCenter()))
                return;
    }
    static void tick(ServerPlayer p) {
        if (!state(p).contains("folded"))
            return;
        var b = pin(p, "inside");
        if (!seated(p) || !active(p, "folded") || !feat(p, "contortionist") || p.hurtTime > 0 || p.zza != 0
                || p.xxa != 0 || b == null || !closed(p, b) || Locks.keepsOut(p.serverLevel(), b, p))
            leave(p);
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) -> {
            if (seated(e.getEntity()))
                e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (seated(e.getEntity()))
                e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && seated(p) && active(p, "folded")
                    && e.getSource().is(DamageTypes.IN_WALL))
                e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (seated(e.getEntity())) {
                e.setCanceled(true);
                return;
            }
            if (e.getLevel().isClientSide())
                return;
            for (Player q : e.getLevel().getEntitiesOfClass(Player.class, new AABB(e.getPos()).inflate(1.5)))
                if (q instanceof ServerPlayer p && seated(p) && e.getPos().equals(pin(p, "inside")))
                    leave(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && seated(p))
                leave(p);
        });
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof Interaction seat && !seat.level().isClientSide && !seat.isVehicle()
                    && SEAT.equals(seat.getCustomName()) && seat.tickCount > 2)
                seat.discard();
        });
    }
}
