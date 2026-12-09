package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The apothecary's ladder (#2134, {@code exile/station_ladders/apothecary.json}, docs/crafting-stations.md §
 * Apothecary): the Alchemy bench in a cauldron's room stands at a tier by the room around it, and that tier caps the
 * potency of what the cauldron bottles. The brewer works it at the tier's grade, one lower per 10 Alchemy levels short
 * and no higher than their act allows; the grade is the highest potency grade (Rough I, Plain II, Fine III, Superior IV,
 * Masterwork V). A cauldron with no bench in its room brews as tier 1. Off the ladder (no ladder file) nothing is capped.
 */
public final class ApothecaryTier {
    private ApothecaryTier() {}

    /** The highest potency grade a brew {@code p} bottles from the cauldron at {@code cauldron} can have, or 0 for no cap. */
    public static int cap(Level level, BlockPos cauldron, ServerPlayer p) {
        ResourceLocation bench = BuiltInRegistries.BLOCK.getKey(AlchemyRegistry.BENCH.get());
        Optional<BlockPos> at = benchOf(level, cauldron);
        Optional<ForgeQuality> grade = at.isPresent()
                ? StationTiers.at(level, at.get(), bench).map(s -> s.ladder().grade(s.built(), s.usable(p), s.skillLevel(p)))
                : StationLadders.INSTANCE.forStation(bench).map(l -> l.grade(1, 0));
        return grade.map(ApothecaryTier::potency).orElse(0);
    }

    /** A tier grade as a potency grade: Rough I up to Masterwork V. */
    public static int potency(ForgeQuality grade) { return grade.ordinal() + 1; }

    /** {@code brew} with every effect's grade held to {@code cap} (0: as it is). */
    public static AlchemyBrew capped(AlchemyBrew brew, int cap) {
        if (cap <= 0 || brew.sludge() || brew.effects().stream().allMatch(e -> e.grade() <= cap)) return brew;
        List<AlchemyBrew.Effect> effects = brew.effects().stream()
                .map(e -> e.grade() <= cap ? e : new AlchemyBrew.Effect(e.id(), cap, e.accuracy())).toList();
        return new AlchemyBrew(brew.mapId(), brew.kind(), effects, brew.sludge(), brew.masterwork(), brew.lasting());
    }

    /** The Alchemy bench of the room the cauldron at {@code cauldron} stands in, if it has one. */
    static Optional<BlockPos> benchOf(Level level, BlockPos cauldron) {
        Workshop.Layout room = Apothecary.room(level, cauldron);
        for (Map.Entry<Pos, Set<String>> e : room.blocks().entrySet()) {
            if (!e.getValue().contains(Apothecary.BENCH)) continue;
            Pos p = e.getKey();
            return Optional.of(new BlockPos(p.x(), p.y(), p.z()));
        }
        return Optional.empty();
    }
}
