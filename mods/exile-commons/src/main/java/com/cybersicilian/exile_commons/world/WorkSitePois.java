package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Work sites for the core trades whose vanilla job block the pack cut: the vanilla blast furnace, cauldron and brewing
 * stand are gone, so the armorer, tailor and cleric work at the Exile Core blocks that replaced them. Each is a point
 * of interest, so finding one is a POI lookup like any vanilla job block ({@link Workplaces}). When Exile Core is
 * absent the type matches nothing and the trade simply never finds a site.
 */
public final class WorkSitePois {
    private static final DeferredRegister<PoiType> POIS = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, ExileCommons.MOD_ID);

    static {
        site("armorer", "exile_core:blast_furnace");
        site("tailor", "exile_core:cauldron");
        site("cleric", "exile_core:alchemy_bench");
    }

    private WorkSitePois() {
    }

    public static void register(IEventBus modBus) {
        POIS.register(modBus);
    }

    private static void site(String name, String block) {
        POIS.register(name, () -> new PoiType(states(ResourceLocation.parse(block)), 1, 1));
    }

    private static Set<BlockState> states(ResourceLocation block) {
        return BuiltInRegistries.BLOCK.getOptional(block).filter(b -> b != Blocks.AIR)
                .map(b -> b.getStateDefinition().getPossibleStates().stream().collect(Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
    }
}
