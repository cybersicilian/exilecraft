package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_core.world.locality.Locality;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * A shared blueprint can start a steading or a hub. Use the settlement's means at generation only,
 * leaving the blueprint, its upgrade costs and player commissions intact. Wayworks carries wealth
 * in the template id already and goes through Core's full locality pass.
 */
final class VillageFurnishings extends StructureProcessor {
    static final VillageFurnishings HUMBLE = new VillageFurnishings();
    static final MapCodec<VillageFurnishings> CODEC = MapCodec.unit(HUMBLE);

    private VillageFurnishings() {}

    static BlockState humble(BlockState state) {
        if (!(state.getBlock() instanceof BedBlock || state.getBlock() instanceof DoorBlock)) return state;
        var tier = Locality.table().wealth().get("humble");
        if (tier == null) return state;
        var blocks = BuiltInRegistries.BLOCK;
        String target = tier.furnishings().get(blocks.getKey(state.getBlock()).toString());
        if (target == null) return state;
        var id = ResourceLocation.tryParse(target);
        return id == null ? state : blocks.getOptional(id).map(b -> b.withPropertiesOf(state)).orElse(state);
    }

    @Override
    public StructureBlockInfo process(LevelReader level, BlockPos origin, BlockPos pivot, StructureBlockInfo original,
                                      StructureBlockInfo placed, StructurePlaceSettings settings, @Nullable StructureTemplate template) {
        BlockState state = humble(placed.state());
        return state == placed.state() ? placed : new StructureBlockInfo(placed.pos(), state, null);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return Settlements.FURNISHINGS.get();
    }
}
