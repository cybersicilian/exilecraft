package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Specimen Glass holds nothing of its own: what turns inside it is each viewer's own Bestiary, read on their
 * client ({@code client/SpecimenGlassRenderer}). The block entity is only there so the glass has a renderer.
 */
@KeepsState.Exempt("Holds nothing of its own: each viewer's Bestiary turns inside it.")
public class SpecimenGlassBlockEntity extends BlockEntity {
    public SpecimenGlassBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.SPECIMEN_GLASS_ENTITY.get(), pos, state);
    }
}
