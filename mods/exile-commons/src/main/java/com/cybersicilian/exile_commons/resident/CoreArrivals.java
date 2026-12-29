package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.Workplaces;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;

/**
 * The core trades (Minecraft's base professions, marked {@code core} in the workplaces data) and what each waits for:
 * a free bedroom and its work site in town, nothing else. The daily step reads {@link #survey}'s answer from the
 * ledger ({@code Settlement.workSites}); the Census Board asks {@link #waiting} which trades haven't come and why.
 */
public final class CoreArrivals {
    /** A core trade nobody in town works yet, and its two needs. */
    public record Waiting(String trade, Component name, List<SpecialistArrivals.Need> needs) {
        public boolean ready() {
            return needs.stream().allMatch(SpecialistArrivals.Need::met);
        }
    }

    private CoreArrivals() {
    }

    /**
     * Records which core trades have a work site in town and the biome tags at its centre. Skipped while the town
     * centre is unloaded, so the ledger keeps what it last saw.
     */
    public static void survey(ServerLevel level, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return;
        town.settlement.workSites.clear();
        Workplaces.INSTANCE.coreTrades().forEach((trade, pois) -> {
            if (hasSite(level, town, pois)) town.settlement.workSites.add(trade);
        });
        town.settlement.biomes.clear();
        level.getBiome(town.center).tags().forEach(tag -> town.settlement.biomes.add(tag.location().toString()));
    }

    /** Every core trade nobody in town works, in trade order. */
    public static List<Waiting> waiting(ServerLevel level, SettlementData.Town town) {
        List<Waiting> out = new ArrayList<>();
        boolean bedroom = town.settlement.freeBedrooms > 0;
        for (Map.Entry<String, List<ResourceLocation>> e : Workplaces.INSTANCE.coreTrades().entrySet()) {
            String trade = e.getKey();
            if (town.settlement.people.stream().anyMatch(p -> trade.equals(p.profession))) continue;
            List<SpecialistArrivals.Need> needs = List.of(
                    new SpecialistArrivals.Need(Component.translatable("exile_commons.arrival.bedroom"), bedroom),
                    new SpecialistArrivals.Need(Component.translatable("exile_commons.arrival.work_site", siteName(e.getValue())),
                            town.settlement.workSites.contains(trade)));
            out.add(new Waiting(trade, Component.translatable("exile_commons.trade." + trade), needs));
        }
        return out;
    }

    private static boolean hasSite(ServerLevel level, SettlementData.Town town, List<ResourceLocation> pois) {
        Set<ResourceLocation> wanted = Set.copyOf(pois);
        return level.getPoiManager().getInRange(type -> matches(type, wanted), town.center, SettlementData.TOWN_RADIUS,
                PoiManager.Occupancy.ANY).anyMatch(record -> town.contains(level, record.getPos()));
    }

    private static boolean matches(Holder<PoiType> type, Set<ResourceLocation> wanted) {
        return type.unwrapKey().map(k -> wanted.contains(k.location())).orElse(false);
    }

    /** The block a work site is, by name ("Fletching Table"), from its point-of-interest type. */
    public static Component siteName(List<ResourceLocation> pois) {
        Optional<Component> name = pois.stream()
                .flatMap(id -> BuiltInRegistries.POINT_OF_INTEREST_TYPE.getOptional(id).stream())
                .flatMap(type -> type.matchingStates().stream()).findFirst()
                .map(state -> state.getBlock().getName());
        return name.orElseGet(() -> Component.literal(pois.stream().map(ResourceLocation::getPath)
                .collect(Collectors.joining(" / "))));
    }
}
