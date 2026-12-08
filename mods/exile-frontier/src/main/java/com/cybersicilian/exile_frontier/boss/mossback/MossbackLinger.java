package com.cybersicilian.exile_frontier.boss.mossback;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Vines find whoever hides from the Engine in a shrine arena (docs/bosses/05-mossback-engine.md § Anti-cheese):
 * <ul>
 *   <li><b>Digging in.</b> Stand {@link #DEPTH} or more blocks below the floor for {@link #DUG_IN} ticks and vines
 *   sprout over you.</li>
 *   <li><b>Pillaring.</b> Stand on a pier top (shrine stone, {@link MossbackBurrow#FOOTINGS}, {@link #PIER_RISE} or more
 *   over the floor) for {@link #PIER_TOP} ticks and vines sprout there.</li>
 * </ul>
 * Either way the vines are ordinary sprouts with their 30-tick tell ({@link CogvineBlock#SPROUT_TICKS}), on the tile
 * you stand on and those round it, and then the root rule ({@link MossbackVines}) applies. The count starts again
 * after each sprouting, so staying put keeps them coming. Only inside the wall of an Engine woken at a shrine.
 */
final class MossbackLinger {
    static final int DUG_IN = 60, PIER_TOP = 100, DEPTH = 2, PIER_RISE = 2;

    private final MossbackEngineEntity engine;
    /** Ticks each player has stood dug in, and on a pier top. */
    private final Map<UUID, Integer> dug = new HashMap<>(), perched = new HashMap<>();

    MossbackLinger(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    void tick(ServerLevel level) {
        if (!engine.shrine()) return;
        Set<UUID> here = new HashSet<>();
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            here.add(p.getUUID());
            step(level, p);
        }
        dug.keySet().retainAll(here);
        perched.keySet().retainAll(here);
    }

    /** One tick of {@code p}'s standing; true when it sprouted vines on them this tick. */
    boolean step(ServerLevel level, Player p) {
        Vec3 c = engine.centre();
        boolean inside = Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= MossbackEngineEntity.WALL;
        if (!inside || MossbackVines.rooted(p)) {
            dug.remove(p.getUUID());
            perched.remove(p.getUUID());
            return false;
        }
        boolean below = p.getY() <= c.y - DEPTH + 1.0E-3;
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        boolean onPier = !below && p.getY() >= c.y + PIER_RISE - 1.0E-3
                && level.getBlockState(under).is(MossbackBurrow.FOOTINGS);
        return count(level, p, dug, below, DUG_IN) | count(level, p, perched, onPier, PIER_TOP);
    }

    private boolean count(ServerLevel level, Player p, Map<UUID, Integer> ticks, boolean on, int limit) {
        if (!on) {
            ticks.remove(p.getUUID());
            return false;
        }
        int n = ticks.merge(p.getUUID(), 1, Integer::sum);
        if (n < limit) return false;
        ticks.remove(p.getUUID());
        return sprout(level, p);
    }

    /** Sprouts the tile {@code p} stands on and those round it. */
    private boolean sprout(ServerLevel level, Player p) {
        BlockPos at = p.blockPosition();
        int sown = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (engine.vines().sow(level, at.offset(dx, 0, dz))) sown++;
            }
        }
        if (sown > 0) MossbackRig.sound(level, p.position(), "vine_sprout", 1.0F, 0.9F);
        return sown > 0;
    }

    /** The fight is over: the counts start afresh. */
    void clear() {
        dug.clear();
        perched.clear();
    }
}
