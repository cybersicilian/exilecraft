package com.cybersicilian.exile_tinkers.forge;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.block.MaterialBlockEntity;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

/**
 * The metal an anvil is made of (Ian's card, 2026-12-06): the pack's anvils are one block, Tinkers' anvil, made of three
 * blocks of one metal and named for it ("Iron Anvil", "Bronze Anvil", "Steel Anvil"). The block carries its metal as a
 * Tinkers material; the forge reads it to set the anvil's tier ({@link ForgeTable#anvilAt(BlockGetter, BlockPos)}).
 */
public final class AnvilMetal {
    /**
     * The metal of an anvil nobody made (#2563): one a structure, Millénaire's plans or a decor palette places by block id
     * alone, or an old one saved without a metal, is iron ("Iron Anvil", tier 1). Set as the block entity's default
     * ({@code mixin.AnvilIronDefaultMixin}); a saved {@code Material} or a block texture still overrides it.
     */
    public static final MaterialId UNMADE = new MaterialId("tconstruct", "iron");

    private AnvilMetal() {
    }

    /** The Tinkers material id of the block at {@code pos}; empty when it carries none (no metal, or an unknown one). */
    public static Optional<String> at(BlockGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        MaterialVariantId material = be instanceof TinkerStationBlockEntity station ? station.getMaterial()
                : be instanceof MaterialBlockEntity block ? block.getMaterial() : null;
        if (material == null || MaterialId.UNKNOWN.equals(material.getId())) {
            return Optional.empty();
        }
        return Optional.of(material.getId().toString());
    }
}
