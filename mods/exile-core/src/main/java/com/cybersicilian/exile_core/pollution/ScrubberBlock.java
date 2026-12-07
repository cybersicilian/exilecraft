package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An air scrubber (design bible: scrubbers and filters come at Act 3, better ones later). Its pollution row in
 * {@code data/<ns>/exile/pollution} is negative, so it lowers the air of its chunk while it stands. The block has
 * a block entity because emitters are found among block entities; it also keeps the acid the scrubber makes from the
 * sulphur dioxide it catches (#977). Empty-handed use takes that acid, or with none shows the air here. Looked at, it
 * reads the air (full when clean) and what the air is made of, a compound's icon and its share each.
 */
public final class ScrubberBlock extends BaseEntityBlock implements Tell.Source {
    public static final MapCodec<ScrubberBlock> CODEC = simpleCodec(ScrubberBlock::new);

    public ScrubberBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ScrubberBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ScrubberBlockEntity s && s.acid() > 0) {
            player.getInventory().placeItemBackInInventory(s.takeAll());
            return InteractionResult.CONSUME;
        }
        double air = PollutionService.INSTANCE.airAt(level, pos);
        // The air here at a glance: a life dial, full when clean, emptying as the pollution's pressure rises.
        if (player instanceof ServerPlayer sp) {
            Cue.glance(sp, pos, Cue.Gauge.LIFE, 1 - PollutionTable.INSTANCE.effects().pressure(air));
        }
        return InteractionResult.CONSUME;
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the scrubber shows the air here, full when clean, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        double air = PollutionService.INSTANCE.airAt(level, pos);
        List<Tell.Figure> lines = new ArrayList<>();
        PollutionService.INSTANCE.shares(level, pos).entrySet().stream()
                .sorted(Map.Entry.<Compound, Double>comparingByValue().reversed())
                .forEach(e -> lines.add(new Tell.Figure(Tell.Figure.COUNT, AirMixes.icon(e.getKey()),
                        Component.literal(Math.round(e.getValue() * 100) + "%"))));
        if (level.getBlockEntity(pos) instanceof ScrubberBlockEntity s && s.acid() > 0 && ScrubberBlockEntity.acidItem() != null)
            lines.add(new Tell.Figure(Tell.Figure.COUNT, new ItemStack(ScrubberBlockEntity.acidItem()), Component.literal(Integer.toString(s.acid()))));
        return new Tell.Reading(Tell.Dial.of(Cue.Gauge.LIFE, 1 - PollutionTable.INSTANCE.effects().pressure(air)), null, lines);
    }

    /** Breaking the scrubber spills its acid. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ScrubberBlockEntity s)
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s.takeAll());
        super.onRemove(state, level, pos, newState, moved);
    }
}
