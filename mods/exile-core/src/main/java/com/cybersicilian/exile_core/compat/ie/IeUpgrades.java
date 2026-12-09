package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockLevel;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Machine upgrades on Immersive Engineering's kept machines (#2407, docs/plans/multiblock-upgrades.md), read through
 * the {@link MachineUpgradeHost} seam. IE's multiblock logics are shared by every machine of a kind, so each machine's
 * {@link UpgradeWatch} and its carried part-steps are kept here against its state object. Footprints are boxes from the
 * template's origin ({@link IMultiblockLevel#toAbsolute}). The acts: the coke oven and both blast furnaces Act 4, the
 * sample drill Act 4, the excavator Act 6 ({@link IeExcavatorPanel#ACT}). The mixins in {@code mixin/compat/ie} call
 * these; applied, and so loaded, only with IE.
 */
public final class IeUpgrades {
    /** IE's coke oven, blast furnace and improved blast furnace are Act 4 builds. */
    public static final int FURNACE_ACT = 4;
    /** The sample drill's act, as {@code IeSampleDrillPanel} shows it. */
    public static final int DRILL_ACT = 4;
    /** The excavator's act. */
    public static final int EXCAVATOR_ACT = IeExcavatorPanel.ACT;

    /** One machine's watch and the fraction of a step its speed has carried over. */
    public static final class Kept {
        final UpgradeWatch watch = new UpgradeWatch();
        double carry;
    }

    private static final Map<Object, Kept> KEPT = Collections.synchronizedMap(new WeakHashMap<>());

    private IeUpgrades() {}

    /** The kept reading of the machine whose state (or block entity) is {@code owner}. */
    public static Kept of(Object owner) { return KEPT.computeIfAbsent(owner, o -> new Kept()); }

    /** The cells of a box {@code sx × sy × sz} from the template's origin, in the world. */
    public static List<BlockPos> box(IMultiblockLevel mb, int sx, int sy, int sz) {
        List<BlockPos> out = new ArrayList<>(sx * sy * sz);
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) out.add(mb.toAbsolute(new BlockPos(x, y, z)));
        return out;
    }

    /** The upgrades on the multiblock whose state is {@code owner}, a box from its origin at {@code act}; re-read when due. */
    public static UpgradeStats read(Object owner, ServerLevel level, IMultiblockLevel mb, int sx, int sy, int sz, int act) {
        return of(owner).watch.refresh(level, MachineUpgradeHost.of(() -> box(mb, sx, sy, sz), act));
    }

    /** The upgrades on {@code host}, kept against {@code owner}; re-read when due. */
    public static UpgradeStats read(Object owner, ServerLevel level, MachineUpgradeHost host) { return of(owner).watch.refresh(level, host); }

    /**
     * The whole extra steps speed adds to a counter that moved {@code advanced} steps this tick ({@code 1 / workTime − 1}
     * of each, the rest carried to the next tick); 0 with no speed.
     */
    public static int extraSteps(Object owner, UpgradeStats s, int advanced) {
        if (advanced <= 0 || s.count() == 0 || s.workTime() >= 1) return 0;
        Kept k = of(owner);
        k.carry += advanced * (1 / s.workTime() - 1);
        int extra = (int) k.carry;
        k.carry -= extra;
        return extra;
    }

    /** The extra share of a step speed adds to a continuous motion (the bucket wheel's degrees): {@code 1 / workTime − 1}. */
    public static double extraShare(UpgradeStats s) { return s.count() == 0 || s.workTime() >= 1 ? 0 : 1 / s.workTime() - 1; }

    /** A per-job energy or fuel figure under efficiency (fuel multiplies it), never below one. */
    public static int fuel(UpgradeStats s, int base) {
        return s.count() == 0 || base <= 0 ? base : Math.max(1, (int) Math.round(base * s.fuel()));
    }
}
