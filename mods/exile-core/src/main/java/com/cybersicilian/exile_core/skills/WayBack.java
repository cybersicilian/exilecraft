package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Mining's <b>Way Back</b> (Delver, #2421; Ian's card 2026-12-06, in Chalk Marks' place): underground, your own footsteps
 * leave faint marks for {@link #LASTS} ticks (ten minutes) that only you see, so you can follow them back out. No item:
 * the marks are particles sent to you alone. Underground means no sky above where you stand.
 */
public final class WayBack {
    public static final String WAY_BACK = "mining.way_back";
    /** How long a mark lasts, how far apart two are, how often one is laid and the marks shown, and how far they show. */
    static final long LASTS = 12_000;
    static final double APART = 2.0, SHOWN_WITHIN = 24.0;
    static final int LAY_EVERY = 5, SHOW_EVERY = 20, MOST = 600;
    private static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(0.95F, 0.85F, 0.55F), 0.7F);

    /** One footstep: where, in which world, and when it was laid. */
    record Mark(ResourceKey<Level> world, Vec3 at, long laid) {}

    private static final Map<UUID, ArrayDeque<Mark>> TRAILS = new ConcurrentHashMap<>();

    private WayBack() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(WayBack::onTick);
        NeoForge.EVENT_BUS.addListener(WayBack::onLogout);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        TRAILS.remove(e.getEntity().getUUID());
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % LAY_EVERY != 0) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        ArrayDeque<Mark> trail = TRAILS.get(p.getUUID());
        if (trail != null) while (!trail.isEmpty() && now - trail.peekFirst().laid() > LASTS) trail.pollFirst();
        if (!NicheActs.real(p) || !ExileSkills.has(p, WAY_BACK)) return;
        BlockPos feet = p.blockPosition();
        if (p.onGround() && !level.canSeeSky(feet)) {
            Vec3 at = new Vec3(p.getX(), p.getY() + 0.05, p.getZ());
            if (trail == null) TRAILS.put(p.getUUID(), trail = new ArrayDeque<>());
            Mark last = trail.peekLast();
            if (last == null || last.world() != level.dimension() || last.at().distanceToSqr(at) >= APART * APART) {
                trail.addLast(new Mark(level.dimension(), at, now));
                if (trail.size() > MOST) trail.pollFirst();
            }
        }
        if (trail == null || p.tickCount % SHOW_EVERY != 0) return;
        double within = SHOWN_WITHIN * SHOWN_WITHIN;
        for (Mark m : trail) {
            if (m.world() != level.dimension() || m.at().distanceToSqr(p.position()) > within) continue;
            level.sendParticles(p, MARK, true, m.at().x, m.at().y, m.at().z, 1, 0.1, 0, 0.1, 0);
        }
    }
}
