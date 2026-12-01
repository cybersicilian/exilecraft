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
 * Work sites for trades with no vanilla job block. The vanilla blast furnace, cauldron and brewing stand are gone, so
 * the armorer, tailor and cleric work at the Exile Core blocks that replaced them; the trades that make what the
 * market had nobody to make (2026-12-01) work at blocks the pack already keeps: the woodcutter at any crafting stump,
 * the salter at a salt pan, the glassblower at Chipped's glassblower and the brewer at a keg. Each is a point of
 * interest, so finding one is a POI lookup like any vanilla job block ({@link Workplaces}). When the block's mod is
 * absent the type matches nothing and the trade simply never finds a site.
 */
public final class WorkSitePois {
    private static final DeferredRegister<PoiType> POIS = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, ExileCommons.MOD_ID);

    static {
        site("armorer", "exile_core:blast_furnace");
        site("tailor", "exile_core:cauldron");
        site("cleric", "exile_core:alchemy_bench");
        site("salter", "exile_core:salt_pan");
        site("glassblower", "chipped:glassblower");
        site("brewer", "brewinandchewin:keg");
        sites("woodcutter", "exile_core", "_crafting_stump"); // every wood's stump
    }

    private WorkSitePois() {
    }

    public static void register(IEventBus modBus) {
        POIS.register(modBus);
    }

    private static void site(String name, String block) {
        POIS.register(name, () -> new PoiType(states(ResourceLocation.parse(block)), 1, 1));
    }

    /** A site at every block of {@code namespace} whose path ends with {@code suffix}. */
    private static void sites(String name, String namespace, String suffix) {
        POIS.register(name, () -> new PoiType(BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(e -> e.getKey().location().getNamespace().equals(namespace)
                        && e.getKey().location().getPath().endsWith(suffix))
                .flatMap(e -> e.getValue().getStateDefinition().getPossibleStates().stream())
                .collect(Collectors.toUnmodifiableSet()), 1, 1));
    }

    private static Set<BlockState> states(ResourceLocation block) {
        return BuiltInRegistries.BLOCK.getOptional(block).filter(b -> b != Blocks.AIR)
                .map(b -> b.getStateDefinition().getPossibleStates().stream().collect(Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
    }
}
