package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.cybersicilian.exile_legends.raids.invasion.InvasionCommands;
import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinitions;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;

/** The raider who got away (Living world tab, idea 6). {@link #init} is the one line ExileLegends calls. */
public final class RaidsInit {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RaiderTrophyItem.Trophy>> TROPHY =
            COMPONENTS.registerComponentType("trophy",
                    b -> b.persistent(RaiderTrophyItem.Trophy.CODEC).networkSynchronized(RaiderTrophyItem.Trophy.STREAM_CODEC));

    public static final DeferredItem<RaiderTrophyItem> RAIDER_TROPHY = ITEMS.registerItem("raider_trophy",
            RaiderTrophyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());

    private RaidsInit() {
    }

    public static void init(IEventBus modBus) {
        RaidDirector.addSource(ThreatPressure.POLLUTION);
        RaidDirector.addSource(ThreatPressure.EVOLUTION);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(RAIDER_TROPHY.get());
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(Names.INSTANCE));
        game.addListener((RegisterCommandsEvent e) -> RaidManager.registerCommand(e.getDispatcher()));
        game.addListener(RaidManager::onServerTick);
        game.addListener(RaidManager::onDeath);
        game.addListener(RaidManager::onIncomingDamage);
        game.addListener(RaidManager::onJoin);
        // Invasions: the Terraria-style event above a band (docs/invasions-and-command.md).
        game.addListener((AddReloadListenerEvent e) -> e.addListener(InvasionDefinitions.INSTANCE));
        game.addListener((RegisterCommandsEvent e) -> InvasionCommands.register(e.getDispatcher()));
        game.addListener(InvasionManager::onServerTick);
        game.addListener(InvasionManager::onDeath);
        game.addListener(InvasionManager::onJoin);
        game.addListener(InvasionManager::onStopping);
    }

    /** Raid leader names: data/&lt;ns&gt;/legends/raids/*.json with "first" and "second" lists, merged. */
    public static final class Names extends SimpleJsonResourceReloadListener {
        public static final Names INSTANCE = new Names();
        private volatile List<String> firsts = List.of();
        private volatile List<String> seconds = List.of();

        private Names() {
            super(new com.google.gson.Gson(), "legends/raids");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            List<String> f = new ArrayList<>(), s = new ArrayList<>();
            files.values().forEach(json -> {
                if (!json.isJsonObject()) return;
                JsonObject o = json.getAsJsonObject();
                if (o.has("first")) o.getAsJsonArray("first").forEach(x -> f.add(x.getAsString()));
                if (o.has("second")) o.getAsJsonArray("second").forEach(x -> s.add(x.getAsString()));
            });
            firsts = List.copyOf(f);
            seconds = List.copyOf(s);
        }

        public List<String> firsts() {
            return firsts;
        }

        public List<String> seconds() {
            return seconds;
        }
    }
}
