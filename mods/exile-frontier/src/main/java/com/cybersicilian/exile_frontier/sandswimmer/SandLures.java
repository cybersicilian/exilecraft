package com.cybersicilian.exile_frontier.sandswimmer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.NoteBlockEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What draws a sand-swimmer up besides footfall (#2183, "many roads"): a struck drum (a note block sounding its bass
 * drum, the note block on stone) and a thumper (a piston thrusting out). Each is heard for {@link #HEARD} ticks; a
 * swimmer within {@link #RANGE} swims to it and breaches there, where it lies stranded and open ({@link SandSwim}).
 * Kept per level, a few at a time; no block scans.
 */
public final class SandLures {
    static final int HEARD = 100;
    static final double RANGE = 24.0;
    private static final int MAX = 32;

    private record Lure(Vec3 at, long until) {
    }

    private static final Map<ServerLevel, List<Lure>> LURES = new WeakHashMap<>();

    private SandLures() {
    }

    static void onNote(NoteBlockEvent.Play event) {
        if (event.getLevel() instanceof ServerLevel level && event.getInstrument() == NoteBlockInstrument.BASEDRUM) {
            heard(level, event.getPos());
        }
    }

    static void onPiston(PistonEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && event.getPistonMoveType() == PistonEvent.PistonMoveType.EXTEND) {
            heard(level, event.getPos());
        }
    }

    /** A thump at {@code pos}: heard by swimmers for a while. Also the GameTests' way in. */
    public static void heard(ServerLevel level, BlockPos pos) {
        List<Lure> in = LURES.computeIfAbsent(level, l -> new ArrayList<>());
        long now = level.getGameTime();
        in.removeIf(l -> l.until() < now);
        if (in.size() >= MAX) in.remove(0);
        in.add(new Lure(Vec3.atBottomCenterOf(pos), now + HEARD));
    }

    /** The nearest thump a swimmer at {@code from} still hears, if any. */
    static @Nullable Vec3 nearest(ServerLevel level, Vec3 from) {
        List<Lure> in = LURES.get(level);
        if (in == null) return null;
        long now = level.getGameTime();
        Vec3 best = null;
        double bestD = RANGE * RANGE;
        for (Lure l : in) {
            double d = l.at().distanceToSqr(from);
            if (l.until() >= now && d <= bestD) {
                best = l.at();
                bestD = d;
            }
        }
        return best;
    }

    /** The lure at {@code at} has been answered: a breach there spends it. */
    static void spend(ServerLevel level, Vec3 at) {
        List<Lure> in = LURES.get(level);
        if (in != null) in.removeIf(l -> l.at().distanceToSqr(at) < 4.0);
    }
}
