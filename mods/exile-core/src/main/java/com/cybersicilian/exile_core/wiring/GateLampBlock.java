package com.cybersicilian.exile_core.wiring;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Terraria's logic gate lamps (#3408): stacked on a {@link LogicGateBlock}, they are its inputs. A lamp is lit while a
 * signal wire beside it gives a lit signal toward it ({@link Actuators#litToward}; only wires count, so the gate under
 * it never lights it back). The faulty lamp is never lit and is not an input: a gate with one in its stack gives out at
 * random, with the chance of its lit lamps over all its lamps, each time an input changes.
 */
public final class GateLampBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public static final MapCodec<GateLampBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            propertiesCodec(), Codec.BOOL.fieldOf("faulty").forGetter(l -> l.faulty)).apply(i, GateLampBlock::new));

    public final boolean faulty;

    public GateLampBlock(BlockBehaviour.Properties props, boolean faulty) {
        super(props);
        this.faulty = faulty;
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LIT); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) settle(level, pos, state, true);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        settle(level, pos, state, false);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) LogicGateBlock.under(level, pos);
    }

    /**
     * Brings the lamp in step with its wires, and tells the gate under its stack when it flips or was just set
     * ({@code placed}). Only a flip tells it, so a gate's own output change does not set it re-reading (a faulty gate
     * would re-roll for ever).
     */
    void settle(Level level, BlockPos pos, BlockState state, boolean placed) {
        if (level.isClientSide) return;
        boolean lit = !faulty && Actuators.litToward(level, pos);
        boolean flipped = lit != state.getValue(LIT);
        if (flipped) level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
        if (flipped || placed) LogicGateBlock.under(level, pos);
    }
}
