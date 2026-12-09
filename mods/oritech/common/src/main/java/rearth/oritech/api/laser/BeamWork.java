package rearth.oritech.api.laser;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Work a beam does in passing (pack change 15, #1345): an item lying in a beam's path, or held on a block the beam passes
 * through ({@code #oritech:laser_passthrough}: Exile Core adds Create's depot and belt), is cut, engraved or blasted.
 * Each tick an Enderic Laser fires at blocks, it offers its beam's path and that tick's FE to the workers here, in the
 * order they registered; the first that works something takes the FE, and the beam's target gets none that tick. Items
 * never stop a beam: it goes on to its target, still lit, and acts on it again once nothing in its path is worked.
 *
 * <p>The worker owns the recipes and the cost per item (Exile Core's {@code exile_core:beam} recipes and blasting).
 * Only JDK and Minecraft types cross this line, so a mod with no compile dependency on this fork registers a
 * {@link Worker} through a {@link java.lang.reflect.Proxy} (Exile Core's {@code power/beam/BeamWork}).
 */
public final class BeamWork {
    private static final List<Worker> WORKERS = new CopyOnWriteArrayList<>();

    private BeamWork() {}

    @FunctionalInterface
    public interface Worker {
        /**
         * Works whatever lies in the beam's path with up to {@code fe}; returns the FE it took (0: nothing worked).
         * {@code path} is the beam's points in order: the laser's head, then each mirror, then where it ends.
         */
        long work(Level level, List<Vec3> path, long fe);
    }

    public static void register(Worker worker) {
        WORKERS.add(worker);
    }

    /** FE the first worker that worked something on {@code path} took of {@code fe}; 0 when nothing in it was worked. */
    public static long work(Level level, List<Vec3> path, long fe) {
        if (fe <= 0 || path.size() < 2) return 0;
        for (var worker : WORKERS) {
            var took = worker.work(level, path, fe);
            if (took > 0) return Math.min(took, fe);
        }
        return 0;
    }
}
