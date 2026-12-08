package com.cybersicilian.exile_wilderness.world.motif;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every structure piece, from any mod, after its own processors: blocks misused for a look become the decorative block
 * the pack has for it (Ian, 2026-12-02: "Motifs like this in all structures should use actual decorative blocks").
 * No template is edited; the rewrite happens as each piece is placed ({@code StructureMotifsMixin}). The motifs are
 * listed in {@code docs/worldgen.md}, "Structure motifs"; any of them can be turned off by id in
 * {@code config/exile_wilderness-motifs.toml}.
 */
public final class StructureMotifs {
    /**
     * In order, each over the whole piece before the next: seats and tables claim their trapdoors before planters,
     * railings and shutters look at them; chairs come after tables so they find the tables made; edge railings take
     * only what railings and shutters left; shelves come before floors, which judge only the shut trapdoors no other
     * motif took.
     */
    private static final List<Motif> MOTIFS = List.of(new Seats(), new Tables(), new Chairs(), new Planters(),
            new Railings(), new Shutters(), new EdgeRailings(), new LogStraps(), new Shelves(), new Floors());
    private static final Logger LOG = LoggerFactory.getLogger("exile_wilderness/motifs");
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> OFF;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        OFF = builder.comment("Structure motifs to leave as the structure's own blocks, by id: "
                        + "seat, table, chair, planter, railing, shutter, edge_railing, log_strap, shelf, floor.")
                .defineListAllowEmpty("off", List.of(), () -> "", o -> o instanceof String);
        SPEC = builder.build();
    }

    private StructureMotifs() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_wilderness-motifs.toml");
    }

    /**
     * The piece's processed blocks with every motif rewritten; the same list when nothing matched. Only pieces placed
     * into a world (world generation, {@code /place}): a Create schematic or a Ponder scene keeps the player's blocks.
     */
    public static List<StructureBlockInfo> apply(ServerLevelAccessor level, List<StructureBlockInfo> infos,
            StructurePlaceSettings settings) {
        if (!(level instanceof WorldGenRegion) && !(level instanceof ServerLevel)) {
            return infos;
        }
        List<Motif> on = enabled();
        if (on.isEmpty() || !anyStart(infos, on)) {
            return infos;
        }
        PieceView view = new PieceView(infos, settings.getMirror(), settings.getRotation());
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
            current = null;
            return view.result();
        } catch (RuntimeException e) {
            // Decor is never worth a world-generation crash: the piece keeps its own mod's blocks.
            String id = current == null ? "result" : current.id();
            if (FAILED.add(id)) {
                LOG.error("Structure motif '{}' failed; pieces it touches keep their own blocks", id, e);
            }
            return infos;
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
