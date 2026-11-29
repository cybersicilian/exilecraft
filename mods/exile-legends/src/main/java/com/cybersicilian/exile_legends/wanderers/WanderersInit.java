package com.cybersicilian.exile_legends.wanderers;

import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The deep's wanderers (Living world idea 13). {@code /legends wanderers} (ops) lists them. */
public final class WanderersInit {
    private WanderersInit() {}

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WandererEntity>> WANDERER = ENTITIES.register("wanderer",
            () -> EntityType.Builder.<WandererEntity>of(WandererEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 0.9F).clientTrackingRange(10).build(ExileLegends.MOD_ID + ":wanderer"));

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(WANDERER.get(), WandererEntity.createAttributes().build()));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(WandererTables.INSTANCE));
        game.addListener((ServerStartedEvent e) -> WanderersEvents.serverStarted(e));
        game.addListener((ServerStoppedEvent e) -> WanderersEvents.serverStopped());
        game.addListener((PlayerTickEvent.Post e) -> WanderersEvents.playerTick(e));
        game.addListener((EntityJoinLevelEvent e) -> WanderersEvents.entityJoin(e));
        game.addListener((LivingDeathEvent e) -> WanderersEvents.livingDeath(e));
        game.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("wanderers").requires(s -> s.hasPermission(2))
                .executes(c -> {
                    CommandSourceStack src = c.getSource();
                    WandererData data = WandererData.get(src.getServer());
                    if (data.entries().isEmpty()) {
                        src.sendSuccess(() -> Component.literal("No wanderers walk this world yet."), false);
                        return 0;
                    }
                    for (WandererData.Entry e : data.entries()) {
                        WandererGen.Spec s = e.spec;
                        String status = e.ended ? "ended by " + e.endedBy + " on day " + e.endedDay
                                : e.met ? "roaming, met" : "roaming, not yet met";
                        String line = s.title() + " (" + s.band().title() + ", y " + s.band().minY() + " to " + s.band().maxY()
                                + "): " + s.ability().id().replace('_', ' ') + " by " + s.ability().delivery()
                                + "; lair " + s.lairX() + " " + s.lairY() + " " + s.lairZ() + "; " + status
                                + "; " + e.kills + (e.kills == 1 ? " kill" : " kills");
                        src.sendSuccess(() -> Component.literal(line), false);
                    }
                    return data.entries().size();
                })));
    }
}
