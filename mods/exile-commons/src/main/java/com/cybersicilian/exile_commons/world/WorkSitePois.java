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
 * the salter at a salt pan, the glassblower at Chipped's glassblower, the brewer at a keg and the collier at a kiln's
 * hatch (#1526; the bookbinder shares the scribe's lectern, a vanilla job block). The trades whose vanilla
 * job blocks leave world generation (2026-12-05) work at the stations structures place instead: the mason at Chipped's
 * mason table, the toolsmith at the steel anvil, the weaponsmith at the Tinker Station, the fletcher at an arrow rack,
 * the butcher at a smoking station, the shepherd at Chipped's loom table and the cartographer at any desk. Each is a point of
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
        site("preserver", "exile_core:larder"); // cures the town's stores on its hooks (#2363)
        site("glassblower", "chipped:glassblower");
        site("brewer", "brewinandchewin:keg");
        site("collier", "exile_core:kiln_hatch"); // chars timber in the kiln: the charcoal pit is a one-off burn (#1526)
        sites("woodcutter", "exile_core", "_crafting_stump"); // every wood's stump
        // the vanilla work blocks leave world generation (Ian, 2026-12-05; docs/plans/multiblock-upgrades.md): structures
        // place these pack stations instead (exile/structure_rewrites/stations.json), so their trades work at them too
        site("mason", "chipped:mason_table");
        site("toolsmith", "exile_tinkers:steel_anvil");
        site("weaponsmith", "tconstruct:tinker_station");
        site("fletcher", "exile_core:arrow_rack");
        site("butcher", "smoker:smoking_station");
        site("shepherd", "chipped:loom_table");
        sites("cartographer", "handcrafted", "_desk"); // every wood's desk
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
