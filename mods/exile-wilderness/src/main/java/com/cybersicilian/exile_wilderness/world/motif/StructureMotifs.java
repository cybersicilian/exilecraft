package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every structure piece, from any mod, after its own processors: blocks misused for a look become the decorative block
 * the pack has for it (Ian, 2026-12-02: "Motifs like this in all structures should use actual decorative blocks").
 * No template is edited; the rewrite happens as each piece is placed, as a stage of Exile Core's {@link PieceStages}.
 * The motifs are listed in {@code docs/worldgen.md}, "Structure motifs"; any of them can be turned off by id in
 * {@code config/exile_wilderness-motifs.toml}.
 */
public final class StructureMotifs {
    /**
     * In order, each over the whole piece before the next: seats and tables claim their trapdoors before planters,
     * railings and shutters look at them; chairs come after tables so they find the tables made; edge railings take
     * only what railings and shutters left; shelves come before floors, which judge only the shut trapdoors no other
     * motif took.
     * Glazing is last: it changes only glass, which the others look at but never take.
     */
    private static final List<Motif> MOTIFS = List.of(new Seats(), new Tables(), new Chairs(), new Planters(),
            new Railings(), new Shutters(), new EdgeRailings(), new LogStraps(), new Shelves(), new Floors(),
            new Glazing());
    private static final Logger LOG = LoggerFactory.getLogger("exile_wilderness/motifs");
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> OFF;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        OFF = builder.comment("Structure motifs to leave as the structure's own blocks, by id: "
                        + "seat, table, chair, planter, railing, shutter, edge_railing, log_strap, shelf, floor, glazing.")
                .defineListAllowEmpty("off", List.of(), () -> "", o -> o instanceof String);
        SPEC = builder.build();
    }

    private StructureMotifs() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_wilderness-motifs.toml");
        PieceStages.register(PieceStages.MOTIFS, STAGE);
    }

    /**
     * The motifs as a stage over each piece placed into a world (world generation, {@code /place}), after Exile Core's
     * structure rewrites, on the same {@link PieceView} (#1869): a Create schematic or a Ponder scene keeps the
     * player's blocks.
     */
    public static final PieceStage STAGE = new PieceStage() {
        @Override
        public boolean wants(List<StructureBlockInfo> infos) {
            List<Motif> on = enabled();
            return !on.isEmpty() && anyStart(infos, on);
        }

        @Override
        public void apply(PieceView view) {
            StructureMotifs.apply(view, enabled());
        }
    };

    /** Every motif over the whole piece in turn; on a failure the piece keeps what the stages before it left. */
    private static void apply(PieceView view, List<Motif> on) {
        Motif current = null;
        try {
            for (Motif motif : on) {
                current = motif;
                for (int i = 0; i < view.size(); i++) {
                    BlockState template = view.info(i).state();
                    BlockPos pos = view.info(i).pos();
                    if (motif.starts(template) && !view.taken(pos)) {
                        motif.apply(view, pos, view.at(pos));
                    }
                }
            }
        } catch (RuntimeException e) {
            // Decor is never worth a world-generation crash: the piece keeps its own mod's blocks.
            view.discard();
            String id = current == null ? "result" : current.id();
            if (FAILED.add(id)) {
                LOG.error("Structure motif '{}' failed; pieces it touches keep their own blocks", id, e);
            }
        }
    }

    private static boolean anyStart(List<StructureBlockInfo> infos, List<Motif> on) {
        for (StructureBlockInfo info : infos) {
            for (Motif motif : on) {
                if (motif.starts(info.state())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Motif> enabled() {
        if (!SPEC.isLoaded() || OFF.get().isEmpty()) {
            return MOTIFS;
        }
        List<Motif> on = new ArrayList<>(MOTIFS.size());
        for (Motif motif : MOTIFS) {
            if (!OFF.get().contains(motif.id())) {
                on.add(motif);
            }
        }
        return on;
    }
}
