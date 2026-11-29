package com.cybersicilian.exile_core;

import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.alchemy.Alchemy;
import com.cybersicilian.exile_core.client.ExileClient;
import com.cybersicilian.exile_core.command.ExileCommand;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.VanillaXpRemoval;
import com.cybersicilian.exile_core.event.WorkEvents;
import com.cybersicilian.exile_core.skills.SkillCommands;
import com.cybersicilian.exile_core.skills.SkillEffects;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.cybersicilian.exile_core.jev.JevSetup;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/**
 * Exile Core: the pack's ARPG heart. Skills and the XP curve, calories and the stomach, the meals x home
 * multiplier, the room scanner, and the removal of vanilla XP (design bible, Friendsgiving 2027).
 */
@Mod(ExileCore.MODID)
public final class ExileCore {
    public static final String MODID = "exile_core";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileCore(IEventBus modBus, ModContainer container) {
        ExileAttachments.TYPES.register(modBus);
        com.cybersicilian.exile_core.gear.BrokenGear.init(modBus);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(com.cybersicilian.exile_core.gear.GearGameTest.class));
        Alchemy.init(modBus);
        com.cybersicilian.exile_core.pottery.PotteryRegistry.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) ExileClient.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.adrenaline.client.AdrenalineClient.init(modBus);
        JevSetup.init(modBus, container);
        com.cybersicilian.exile_core.ledger.Ledger.init(modBus);
        com.cybersicilian.exile_core.cue.Cue.init(modBus);
        com.cybersicilian.exile_core.storage.nearby.NearbyStorage.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.ledger.client.LedgerClient.init(modBus);
        BodyInit.init(modBus);
        com.cybersicilian.exile_core.adrenaline.Adrenaline.init(modBus);
        com.cybersicilian.exile_core.purse.Purse.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.purse.client.PurseClient.init();
        // Vitality picks (character level) give +1 health to every limb.
        com.cybersicilian.exile_core.body.ExileBody.setVitalitySource(p -> p instanceof net.minecraft.server.level.ServerPlayer sp
                ? com.cybersicilian.exile_core.data.ExileXp.of(sp).progress().attribute(com.cybersicilian.exile.rules.Attribute.VITALITY) : 0);
        ExileCompat.init(modBus);
        com.cybersicilian.exile_core.food.ExileFood.init(modBus);
        com.cybersicilian.exile_core.hints.ExileHints.init(modBus, container);

        com.cybersicilian.exile_core.congruency.CongruencyInit.init(modBus);
        com.cybersicilian.exile_core.storage.StorageRegistry.init(modBus, container);
        com.cybersicilian.exile_core.storage.StockpileRegistry.init(modBus);
        com.cybersicilian.exile_core.crafting.CraftingRegistry.init(modBus);
        com.cybersicilian.exile_core.keep.KeptState.init(modBus);
        // The data tables a recipe viewer reads, shared with joining clients (viewer/ViewerTables).
        com.cybersicilian.exile_core.viewer.ViewerTables.init(modBus);
        com.cybersicilian.exile_core.viewer.ViewerTables.shareCore();

        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new com.cybersicilian.exile_core.gear.GearEvents());
        game.register(new VanillaXpRemoval());
        game.register(new WorkEvents());
        game.register(new CombatEvents());
        game.register(new SkillEffects());
        game.addListener((AddReloadListenerEvent e) -> {
            e.addListener(SkillXpTable.INSTANCE);
            e.addListener(FoodTable.INSTANCE);
            e.addListener(FurnitureTable.INSTANCE);
            e.addListener(SkillTable.SKILLS);
            e.addListener(SkillTable.BACKGROUNDS);
            e.addListener(SkillTable.FEATS);
        });
        game.addListener((RegisterCommandsEvent e) -> {
            ExileCommand.register(e.getDispatcher());
            SkillCommands.register(e.getDispatcher());
        });
        LOGGER.info("Exile Core loading");
    }
}
