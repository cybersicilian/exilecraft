package com.cybersicilian.exile_legends.realm.law;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The courts' bounty hunters (docs/crime/realm.md). {@link #init} is the one line ExileLegends calls. */
public final class HunterInit {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<BountyHunterEntity>> HUNTER =
            ENTITIES.register("bounty_hunter", () -> EntityType.Builder.<BountyHunterEntity>of(BountyHunterEntity::new,
                    MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(ExileLegends.MOD_ID + ":bounty_hunter"));

    private HunterInit() {}

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(HUNTER.get(), BountyHunterEntity.createAttributes().build()));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(HunterGameTest.class));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(Hunters::tick);
        game.addListener(Hunters::death);
        game.addListener((ServerStoppedEvent e) -> Hunters.reset());
    }
}
