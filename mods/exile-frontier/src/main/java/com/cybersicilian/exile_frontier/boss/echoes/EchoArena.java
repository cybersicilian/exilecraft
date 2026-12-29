package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Afterlight's rules, the same on all three shards (docs/bosses/21-echoes.md § The arena rule; #3111):
 * <ul>
 *   <li><b>Who is in the fight</b>: a player within {@link #FIGHT} of the well, seen from above, and no more than
 *   {@link #TALL} over or under the shard's top.</li>
 *   <li><b>Leash</b>: the Echo never leaves {@link #LEASH} of its well ({@link #leashed}). With nobody in the fight for
 *   {@link #EMPTY} ticks it sinks to the well and heals a hundredth of its health a second until someone returns.</li>
 *   <li><b>Placed blocks</b>: Nullium unmakes any block a player places in the fight after {@link #UNMAKE} ticks, its
 *   outline crumbling from {@link #CRUMBLE}. It breaks and drops, so nothing is lost but the pillar.</li>
 *   <li><b>Falling</b>: anyone {@link #DROP} below the shard is caught: a column of light lifts them over
 *   {@link #LIFT} ticks to one block inside the nearest rim, for {@link #CATCH} of their health and a {@link #SPARED}-tick
 *   grace. Falling off costs time, never a life. A player being lifted is not counted by a call.</li>
 *   <li><b>Hit grace</b>: one for all Echo damage, {@link #GRACE} ticks a player ({@link #graced}).</li>
 * </ul>
 * Hollow's seal is the boss's own ({@code FrontierBoss.seal}, radius {@link EchoEntity#SEAL}).
 */
public final class EchoArena {
    static final double LEASH = 24.0, FIGHT = 44.0, TALL = 32.0, DROP = 16.0;
    static final int EMPTY = 200, UNMAKE = 100, CRUMBLE = 60, LIFT = 60, SPARED = 40, GRACE = 10;
    static final float CATCH = 0.10F;

    /** A faller in the column of light: where it took them, where it sets them down, and how long it has had them. */
    private static final class Lift {
        final Vec3 from, to;
        int t;

        Lift(Vec3 from, Vec3 to) {
            this.from = from;
            this.to = to;
        }
    }

    private final EchoEntity echo;
    private final Map<BlockPos, Long> placed = new HashMap<>();
    private final Map<UUID, Lift> lifts = new HashMap<>();
    private final Map<UUID, Long> struck = new HashMap<>();
    private int empty;
    private boolean resting;

    EchoArena(EchoEntity echo) {
        this.echo = echo;
    }

    /** Whether {@code at} is in the fight: within {@link #FIGHT} of {@code well} and {@link #TALL} of its height. */
    static boolean holds(Vec3 well, Vec3 at) {
        double dx = at.x - well.x, dz = at.z - well.z;
        return dx * dx + dz * dz <= FIGHT * FIGHT && Math.abs(at.y - well.y) <= TALL;
    }

    /** {@code at} brought back inside the leash round {@code well}, seen from above. */
    static Vec3 leashed(Vec3 well, Vec3 at) {
        double dx = at.x - well.x, dz = at.z - well.z, d = Math.hypot(dx, dz);
        return d <= LEASH ? at : new Vec3(well.x + dx / d * LEASH, at.y, well.z + dz / d * LEASH);
    }

    /** Everyone in the fight, those in the catch too. */
    List<Player> fighters() {
        Vec3 well = echo.well();
        return echo.level().getEntitiesOfClass(Player.class, new AABB(well, well).inflate(FIGHT, TALL, FIGHT),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && holds(well, p.position()));
    }

    /** Those who can answer a call or be aimed at: in the fight and not being lifted back. */
    List<Player> standing() {
        List<Player> out = new ArrayList<>();
        for (Player p : fighters()) if (!lifts.containsKey(p.getUUID())) out.add(p);
        return out;
    }

    boolean lifting(Player p) {
        return lifts.containsKey(p.getUUID());
    }

    /** True while it rests in its well with nobody in the fight. */
    boolean resting() {
        return resting;
    }

    /**
     * Whether a blow may land on {@code p} now: not within {@link #GRACE} ticks of the last Echo blow on them, and not
     * while the catch has them or has just set them down. A blow that may land starts the grace.
     */
    boolean graced(Player p) {
        long now = echo.level().getGameTime();
        if (lifts.containsKey(p.getUUID()) || struck.getOrDefault(p.getUUID(), Long.MIN_VALUE) > now) return true;
        struck.put(p.getUUID(), now + GRACE);
        return false;
    }

    /** Every tick; false while the Echo rests and its fight stands still. */
    boolean tick(ServerLevel level) {
        List<Player> fighters = fighters();
        tickPlaced(level);
        tickCatch(level, fighters);
        if (!fighters.isEmpty()) {
            empty = 0;
            resting = false;
            return true;
        }
        if (++empty < EMPTY) return true;
        if (!resting) {
            resting = true;
            echo.stoodDown();
        }
        Vec3 well = echo.well(), d = well.subtract(echo.position());
        if (d.lengthSqr() > 0.01) echo.setPos(echo.position().add(d.scale(Math.min(1.0, 0.4 / d.length()))));
        if (echo.tickCount % 20 == 0) {
            echo.heal(echo.getMaxHealth() * 0.01F);
            level.sendParticles(EchoesRig.LIGHT, well.x, well.y + 0.3, well.z, 12, 1.2, 0.2, 1.2, 0.0); // the well of pale light
        }
        return false;
    }

    // ---- Nullium: placed blocks ----

    private void tickPlaced(ServerLevel level) {
        if (placed.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Long>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            BlockPos pos = e.getKey();
            long age = now - e.getValue();
            if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
                it.remove();
            } else if (age >= UNMAKE) {
                level.destroyBlock(pos, true);
                it.remove();
            } else if (age >= CRUMBLE && age % 4 == 0) {
                level.sendParticles(EchoesRig.SHELL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.45, 0.45, 0.45, 0.0);
            }
        }
    }

    /** A block a player places in an Echo's fight is Nullium's in {@link #UNMAKE} ticks. */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer) || !(event.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockPos pos = event.getPos();
        for (EchoEntity echo : ArenaIndex.nearby(level, EchoEntity.class, new AABB(pos).inflate(FIGHT + 16.0, TALL + 16.0, FIGHT + 16.0),
                EchoEntity::isAlive)) {
            if (holds(echo.well(), Vec3.atCenterOf(pos))) echo.arena().placed.put(pos.immutable(), level.getGameTime());
        }
    }

    // ---- the void catch ----

    private void tickCatch(ServerLevel level, List<Player> fighters) {
        Vec3 well = echo.well();
        for (Player p : fighters) {
            if (lifts.containsKey(p.getUUID()) || p.getY() > well.y - DROP) continue;
            lifts.put(p.getUUID(), new Lift(p.position(), echo.shard().rim(p.position())));
            BossSound.play(level, p.position(), "boss.echo.catch", 2.0F, 1.0F);
        }
        Iterator<Map.Entry<UUID, Lift>> it = lifts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Lift> e = it.next();
            Player p = level.getPlayerByUUID(e.getKey());
            Lift lift = e.getValue();
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            lift.t++;
            double t = Math.min(1.0, (double) lift.t / LIFT);
            Vec3 at = lift.from.lerp(lift.to.add(0.0, 0.5, 0.0), t * t * (3.0 - 2.0 * t));
            p.teleportTo(at.x, at.y, at.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0.0F;
            if (lift.t % 2 == 0) level.sendParticles(EchoesRig.LIGHT, at.x, at.y + 1.0, at.z, 6, 0.3, 1.5, 0.3, 0.0);
            if (lift.t < LIFT) continue;
            it.remove();
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20, 0, false, false));
            struck.remove(p.getUUID());
            echo.strike(p, "echo_catch", CATCH);
            struck.put(p.getUUID(), level.getGameTime() + SPARED);
            echo.director().grace(p.getUUID(), level.getGameTime());
        }
    }

    /** Whoever the catch still holds is set down at once (the Echo is gone). */
    void clear() {
        for (Map.Entry<UUID, Lift> e : lifts.entrySet()) {
            Player p = echo.level().getPlayerByUUID(e.getKey());
            Vec3 to = e.getValue().to;
            if (p != null) p.teleportTo(to.x, to.y + 0.5, to.z);
        }
        lifts.clear();
        placed.clear();
    }

    void save(CompoundTag tag) {
        long[] pos = new long[placed.size()], at = new long[placed.size()];
        int i = 0;
        for (Map.Entry<BlockPos, Long> e : placed.entrySet()) {
            pos[i] = e.getKey().asLong();
            at[i++] = e.getValue();
        }
        tag.putLongArray("PlacedPos", pos);
        tag.putLongArray("PlacedAt", at);
    }

    void load(CompoundTag tag) {
        placed.clear();
        long[] pos = tag.getLongArray("PlacedPos"), at = tag.getLongArray("PlacedAt");
        for (int i = 0; i < Math.min(pos.length, at.length); i++) placed.put(BlockPos.of(pos[i]), at[i]);
    }
}
