package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Travelers on the roads (Living world tab, idea 5). {@link #init} is the one line ExileLegends calls. */
public final class RoadsInit {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    /** A peddler with a pack of goods. */
    public static final DeferredHolder<EntityType<?>, EntityType<TravelerEntity>> PEDDLER = ENTITIES.register("peddler",
            () -> EntityType.Builder.<TravelerEntity>of(TravelerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":peddler"));
    /** Refugees and pilgrims: people walking somewhere with what they can carry. */
    public static final DeferredHolder<EntityType<?>, EntityType<TravelerEntity>> WAYFARER = ENTITIES.register("wayfarer",
            () -> EntityType.Builder.<TravelerEntity>of(TravelerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":wayfarer"));

    public static final DeferredHolder<EntityType<?>, EntityType<TreadTrader>> TREAD_TRADER =
            net.neoforged.fml.ModList.get().isLoaded("exile_wilderness") ? ENTITIES.register("tread_trader",
                    () -> EntityType.Builder.<TreadTrader>of(TreadTrader::new, MobCategory.MISC)
                            .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":tread_trader")) : null;

    private RoadsInit() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(PEDDLER.get(), TravelerEntity.createAttributes().build());
            e.put(WAYFARER.get(), TravelerEntity.createAttributes().build());
            if (TREAD_TRADER != null) e.put(TREAD_TRADER.get(), TravelerEntity.createAttributes().build());
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(RoadGoods.INSTANCE));
        com.cybersicilian.exile_core.skills.CaravanPerks.register(new CaravanWork());
        game.addListener(RoadsManager::onServerTick);
        game.addListener(RoadsManager::onJoin);
        game.addListener(MerchantCircuits::onJoin);
        game.addListener(CaravanRoads::onServerTick);   // the economy database's caravans as carters (#2212)
        game.addListener(CaravanRoads::onJoin);
        if (net.neoforged.fml.ModList.get().isLoaded("exile_wilderness")) {
            game.addListener(TreadCharts::onLevelTick);
            game.addListener(TreadCaravans::onLevelTick);
        }
        HoldUp.init();                                  // Highway Robbery's hold-ups (#1501)
        RoadAgent.init();                               // its Road Agent branch and unlocks (#1501)
        // Doing Time's Cellmate: the next cell passes on one of the realm's rumours (#1501).
        com.cybersicilian.exile_commons.law.watch.Watch.cellmate = (p, town) ->
                com.cybersicilian.exile_legends.realm.RealmRumours.tell(p, town, p.getUUID().getLeastSignificantBits());
        RealmEnvoys.init();                             // a realm's gift walks seat to seat (#1918)
    }

    public static EntityType<TravelerEntity> walkerType(Traveler.Role role) {
        return role == Traveler.Role.PEDDLER ? PEDDLER.get() : WAYFARER.get();
    }
}
