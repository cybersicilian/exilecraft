package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.compat.KineticSpeed;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** No devices or inventories are changed by inspection. The server evaluates the ground again on commitment. */
final class RiftAnswer {
    enum Way { WAIT, HELD, SHARD, QUIET, HEARTH, DRIVE, COOL, GROUND, SUN }

    enum Gap { NONE, OPPOSITE, UNLIT, SHADED, INSULATE }

    record Reading(Way way, boolean ready, Gap gap, BlockPos focus) {
        Reading(Way way, boolean ready) { this(way, ready, Gap.NONE, null); }

        static Reading missing(Way way, Gap gap, BlockPos focus) {
            return new Reading(way, false, gap, focus.immutable());
        }

        Component direction() {
            if (ready) return Component.translatable("exile_frontier.rift.ready");
            String key = gap == Gap.NONE ? way.name() : gap.name();
            return Component.translatable("exile_frontier.rift." + key.toLowerCase(Locale.ROOT));
        }
    }

    private RiftAnswer() {}

    static Way way(ServerLevel level, BlockPos pos, BlockState state) {
        if (!RiftBlock.rimLoaded(level, pos)) return Way.WAIT;
        if (state.getValue(RiftBlock.BRIEF)) {
            if (Level.END.equals(level.dimension())) return Way.QUIET;
            if (Level.OVERWORLD.equals(level.dimension())) return Way.HEARTH;
            return Way.SHARD;
        }
        if (RiftBlock.anchored(level, pos)) return Way.HELD;
        return Reach.single(state).map(reach -> switch (reach) {
            case STILLWORK -> Way.DRIVE;
            case GLASSMELT -> Way.COOL;
            case STRIKEFIELDS -> Way.GROUND;
            case LONG_NOON -> Way.SUN;
        }).orElse(Way.SHARD);
    }

    static Reading inspect(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        Way way = way(level, pos, state);
        return switch (way) {
            case WAIT, HELD, SHARD -> new Reading(way, false);
            case QUIET -> wool(level, pos);
            case COOL -> new Reading(way, GlassmeltRule.isCooled(level, pos));
            case HEARTH, DRIVE, SUN, GROUND -> adjacent(level, pos, way, player);
        };
    }

    /** Two wool faces at a corner are not an opposite pair. Mark the actual missing face. */
    static Reading wool(ServerLevel level, BlockPos pos) {
        Reading partial = new Reading(Way.QUIET, false);
        for (Direction d : new Direction[] {Direction.NORTH, Direction.EAST}) {
            BlockPos first = pos.relative(d), other = pos.relative(d.getOpposite());
            boolean left = level.getBlockState(first).is(BlockTags.WOOL);
            boolean right = level.getBlockState(other).is(BlockTags.WOOL);
            if (left && right) return new Reading(Way.QUIET, true);
            if (left || right) partial = Reading.missing(Way.QUIET, Gap.OPPOSITE, left ? other : first);
        }
        return partial;
    }

    /** A usable site wins over an earlier partial match on any other face. */
    private static Reading adjacent(ServerLevel level, BlockPos pos, Way way, ServerPlayer player) {
        Reading partial = new Reading(way, false);
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState b = level.getBlockState(p);
            switch (way) {
                case HEARTH -> {
                    if (!b.is(BlockTags.CAMPFIRES)) continue;
                    if (b.getOptionalValue(BlockStateProperties.LIT).orElse(false)) return new Reading(way, true);
                    partial = Reading.missing(way, Gap.UNLIT, p);
                }
                case DRIVE -> {
                    if (KineticSpeed.at(level, p) > 0) return new Reading(way, true);
                }
                case GROUND -> {
                    if (b.is(Blocks.LIGHTNING_ROD)) {
                        return StrikefieldsRule.isGrounded(player) ? new Reading(way, true)
                                : Reading.missing(way, Gap.INSULATE, p);
                    }
                }
                case SUN -> {
                    if (!LongNoonRule.isMirror(b)) continue;
                    if (level.canSeeSky(p.above())) return new Reading(way, true);
                    partial = Reading.missing(way, Gap.SHADED, p);
                }
                default -> { }
            }
        }
        return partial;
    }
}
