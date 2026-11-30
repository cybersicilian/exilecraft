package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The niche skills trained by a state held over time, checked once a second per player (a position, a block and a
 * light lookup; no scans): Swimming, Riding, Helm, Gliding and Hitchhiking by distance, Skating by fast distance on
 * ice, and Spelunking, Storm Chasing, Standing Still, Fasting and Shivering by seconds spent so. A distance act pays
 * every {@link #METRES} metres and a seconds act every {@link #SECONDS} seconds, from {@code exile/act_xp/niche.json}.
 * The tally lives in memory and starts over at login, so nothing is saved.
 */
public final class NicheTicks {
    public static final ResourceLocation SWIM = act("swim"), RIDE = act("ride"), HELM = act("helm"), GLIDE = act("glide"),
            HITCHHIKE = act("hitchhike"), SKATE = act("skate"), SPELUNK = act("spelunk"), STORM = act("storm"),
            STILL = act("stand_still"), FAST = act("fast"), SHIVER = act("shiver");

    static final double METRES = 50, TELEPORT = 64, SKATE_SPEED = 4, MOVED = 0.01;
    static final int SECONDS = 30, STILL_AFTER = 10;
    static final float HUNGRY = 0.25F;

    private static final Map<UUID, Tally> TALLIES = new ConcurrentHashMap<>();

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    /** One player's running totals between payouts. */
    static final class Tally {
        Vec3 pos;
        ResourceKey<Level> dim;
        float yRot, xRot;
        int stillFor;
        final Map<ResourceLocation, Double> sums = new HashMap<>();

        /** Adds {@code amount} to {@code act}; pays once per {@code every}, keeping the rest. */
        void add(ServerPlayer p, ResourceLocation act, double amount, double every) {
            double sum = sums.getOrDefault(act, 0.0) + amount;
            while (sum >= every) {
                sum -= every;
                ActXpTable.award(p, act, null, 0);
            }
            sums.put(act, sum);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && NicheActs.real(p)) second(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { TALLIES.remove(e.getEntity().getUUID()); }

    /** One second of a player's life. Public so GameTests can step it. */
    public static void second(ServerPlayer p) {
        Tally t = TALLIES.computeIfAbsent(p.getUUID(), k -> new Tally());
        Vec3 now = p.position();
        boolean fresh = t.pos == null || t.dim != p.level().dimension();
        double moved = fresh ? 0 : now.distanceTo(t.pos);
        if (moved > TELEPORT) moved = 0;
        boolean turned = !fresh && (t.yRot != p.getYRot() || t.xRot != p.getXRot());
        t.pos = now;
        t.dim = p.level().dimension();
        t.yRot = p.getYRot();
        t.xRot = p.getXRot();
        if (!p.isAlive()) return;

        Entity vehicle = p.getVehicle();
        if (vehicle != null) {
            boolean driving = vehicle.getControllingPassenger() == p;
            if (!driving) t.add(p, HITCHHIKE, moved, METRES);
            else if (vehicle instanceof Boat) t.add(p, HELM, moved, METRES);
            else if (vehicle instanceof LivingEntity) t.add(p, RIDE, moved, METRES);
        } else if (p.isFallFlying()) {
            t.add(p, GLIDE, moved, METRES);
        } else if (p.isSwimming() || p.isUnderWater()) {
            t.add(p, SWIM, moved, METRES);
        } else if (p.onGround() && moved >= SKATE_SPEED && p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE)) {
            t.add(p, SKATE, moved, METRES);
        }

        Level level = p.level();
        BlockPos at = p.blockPosition();
        boolean sky = level.canSeeSky(at.above());
        if (!sky && at.getY() < level.getSeaLevel() && moved > MOVED && level.getMaxLocalRawBrightness(at.above()) == 0) {
            t.add(p, SPELUNK, 1, SECONDS);
        }
        if (sky && level.isThundering() && level.isRainingAt(at.above())) t.add(p, STORM, 1, SECONDS);

        boolean idle = vehicle == null && moved < MOVED && !turned && !p.isUsingItem() && !p.swinging && !p.isSleeping();
        t.stillFor = idle ? t.stillFor + 1 : 0;
        if (t.stillFor >= STILL_AFTER) t.add(p, STILL, 1, SECONDS);

        if (ExileXp.of(p).calories().fraction() < HUNGRY) t.add(p, FAST, 1, SECONDS);
        if (p.getTicksFrozen() > 0 || p.isInPowderSnow) t.add(p, SHIVER, 1, SECONDS);
    }
}
