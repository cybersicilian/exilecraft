package com.cybersicilian.exile_core.heat;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The shared heat query: what rung of the one heat ladder ({@link HeatLevel}) a block gives right now. Forging, the
 * crucible and anything else that cooks over a block asks here. A block that knows its own heat (a lit kiln hatch, a
 * blast furnace at white) implements {@link Source}; a plain block can carry one of the tags
 * {@code #exile_core:heat/fire}, {@code hot}, {@code blazing} or {@code starfire} for a heat it always gives. A player
 * some system says is warm ({@link #warmBy}: the kindle draught) is a lit fire for whatever stands within
 * {@link #BODY_RANGE} of them: a position that gives no heat of its own reads {@link HeatLevel#FIRE} then.
 */
public final class Heat {
    private Heat() {}

    /** A block whose heat depends on its state or its block entity. */
    public interface Source {
        Optional<HeatLevel> heat(Level level, BlockPos pos, BlockState state);
    }

    private static final TagKey<Block>[] TAGS = tags();
    /** How near a warm player must stand for a block to take their heat. */
    public static final double BODY_RANGE = 4;
    private static Predicate<Player> warm = p -> false;

    /** Players who count as a lit fire while the test holds (the kindle draught, #1029); each source adds its own. */
    public static void warmBy(Predicate<Player> who) { warm = warm.or(who); }

    /** Whether a warm player stands within {@link #BODY_RANGE} of this position. */
    public static boolean kindled(Level level, BlockPos pos) {
        for (Player p : level.players()) if (warms(p, pos)) return true;
        return false;
    }

    /** Whether this player is warm and near enough to give this position their heat. */
    public static boolean warms(Player p, BlockPos pos) {
        return !p.isSpectator() && p.position().closerThan(net.minecraft.world.phys.Vec3.atCenterOf(pos), BODY_RANGE) && warm.test(p);
    }

    @SuppressWarnings("unchecked")
    private static TagKey<Block>[] tags() {
        HeatLevel[] levels = HeatLevel.values();
        TagKey<Block>[] out = new TagKey[levels.length];
        for (int i = 0; i < levels.length; i++) {
            out[i] = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heat/" + levels[i].id()));
        }
        return out;
    }

    /** The tag for one rung, e.g. {@code #exile_core:heat/hot}. */
    public static TagKey<Block> tag(HeatLevel level) {
        return TAGS[level.ordinal()];
    }

    /** The heat at this position, or empty when it gives none. */
    public static Optional<HeatLevel> at(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Optional<HeatLevel> own = state.getBlock() instanceof Source s ? s.heat(level, pos, state) : tagged(state);
        return own.isPresent() || !kindled(level, pos) ? own : Optional.of(HeatLevel.FIRE);
    }

    private static Optional<HeatLevel> tagged(BlockState state) {
        HeatLevel[] levels = HeatLevel.values();
        for (int i = levels.length - 1; i >= 0; i--) if (state.is(TAGS[i])) return Optional.of(levels[i]);
        return Optional.empty();
    }

    /** Whether this position reaches the rung. */
    public static boolean reaches(Level level, BlockPos pos, HeatLevel needed) {
        return at(level, pos).map(h -> h.reaches(needed)).orElse(false);
    }
}
