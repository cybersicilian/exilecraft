package com.cybersicilian.exile_frontier.boss.harrier;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * One of the order's signal lamps (docs/bosses/15-iron-harrier.md § The stall line, #3001): dark, red or amber. Four
 * rows of them ring the Eyrie's wall and one crowns the launch mast as its beacon. The row lit red is the Harrier's
 * stall line; amber, blinking, means it is getting its air back and will not climb. {@link HarrierEyrie} sets them;
 * nothing else does.
 */
public class SignalLampBlock extends Block {
    /** What a lamp shows. */
    public enum Signal implements StringRepresentable {
        DARK, RED, AMBER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Signal> SIGNAL = EnumProperty.create("signal", Signal.class);

    public SignalLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIGNAL, Signal.DARK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIGNAL);
    }

    /** A lit lamp's light; a dark one gives none. */
    public static int light(BlockState state) {
        return state.getValue(SIGNAL) == Signal.DARK ? 0 : 12;
    }
}
