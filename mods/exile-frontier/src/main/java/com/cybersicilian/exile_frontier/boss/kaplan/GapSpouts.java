package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Pit's gaps, the arena's own voice from phase 3 (docs/bosses/23-kaplan.md § Phase 3, Lava Spout; #1942, not
 * compiled). The lava under an open gap (a fallen bay) brightens and roars for {@link #TELL} ticks, then a sheet of
 * it stands up the gap to {@link #HEIGHT} over the deck for {@link #SHEET} ticks: 25% and Burning to anyone in the
 * gap's air or on the strip {@link #EDGE} wide along each of its deck edges. Step back from the edge. A spout asks
 * the director as the actor {@link KaplanActors#ARENA}, and none lands within {@link #CLEAVE_CLEAR} ticks of a Cleave,
 * so the hardest combination always leaves the pier's edge cells away from a gap free. The sheet is sparks and a
 * rule, never lava blocks: nothing is left on the floor when it drops.
 */
final class GapSpouts {
    static final int FROM_PHASE = 3, EVERY = 220, TELL = 30, SHEET = 20, CLEAVE_CLEAR = 20;
    static final double HEIGHT = 12.0, EDGE = 2.0;
    static final float SPOUT = 0.25F;

    private final KaplanEntity him;
    private int in = EVERY;
    /** The gap spouting now, its ticks left, or -1. */
    private int gap = -1;
    private int left;
    /** Who this sheet has scalded: once each, however long they stand in it. */
    private final Set<UUID> scalded = new HashSet<>();

    GapSpouts(KaplanEntity him) {
        this.him = him;
    }

    void reset() {
        in = EVERY;
        gap = -1;
        left = 0;
    }

    /** Whether {@code at} is in bay {@code gap}'s spout: over the gap, or on the strip along either of its edges. */
    static boolean scalds(KaplanArena arena, int gap, Vec3 at) {
        double dz = at.z - arena.origin().getZ(), dx = Math.abs(at.x - arena.x());
        if (dx > KaplanArena.SPAN_HALF + 1.0 || at.y < arena.walkY() - 6.0 || at.y > arena.walkY() + HEIGHT) return false;
        return dz >= KaplanArena.bayNorth(gap) - EDGE && dz <= KaplanArena.baySouth(gap) + 1.0 + EDGE;
    }

    void tick(ServerLevel level) {
        KaplanArena arena = him.arena();
        if (gap >= 0) {
            sheet(level, arena);
            if (--left <= 0) gap = -1;
            return;
        }
        if (him.phase() < FROM_PHASE || !him.fighting() || --in > 0) return;
        int open = pick(level, arena);
        long now = level.getGameTime();
        // Never within twenty ticks of a Cleave's bite, either side of it.
        boolean cleave = Math.abs(now + TELL - him.actors().axe.cleaveLands()) < CLEAVE_CLEAR + SHEET;
        if (open < 0 || cleave || !him.actors().admit(KaplanActors.ARENA, null, TELL)) {
            in = 20;
            return;
        }
        in = EVERY - 20 * Math.min(4, him.phase());
        Vec3 mid = new Vec3(arena.x(), arena.walkY(), arena.bayZ(open));
        BossSound.play(level, mid.add(0, -6, 0), "entity.kaplan.lava_splash", 6.0F, 0.5F);
        GroundTell glow = (lvl, progress) -> {
            // The lava brightens in the gap, and the strips along its edges are drawn where it will scald.
            lvl.sendParticles(KaplanEntity.FX.get("lava_spark"), mid.x, mid.y - 4.0, mid.z, 20 + (int) (progress * 40),
                    KaplanArena.SPAN_HALF * 0.6, 1.0, KaplanArena.BAY * 0.4, 0.02);
            for (int side = 0; side < 2; side++) {
                double z = arena.origin().getZ() + (side == 0 ? KaplanArena.bayNorth(open) - EDGE / 2.0 : KaplanArena.baySouth(open) + 1.0 + EDGE / 2.0);
                KaplanTells.rect(new Vec3(mid.x, mid.y, z), KaplanArena.SPAN_HALF, EDGE / 2.0, KaplanEntity.FX.get("ember")).draw(lvl, progress);
            }
        };
        him.actors().tells.add(TELL, glow, () -> {
            if (!him.fighting() || him.bays().standing(open)) return; // re-laid while it roared: the timber shuts it in
            gap = open;
            left = SHEET;
            scalded.clear();
            BossSound.play(level, mid, "entity.kaplan.plunge", 6.0F, 0.9F);
        });
    }

    /** The open gap with the most players near its edges, or -1 when no bay is down. */
    private int pick(ServerLevel level, KaplanArena arena) {
        List<Integer> open = new ArrayList<>();
        for (int b = 0; b < KaplanArena.BAYS; b++) {
            if (him.bays().state(b) == SpanBays.Bay.FALLEN) open.add(b);
        }
        if (open.isEmpty()) return -1;
        List<Player> players = him.actors().players(level);
        int best = open.get(him.getRandom().nextInt(open.size()));
        double bestD = Double.MAX_VALUE;
        for (int b : open) {
            for (Player p : players) {
                double d = Math.abs(p.getZ() - arena.bayZ(b));
                if (d < bestD) {
                    bestD = d;
                    best = b;
                }
            }
        }
        return best;
    }

    private void sheet(ServerLevel level, KaplanArena arena) {
        Vec3 mid = new Vec3(arena.x(), arena.walkY(), arena.bayZ(gap));
        for (double y = -4.0; y <= HEIGHT; y += 2.0) {
            level.sendParticles(KaplanEntity.FX.get("lava_spark"), mid.x, mid.y + y, mid.z, 24, KaplanArena.SPAN_HALF * 0.6, 0.8,
                    KaplanArena.BAY * 0.45, 0.05);
        }
        if (left % 5 != 0) return;
        for (Player p : him.actors().players(level)) {
            if (!scalds(arena, gap, p.position()) || !scalded.add(p.getUUID())) continue;
            if (p.hurt(BossDamage.blow(him, "kaplan_spout"), KaplanActors.share(SPOUT))) p.igniteForTicks(100);
        }
    }
}
