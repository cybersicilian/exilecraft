package com.cybersicilian.exile_wilderness.block.trap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The dart trap's load: a dispenser's nine slots, read from the same data a structure saved for its dispenser. */
public class DartTrapBlockEntity extends DispenserBlockEntity {
    public DartTrapBlockEntity(BlockPos pos, BlockState state) {
        super(Traps.DART_TRAP_ENTITY.get(), pos, state);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.exile_wilderness.dart_trap");
    }
}
