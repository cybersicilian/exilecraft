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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.cybersicilian.exile_legends.raids.invasion.InvasionCommands;
import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinitions;
import com.cybersicilian.exile_legends.raids.invasion.InvasionLeader;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;

/** The raider who got away (Living world tab, idea 6). {@link #init} is the one line ExileLegends calls. */
public final class RaidsInit {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RaiderTrophyItem.Trophy>> TROPHY =
            COMPONENTS.registerComponentType("trophy",
                    b -> b.persistent(RaiderTrophyItem.Trophy.CODEC).networkSynchronized(RaiderTrophyItem.Trophy.STREAM_CODEC));

    public static final DeferredItem<RaiderTrophyItem> RAIDER_TROPHY = ITEMS.registerItem("raider_trophy",
            RaiderTrophyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());

    /** A band's snare (#1284): world-only, no item, drops nothing. */
    public static final DeferredBlock<SnareBlock> SNARE = BLOCKS.registerBlock("snare", SnareBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).instabreak().sound(SoundType.WOOL).noCollission()
                    .noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));

    private RaidsInit() {
    }

    public static void init(IEventBus modBus) {
        com.cybersicilian.exile_commons.world.SiegeStores.source((level,town) -> {
            var active = com.cybersicilian.exile_legends.raids.invasion.InvasionData.get(level.getServer()).active;
            return active != null && active.isSiege() && active.town.equals(town)
                    && active.dimension.equals(level.dimension().location().toString()) ? active.runId : null;
        });
        RaidDirector.addSource(ThreatPressure.POLLUTION);
        RaidDirector.addSource(ThreatPressure.EVOLUTION);
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(RAIDER_TROPHY.get());
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(Forces.INSTANCE));
        // Factions: who a force is to a town, and how the town stands with it (#1239).
        game.addListener((AddReloadListenerEvent e) -> e.addListener(com.cybersicilian.exile_legends.factions.Factions.INSTANCE));
        com.cybersicilian.exile_legends.factions.FactionHooks.register(game);
        game.addListener((RegisterCommandsEvent e) -> RaidManager.registerCommand(e.getDispatcher()));
        com.cybersicilian.exile_legends.pace.PaceHooks.register(game); // the one pace over raids and invasions (#1718)
        game.addListener(RaidManager::onServerTick);
        game.addListener(ForceHabits::onServerTick);
        game.addListener(RaidManager::onDeath);
        // Plundering and Arson read a leader's camp as a hostile camp (#1501).
        com.cybersicilian.exile_core.event.CrimeActs.provideLeaderCamps(RaidLairs::inLeaderCamp);
        com.cybersicilian.exile_core.event.CrimeActs.provideRaiders(RaidManager::inBand);
        com.cybersicilian.exile_core.crime.Looting.provideCaptains(RaidManager::isLeader,RaidLairs::nearestCamp);
        // The crime perks on leaders' camps: Trophy, Dread Name, First Pick and Stakeout (#1553).
        CampCrimes.register(game);
        // A delve is a tomb: its graves and hoard are grave goods to Grave Robbing (#1553).
        com.cybersicilian.exile_core.event.CrimeActs.provideTombs(
                (level, pos) -> com.cybersicilian.exile_legends.delve.DelvePlots.siteAt(level, pos).isPresent());
        com.cybersicilian.exile_legends.raids.roles.RaiderRoles.register(game); // roles on any mob, and the shields (#1906)
        // A sapper's every dig is heard by the listening drums near it (#1907), and a drum that hears rings the
        // nearest alarm bell when the Command Post is there (#1946).
        com.cybersicilian.exile_legends.raids.roles.RaiderRoles.onDig((level, at, sapper) -> {
            com.cybersicilian.exile_core.defense.ListeningDrums.hear(level, at);
            if (com.cybersicilian.exile_legends.raids.defence.CommandDefence.loaded()) {
                com.cybersicilian.exile_legends.raids.defence.CommandDefence.dug(level, at);
            }
        });
        game.addListener(RaidManager::onJoin);
        // Invasions: the Terraria-style event above a band (docs/invasions-and-command.md).
        game.addListener((AddReloadListenerEvent e) -> e.addListener(InvasionDefinitions.INSTANCE));
        game.addListener((AddReloadListenerEvent e) -> e.addListener(com.cybersicilian.exile_legends.raids.siege.SiegeDefinitions.INSTANCE));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(com.cybersicilian.exile_legends.raids.siege.RealmSiegesGameTest.class);
            e.register(com.cybersicilian.exile_legends.raids.roles.BombardGameTest.class);
        });
        game.addListener((RegisterCommandsEvent e) -> InvasionCommands.register(e.getDispatcher()));
        game.addListener(InvasionManager::onServerTick);
        game.addListener(InvasionManager::onDeath);
        game.addListener(InvasionManager::onJoin);
        game.addListener(InvasionManager::onStopping);
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.WarBanners::onPlace); // hung war banners (#1909)
        // A hung war banner shows its foes' weaknesses in the bestiary nearby, as a trophy does (#3191).
        com.cybersicilian.exile_core.api.ExileServices.addWeaknessReveal(
                com.cybersicilian.exile_legends.raids.invasion.WarBanners::revealsNear);
        // Outriders scout a town's roads before its invasion is heralded (#2185).
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.OutriderManager::onServerTick);
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.OutriderManager::onDeath);
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.OutriderManager::onJoin);
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.OutriderManager::onStopping);
        // The Long Toll: a loud enough toll at a town at night calls a summoned invasion, and ends its climb (#1171).
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.InvasionToll::onSound);
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.InvasionToll::onStopping);
        // The Hush's listeners go to the loudest block heard in town while it is under way (#2978).
        game.addListener(com.cybersicilian.exile_legends.raids.invasion.InvasionTargets::onSound);
        // Leaders as barred minibosses: grace from big hits, and a stack-fed leader's half damage (#1166).
        game.addListener(InvasionLeader::onIncomingDamage);
        game.addListener(InvasionLeader::onDamage);
        // Biters played for horror: burrowers erupt inside a smoky town, and the biter dimension's hive hunts.
        game.addListener(Eruptions::onServerTick);
        game.addListener(Eruptions::onStopping);
        game.addListener(DreadHunt::onServerTick);
        game.addListener(DreadHunt::onStopping);
    }

    /**
     * Raid forces: data/&lt;ns&gt;/legends/raid_forces/*.json ({@link RaidForce}). A file whose {@code requires} names a
     * mod that isn't loaded is left out (MineTorio's biters wait for MineTorio); a broken file is logged and skipped.
     */
    public static final class Forces extends SimpleJsonResourceReloadListener {
        public static final Forces INSTANCE = new Forces();
        private volatile Map<String, RaidForce> byId = Map.of();

        private Forces() {
            super(new com.google.gson.Gson(), "legends/raid_forces");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, RaidForce> next = new java.util.LinkedHashMap<>();
            files.forEach((rl, json) -> {
                try {
                    RaidForce f = RaidForce.parse(rl.toString(), json.getAsJsonObject());
                    if (f.requires().stream().allMatch(ModList.get()::isLoaded)) next.put(f.id(), f);
                } catch (RuntimeException e) {
                    ExileLegends.LOG.error("Raid force {} skipped: {}", rl, e.getMessage());
                }
            });
            byId = Map.copyOf(next);
        }

        public java.util.Collection<RaidForce> all() {
            return byId.values();
        }

        public java.util.Optional<RaidForce> get(String id) {
            return java.util.Optional.ofNullable(byId.get(id));
        }
    }
}
