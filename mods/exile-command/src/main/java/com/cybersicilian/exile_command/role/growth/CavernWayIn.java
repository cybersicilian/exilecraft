package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_core.world.structure.WayIn;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * A cavern settlement's way in, for Core's {@link WayIn} (#2753, docs/cavern-towns.md § Ties): its mouth's gate, the
 * ground by the top of the stair where its paths end ({@link CavernPiece#gate}), and how far under it the chamber's
 * floor lies. A start with no mouth (a surface settlement, or an Undergarden town under the layer's own roof) has no
 * answer and is marked where it stands. Registered only once {@code ModList} says Core is loaded.
 */
public final class CavernWayIn {
    private CavernWayIn() {
    }

    public static void register() {
        WayIn.register(CavernWayIn::of);
    }

    static Optional<WayIn.Entry> of(StructureStart start) {
        for (StructurePiece p : start.getPieces()) {
            if (p instanceof CavernPiece cp && cp.kind == CavernPiece.Kind.MOUTH) {
                return Optional.of(new WayIn.Entry(cp.gate(), Math.max(0, cp.top - cp.floor)));
            }
        }
        for (StructurePiece p : start.getPieces()) {
            if (p instanceof SkyIslePiece isle && isle.docked()) {
                return Optional.of(new WayIn.Entry(isle.gate(), 0));
            }
        }
        return Optional.empty();
    }
}
