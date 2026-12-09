package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedTableFace;

/**
 * The evaporation tower's faces: the inlet takes brine from pipes, pumps and buckets ({@link FormedFluidFaces}, fill
 * only), and the outlet gives its salt and lithium to funnels, chutes and hoppers ({@link FormedTableFace}).
 */
final class TowerFaces {
    private TowerFaces() {}

    static void register() {
        FormedFluidFaces.register(EvaporationTower.INSTANCE,
                (m, level, part) -> EvaporationTower.INLET.equals(part) ? EvaporationTower.tank(m) : null);
        FormedItemFaces.register(EvaporationTower.INSTANCE, (m, level, part) -> EvaporationTower.OUTLET.equals(part)
                ? new FormedTableFace(() -> EvaporationTower.stock(m), s -> EvaporationTower.save(m, s), EvaporationTower.OUTLET_SLOTS)
                : null);
    }
}
