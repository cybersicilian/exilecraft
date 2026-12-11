package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.alchemy.client.AlchemyClient;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Alchemy (Alchemy tab; issue #63): flasks, draughts and coatings brewed by hand on the cauldron map, finished at the
 * Alchemy bench, training the Alchemy skill. Registered from ExileCore's constructor with one call.
 */
public final class Alchemy {
    private Alchemy() {}

    public static void init(IEventBus modBus) {
        AlchemyRegistry.register(modBus);
        AlchemyStock.init(modBus);   // ingredients named for a species with no item before (#3030)
        Brine.init(modBus);
        modBus.addListener(Alchemy::creativeTabs);
        NeoForge.EVENT_BUS.register(new AlchemyEvents());
        NeoForge.EVENT_BUS.register(new FlaskVerbs());
        NeoForge.EVENT_BUS.register(new DraughtVerbs());
        NeoForge.EVENT_BUS.register(new SenseVerbs());
        NeoForge.EVENT_BUS.register(new OilVerbs());
        NeoForge.EVENT_BUS.register(new WildVerbs());
        NeoForge.EVENT_BUS.register(new FieldVerbs());
        NeoForge.EVENT_BUS.register(new ReagentDraughts());
        com.cybersicilian.exile_core.body.MetalLoad.binder(ReagentDraughts::charcoal);   // activated charcoal binds metals (#981)
        NeoForge.EVENT_BUS.register(new WardVerbs());
        ReagentBrews.init();
        ReagentOils.init();
        ProjectileCoatings.init();
        MotionVerbs.init(modBus);
        Tensile.init(modBus);   // the tensile draught flips gravity at will (#2927)
        AlchemyInstants.init();
        BrewWares.register();
        RememberedBrews.init(modBus);
        HandTable.init(modBus);
        QuickDrink.init(modBus);   // the quick-drink key's packet (#2930)
        WornFlask.init();   // a flask worn in the accessory pool drinks itself (#1176)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(AlchemyTables.MAPS_LISTENER);
            e.addListener(AlchemyTables.INGREDIENTS_LISTENER);
            e.addListener(AlchemyTables.EFFECTS_LISTENER);
            e.addListener(AlchemyTables.FINISHES_LISTENER);
        });
        if (FMLEnvironment.dist == Dist.CLIENT) AlchemyClient.init(modBus);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(AlchemyRegistry.CLAY_CAULDRON_ITEM);
            e.accept(AlchemyRegistry.CAULDRON_ITEM);
            e.accept(AlchemyRegistry.BENCH_ITEM);
        } else if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(AlchemyRegistry.PADDLE);
            e.accept(AlchemyRegistry.LADLE);
            e.accept(AlchemyRegistry.BELLOWS);
            e.accept(AlchemyRegistry.MORTAR);
            e.accept(AlchemyRegistry.RECIPE_CARD);
            e.accept(Brine.BUCKET);
        } else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            e.accept(AlchemyRegistry.FLASK_BODY);
            e.accept(AlchemyRegistry.SEA_SALT);
            e.accept(AlchemyRegistry.ROCK_SALT);
            e.accept(AlchemyRegistry.ALUM);
            e.accept(AlchemyRegistry.ULTRAMARINE);
            e.accept(AlchemyRegistry.GILT);
            AlchemyRegistry.HERB_BLOOMS.values().forEach(e::accept);
            AlchemyStock.ALL.forEach(e::accept);
        } else if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            AlchemyRegistry.HERBS.values().forEach(e::accept);
        }
    }
}
