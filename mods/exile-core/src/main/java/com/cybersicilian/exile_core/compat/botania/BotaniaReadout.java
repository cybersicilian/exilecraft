package com.cybersicilian.exile_core.compat.botania;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import vazkii.botania.api.block_entity.GeneratingFlowerBlockEntity;
import vazkii.botania.common.block.block_entity.flower.functional.LooniumBlockEntity;
import vazkii.botania.common.block.block_entity.PetalApothecaryBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.EndoflameBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.GourmaryllisBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.HydroangeasBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.MunchdewBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.ThermalilyBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaPumpBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaSpreaderBlockEntity;

/** Read only the local owner's public state; never simulate or transfer mana. */
public final class BotaniaReadout {
    private BotaniaReadout() {}

    public static String instrument(ServerLevel level, BlockPos pos, BlockEntity owner) {
        if (owner == null || owner.isRemoved() || owner.getLevel() != level
                || !pos.equals(owner.getBlockPos()) || !level.hasChunkAt(pos)
                || level.getBlockEntity(pos) != owner || level.getBlockState(pos) != owner.getBlockState()) return null;
        if (owner instanceof ManaPoolBlockEntity pool)
            return amount("Pool mana", pool.getCurrentMana(), pool.getMaxMana());
        if (owner instanceof ManaSpreaderBlockEntity spreader)
            return amount("Spreader mana", spreader.getCurrentMana(), spreader.getMaxMana());
        if (owner instanceof GeneratingFlowerBlockEntity flower
                && (owner instanceof EndoflameBlockEntity || owner instanceof GourmaryllisBlockEntity
                || owner instanceof HydroangeasBlockEntity || owner instanceof MunchdewBlockEntity
                || owner instanceof ThermalilyBlockEntity))
            return amount("Flower mana", flower.getMana(), flower.getMaxMana());
        if (owner instanceof LooniumBlockEntity flower)
            return amount("Loonium mana", flower.getMana(), flower.getMaxMana());
        if (owner instanceof ManaPumpBlockEntity pump)
            return pump.isActive() ? "Pump active" : "Pump inactive";
        if (owner instanceof PetalApothecaryBlockEntity apothecary)
            return "Apothecary fluid " + apothecary.getFluid().name().toLowerCase(java.util.Locale.ROOT);
        return null;
    }

    private static String amount(String label, int value, int maximum) {
        if (maximum <= 0 || value < 0 || value > maximum) return label + " unavailable";
        return label + " " + value + " / " + maximum;
    }
}
