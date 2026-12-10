package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.heat.Heat;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * The heat at the evaporation tower's hearth, on the pack's one heat ladder ({@link HeatLevel}): Exile's own heat
 * sources ({@link Heat#at}) and Create's burner heat (a blaze burner, Exile's electric heater or a passive heater, read
 * as the basin reads it), whichever is hotter. Create's levels map as the heat ladder says: smouldering (a passive
 * heater, an unfed burner) is a fire, fading or kindled is hot (Create's Heated), seething is blazing (Superheated).
 */
final class TowerHeat {
    private TowerHeat() {}

    static Optional<HeatLevel> at(Level level, BlockPos pos) {
        Optional<HeatLevel> own = Heat.at(level, pos);
        Optional<HeatLevel> create = ModList.get().isLoaded("create") ? Create.at(level, pos) : Optional.empty();
        if (own.isEmpty()) return create;
        if (create.isEmpty()) return own;
        return Optional.of(own.get().reaches(create.get()) ? own.get() : create.get());
    }

    /** Create's side, loaded only with Create. */
    private static final class Create {
        static Optional<HeatLevel> at(Level level, BlockPos pos) {
            var heat = com.simibubi.create.content.processing.basin.BasinBlockEntity.getHeatLevelOf(level.getBlockState(pos));
            return switch (heat) {
                case SMOULDERING -> Optional.of(HeatLevel.FIRE);
                case FADING, KINDLED -> Optional.of(HeatLevel.HOT);
                case SEETHING -> Optional.of(HeatLevel.BLAZING);
                default -> Optional.empty();
            };
        }
    }
}
