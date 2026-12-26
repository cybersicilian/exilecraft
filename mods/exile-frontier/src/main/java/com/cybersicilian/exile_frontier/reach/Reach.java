package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The four Reaches of Act 10 (#2286; docs/progression/acts/act-10-reaches.md § The build spec), one discipline each:
 * the Stillwork (the hour, rotation), the Glassmelt (the hearth, heat), the Strikefields (the word, current) and the Long
 * Noon (the way, light). Each is one dimension of its own (data: {@code dimension/<id>.json}), entered only through a
 * stabilized rift ({@link RiftStabilizer}). Its keeper is the boss whose flag frees its resident ({@link ReachResidents}).
 * A rift block leads to the Reach whose tag {@code #exile_frontier:rifts/<id>} holds it.
 */
public enum Reach {
    STILLWORK("stillwork", "boss/escapement", "horologist"),
    GLASSMELT("glassmelt", "boss/crucible_wyrm", "glassblower"),
    STRIKEFIELDS("strikefields", "boss/arc_tyrant", "lineman"),
    LONG_NOON("long_noon", "boss/prism_choir", "lens_grinder");

    public final String id;
    public final ResourceKey<Level> dimension;
    /** The keeper's flag ({@code boss_ladder}): set when the Reach's boss falls. */
    public final String keeperFlag;
    /** The resident found here, as {@code exile_frontier:<resident>}. */
    public final String resident;
    /** The rift blocks that lead here. */
    public final TagKey<Block> rifts;

    Reach(String id, String keeperFlag, String resident) {
        this.id = id;
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, id);
        this.dimension = ResourceKey.create(Registries.DIMENSION, rl);
        this.keeperFlag = keeperFlag;
        this.resident = resident;
        this.rifts = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "rifts/" + id));
    }

    /** The Reach this level is, if it is one. */
    public static Optional<Reach> of(Level level) {
        for (Reach r : values()) if (r.dimension.equals(level.dimension())) return Optional.of(r);
        return Optional.empty();
    }

    /** A single destination for travel or field work. Conflicting data tags never choose by enum order. */
    static Optional<Reach> single(BlockState rift) {
        Reach result = null;
        for (Reach reach : values()) {
            if (!rift.is(reach.rifts)) continue;
            if (result != null) return Optional.empty();
            result = reach;
        }
        return Optional.ofNullable(result);
    }

    /** The Reach a rift block leads to, if it is a rift. */
    public static Optional<Reach> behind(BlockState rift) {
        for (Reach r : values()) if (rift.is(r.rifts)) return Optional.of(r);
        return Optional.empty();
    }
}
