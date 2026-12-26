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

    record Reading(Way way, boolean ready) {
        Component direction() {
            if (ready) return Component.translatable("exile_frontier.rift.ready");
            return Component.translatable("exile_frontier.rift." + way.name().toLowerCase(Locale.ROOT));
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
        boolean ready = switch (way) {
            case WAIT, HELD, SHARD -> false;
            case QUIET -> muffled(level, pos);
            case COOL -> GlassmeltRule.isCooled(level, pos);
            case GROUND -> adjacent(level, pos, way) && StrikefieldsRule.isGrounded(player);
            case HEARTH, DRIVE, SUN -> adjacent(level, pos, way);
        };
        return new Reading(way, ready);
    }

    static boolean muffled(ServerLevel level, BlockPos pos) {
        for (Direction d : new Direction[] {Direction.NORTH, Direction.EAST}) {
            if (level.getBlockState(pos.relative(d)).is(BlockTags.WOOL)
                    && level.getBlockState(pos.relative(d.getOpposite())).is(BlockTags.WOOL)) return true;
        }
        return false;
    }

    private static boolean adjacent(ServerLevel level, BlockPos pos, Way way) {
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState b = level.getBlockState(p);
            if (switch (way) {
                case HEARTH -> b.is(BlockTags.CAMPFIRES) && b.getOptionalValue(BlockStateProperties.LIT).orElse(false);
                case DRIVE -> KineticSpeed.at(level, p) > 0;
                case GROUND -> b.is(Blocks.LIGHTNING_ROD);
                case SUN -> LongNoonRule.isMirror(b) && level.canSeeSky(p.above());
                default -> false;
            }) return true;
        }
        return false;
    }
}
