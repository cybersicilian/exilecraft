package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.event.PlacedBlocks;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A vehicle's digging head trains Mining for its driver (#2608): each block Offroad's borehead breaks pays the Mining
 * XP the skill table gives that block by hand ({@link SkillXpTable#forBlock}), to the driver. A block a player set
 * down pays nothing, as by hand ({@link PlacedBlocks}). No calories: the engine does the work.
 *
 * <p>The driver is the nearest survival player within {@link #REACH} blocks of the broken block, a seated one
 * (riding anything: a seat on the vehicle) before one standing, since a borehead rides a physics vehicle whose own
 * blocks sit elsewhere (a Sable sub-level) while the block it breaks is in the world. Vanilla types only; called by
 * {@code mixin/compat/offroad/BoreheadMiningMixin}.
 */
public final class BoreheadMining {
    /** How far from the broken block the driver may sit: a borehead's reach plus its vehicle's length. */
    static final double REACH = 16;

    private BoreheadMining() {}

    /** Called just before the borehead breaks {@code state} at {@code pos}; returns the XP paid. */
    public static long broke(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) return 0;
        SkillXpTable.Award award = SkillXpTable.INSTANCE.forBlock(state);
        if (award == null || !award.trains(Skill.MINING) || !(award.xp() > 0)) return 0;
        if (PlacedBlocks.takeBack(level, pos, state)) return 0;
        return driver(level, pos).map(p -> ExileXp.award(p, Skill.MINING, award.xp())).orElse(0L);
    }

    /** The player driving a digger at {@code pos}: the nearest seated survival player in reach, else the nearest one. */
    static Optional<ServerPlayer> driver(ServerLevel level, BlockPos pos) {
        double reach2 = REACH * REACH;
        Comparator<ServerPlayer> order = Comparator.<ServerPlayer, Boolean>comparing(p -> !p.isPassenger())
                .thenComparingDouble(p -> p.distanceToSqr(pos.getCenter()));
        return level.players().stream()
                .filter(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(pos.getCenter()) <= reach2)
                .min(order);
    }
}
