package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.Skill;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.util.List;

final class OpticBlock extends Block implements EntityBlock {
    static final BooleanProperty[] MARKS = new BooleanProperty[6];
    static {
        for (Direction face : Direction.values())
            MARKS[face.get3DDataValue()] = BooleanProperty.create("mark_" + face.getName());
    }
    final Optics.Kind kind;

    OpticBlock(Optics.Kind kind) {
        super(Properties.ofFullCopy(Blocks.GLASS).strength(3).noOcclusion().pushReaction(PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 7 : 0));
        this.kind = kind;
        var state = defaultBlockState().setValue(BlockStateProperties.LIT, false)
                .setValue(BlockStateProperties.POWERED, false);
        for (var mark : MARKS) state = state.setValue(mark, false);
        registerDefaultState(state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT, BlockStateProperties.POWERED);
        builder.add(MARKS);
    }

    static boolean allowed(ServerPlayer player) {
        return !(player instanceof FakePlayer) && player.mayBuild() && !player.isSpectator()
                && (player.isCreative() || Acts.of(player) >= 7 && ExileSkills.level(player, Skill.ENGINEERING) >= 46);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getPlayer() instanceof ServerPlayer player && !allowed(player)) {
            player.displayClientMessage(Component.translatable("exile_core.optics.locked"), true);
            return null;
        }
        return defaultBlockState();
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OpticEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != Optics.TYPE.get()) return null;
        return (l, pos, s, be) -> { if (be instanceof OpticEntity optic) optic.tick(); };
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof OpticEntity optic) {
            if (allowed(p)) optic.use(p, hit.getDirection());
            else p.displayClientMessage(Component.translatable("exile_core.optics.locked"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flags) {
        tooltip.add(Component.translatable("exile_core.optics." + kind.id));
        if (kind == Optics.Kind.LENS) LensBench.describe(stack, tooltip);
    }
}
