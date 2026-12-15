package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Seal winch (docs/bosses/11-ender-dragon.md § The haul): the artificers' harpoon and crank, four of them about the
 * End's portal. With an empty hand it fires its harpoon along your look; once its chain is on the dragon, holding it
 * turns the crank (let go when it roars). The fight keeps its reload, its chain and its hands ({@link DragonSeal});
 * with no dragon to haul it does nothing.
 *
 * <p>A winch is a machine 3 by 3 and 3 tall (Ian, 2026-12-13, #3485), stood by the fight out of this one block in
 * four {@link Part parts}: the frame, the chain drum through its middle to its back face (where a Create shaft
 * comes in, {@link DragonSeal#driven}), the crank on its inner face and the harpoon launcher on top. A hand on any
 * of its blocks is a hand on the winch. Not compiled.
 */
public class SealWinchBlock extends Block {
    /** What a block of the winch is. Only its look differs: the fight reads the winch's place, not its parts. */
    public enum Part implements StringRepresentable {
        FRAME, DRUM, CRANK, LAUNCHER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public SealWinchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.FRAME));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        DragonSeal fight = DragonSeal.ofWinch(server, pos);
        if (fight == null || !user.getMainHandItem().isEmpty()) {
            Cue.no(user, pos, fight == null ? Why.TIME : Why.PLACE);
            return InteractionResult.CONSUME;
        }
        fight.use(server, pos, user);
        return InteractionResult.CONSUME;
    }
}
