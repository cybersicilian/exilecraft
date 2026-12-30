package com.cybersicilian.exile_core.wiring;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Terraria's logic gates (#3408, wiring S3 of #2498): AND, OR, NAND, NOR, XOR, XNOR. A gate reads the
 * {@link GateLampBlock}s stacked straight up on it and, while its {@link GateLogic} holds, is a redstone source (15) on
 * every side, so a signal wire beside it carries its output ({@link WireSignals} reads any redstone source as a
 * trigger); the lamps above ignore it. It re-reads its lamps only when one of them flips, so a gate costs nothing at
 * rest. With a faulty lamp in its stack it gives out at random, the chance being its lit lamps over all its lamps.
 */
public final class LogicGateBlock extends Block {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    // Zero is a single gate. A second gate combines the lowest two inputs before the original gate.
    private static final IntegerProperty INPUT_GATE = IntegerProperty.create("input_gate", 0, GateLogic.values().length);

    public static boolean pack(Level level, BlockPos pos, BlockState state, GateLogic input) {
        if (state.getValue(INPUT_GATE) != 0 ||
                !level.setBlockAndUpdate(pos, state.setValue(INPUT_GATE, input.ordinal() + 1))) return false;
        evaluate(level, pos);
        return true;
    }

    /** The tallest stack a gate reads. */
    static final int MAX_LAMPS = 8;

    public static final MapCodec<LogicGateBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            propertiesCodec(), StringRepresentable.fromEnum(GateLogic::values).fieldOf("logic").forGetter(g -> g.logic))
            .apply(i, LogicGateBlock::new));

    public final GateLogic logic;

    public LogicGateBlock(BlockBehaviour.Properties props, GateLogic logic) {
        super(props);
        this.logic = logic;
        registerDefaultState(stateDefinition.any().setValue(POWERED, false).setValue(INPUT_GATE, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(POWERED, INPUT_GATE); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) evaluate(level, pos);
    }

    /** A lamp at {@code lamp} flipped, came or went: the gate under its stack re-reads. */
    static void under(Level level, BlockPos lamp) {
        BlockPos p = lamp.below();
        for (int i = 0; i < MAX_LAMPS && level.getBlockState(p).getBlock() instanceof GateLampBlock; i++) p = p.below();
        if (level.getBlockState(p).getBlock() instanceof LogicGateBlock) evaluate(level, p);
    }

    /** Reads the lamps on the gate at {@code pos} and sets its output. */
    public static void evaluate(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LogicGateBlock gate)) return;
        int on = 0, lamps = 0, first = 0;
        boolean faulty = false;
        BlockPos p = pos.above();
        for (int i = 0; i < MAX_LAMPS; i++, p = p.above()) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof GateLampBlock lamp)) break;
            if (lamp.faulty) {
                faulty = true;
                continue;
            }
            lamps++;
            if (s.getValue(GateLampBlock.LIT)) {
                on++;
                if (lamps <= 2) first++;
            }
        }
        boolean out = faulty ? lamps > 0 && level.random.nextInt(lamps) < on :
                gate.logic.cascade(state.getValue(INPUT_GATE), first, on, lamps);
        if (out != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, out), Block.UPDATE_ALL);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }
}
