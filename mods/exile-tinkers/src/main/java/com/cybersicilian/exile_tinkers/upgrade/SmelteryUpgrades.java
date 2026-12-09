package com.cybersicilian.exile_tinkers.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.multiblock.HeatingStructureMultiblock;

/**
 * Tinkers' heaters read machine upgrades (#2408, docs/plans/multiblock-upgrades.md): a smeltery or foundry over its
 * structure's box grown by one (walls and the layer against them, as {@code AlloyCrucible.inShell}), a melter or an
 * alloyer over its own block. One {@link UpgradeWatch} per controller, kept here so every melting slot shares it.
 * Core quality falls back to Act 3's grade (the smeltery is an Act 3 build). Read through the {@link MachineUpgradeHost}
 * seam (#2406), the footprint asked for at each read since the structure can grow.
 */
public final class SmelteryUpgrades {
    static final int ACT = 3;
    private static final Map<BlockEntity, UpgradeWatch> WATCHES = new WeakHashMap<>();

    private SmelteryUpgrades() {}

    /** The upgrades on the heater {@code owner} belongs to; none on the client or before it has a structure. */
    public static UpgradeStats of(BlockEntity owner) {
        if (!(owner.getLevel() instanceof ServerLevel level)) return UpgradeStats.NONE;
        UpgradeWatch watch = WATCHES.computeIfAbsent(owner, o -> new UpgradeWatch());
        return watch.refresh(level, MachineUpgradeHost.of(() -> footprint(owner), ACT));
    }

    private static List<BlockPos> footprint(BlockEntity owner) {
        if (owner instanceof HeatingStructureBlockEntity heater) {
            HeatingStructureMultiblock.StructureData s = heater.getStructure();
            if (s == null) return List.of();
            BlockPos a = s.getMinPos(), b = s.getMaxPos();
            return MachineUpgradeHost.shell(a, b);
        }
        return List.of(owner.getBlockPos());
    }
}
