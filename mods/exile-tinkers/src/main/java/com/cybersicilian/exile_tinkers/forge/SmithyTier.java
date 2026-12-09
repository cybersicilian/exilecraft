package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The smithy's ladder at the forge (#2132, docs/crafting-stations.md § Smithy): the best grade a part forged on an anvil
 * comes out at follows the tier its smithy stands at. Exile Core reads the room ({@code station_ladders/smithy.json}:
 * the workroom, a quench trough, the trip-hammer forge); the anvil's metal caps the tier it reaches, so an anvil softer
 * than steel stays at tier 1 whatever room it stands in. An anvil off the ladder (a stone anvil, the old iron and steel
 * anvil blocks) keeps only its own cap ({@code anvils.json}).
 */
public final class SmithyTier {
    /** The anvil tier (its metal's, {@link ForgeTable.Anvil#tier}) from which the ladder climbs past tier 1: steel. */
    static final int CLIMBS_FROM = 2;

    private SmithyTier() {
    }

    /** The anvil at {@code pos} on the smithy's ladder, its tier capped by the anvil's metal; empty off the ladder. */
    public static Optional<StationTiers.Standing> at(Level level, BlockPos pos, ForgeTable.Anvil anvil) {
        return StationTiers.at(level, pos, BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))
                .map(s -> capped(s, anvil));
    }

    /** {@code s} as a soft anvil stands: no higher than tier 1. */
    static StationTiers.Standing capped(StationTiers.Standing s, ForgeTable.Anvil anvil) {
        return anvil.tier() >= CLIMBS_FROM || s.built() <= 1 ? s
                : new StationTiers.Standing(s.ladder(), s.blockRank(), 1, s.workroom(), s.upgrades());
    }

    /**
     * The best grade {@code smith}'s part comes out at on the anvil at {@code pos}: the anvil's own cap, and the grade of
     * the smithy tier they work it at (no higher than their act allows).
     */
    public static ForgeQuality cap(Level level, BlockPos pos, ForgeTable.Anvil anvil, ServerPlayer smith) {
        return at(level, pos, anvil)
                .map(s -> ForgeQuality.min(anvil.cap(), s.ladder().tier(s.usable(smith)).grade()))
                .orElse(anvil.cap());
    }
}
