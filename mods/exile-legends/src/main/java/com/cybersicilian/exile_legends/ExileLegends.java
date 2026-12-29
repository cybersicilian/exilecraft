package com.cybersicilian.exile_legends;

import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import com.cybersicilian.exile_legends.world.LegendsCommand;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/**
 * Exile Legends: the pack's living world, after the Living world tab of the design document (#153). It sits on
 * top of Exile Core, Commons and Frontier, reads their systems, and records what happens in one Chronicle.
 * Nothing in it ticks per block or per entity: features ride Commons' daily step, event hooks, or a one-time job
 * at world creation.
 */
@Mod(ExileLegends.MOD_ID)
public final class ExileLegends {
    public static final String MOD_ID = "exile_legends";
    public static final Logger LOG = LogUtils.getLogger();

    public ExileLegends(IEventBus modBus, ModContainer container) {
        com.cybersicilian.exile_commons.world.ServiceObjectives.register(
                (player, objective) -> com.cybersicilian.exile_legends.reeve.ReeveData.get(player.server).objectiveDone(objective));
        com.cybersicilian.exile_legends.hooks.HooksInit.init(modBus);
        com.cybersicilian.exile_core.api.ExileServices.installChronicle(com.cybersicilian.exile_legends.world.ChronicleRecord.INSTANCE);   // the History skill reads it
        com.cybersicilian.exile_legends.book.ChronicleBookInit.init(modBus);
        com.cybersicilian.exile_legends.memorial.MemorialInit.init(modBus);
        com.cybersicilian.exile_legends.storied.StoriedInit.init(modBus);
        com.cybersicilian.exile_legends.folk.FolkInit.init(modBus);
        com.cybersicilian.exile_legends.family.FamilyInit.init(modBus);
        com.cybersicilian.exile_legends.talk.TalkInit.init(modBus);
        com.cybersicilian.exile_legends.dead.DeadInit.init(modBus);
        com.cybersicilian.exile_legends.reeve.ReeveInit.init(modBus);
        com.cybersicilian.exile_legends.relief.ReliefHooks.init();
        com.cybersicilian.exile_legends.roads.RoadsInit.init(modBus);
        com.cybersicilian.exile_legends.calendar.CalendarHooks.init();   // Bellmorn opens each year in the Chronicle (docs/calendar.md)
        com.cybersicilian.exile_legends.roads.DeepCamps.init();   // the underground trader's camps (#1181)
        com.cybersicilian.exile_legends.raids.RaidsInit.init(modBus);
        com.cybersicilian.exile_legends.calling.CallingInit.init(modBus);
        com.cybersicilian.exile_legends.record.RecordInit.init(modBus);
        com.cybersicilian.exile_legends.realm.RealmInit.init(modBus);
        com.cybersicilian.exile_legends.story.StoryInit.init();   // undertakings in play (docs/exile-ai.md, #1660)
        com.cybersicilian.exile_legends.realm.law.HunterInit.init(modBus);   // the courts' bounty hunters (docs/crime/realm.md)
        com.cybersicilian.exile_legends.realm.toll.TollInit.init(modBus);   // toll posts on the roads (#1914)
        com.cybersicilian.exile_legends.thanok.ThanokInit.init(modBus);   // the Mines of Thanok: fee hearths, the rising (#2267)
        com.cybersicilian.exile_legends.vermin.VerminInit.init(modBus);
        com.cybersicilian.exile_legends.seep.SeepInit.init(modBus);
        com.cybersicilian.exile_legends.heat.HeatInit.init(modBus);
        com.cybersicilian.exile_legends.wanderers.WanderersInit.init(modBus);
        com.cybersicilian.exile_legends.emporium.HouseOfBoul.init(modBus);
        com.cybersicilian.exile_legends.emporium.EmporiumInit.init(modBus);   // Rhev Boul's Emporium (docs/emporium.md)
        com.cybersicilian.exile_legends.heirloom.HeirloomInit.init(modBus);   // found realm heirlooms with assembled sprites (#3286)
        com.cybersicilian.exile_legends.delve.DelveInit.init(modBus);   // the history's delves and their interiors (#2344)
        com.cybersicilian.exile_legends.haunt.HauntInit.init(modBus);   // Haunt Lanterns, omens and repeatable delve runs (#3240)
        com.cybersicilian.exile_legends.calendar.WinterGiants.init(modBus);   // seasonal winter giants per hemisphere (#3381)
        com.cybersicilian.exile_legends.nemesis.Nemeses.init(modBus);   // nemesis killers & Ledger Wanted page (#3376)

        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(ChronicleTemplates.INSTANCE));
        game.addListener((RegisterCommandsEvent e) -> LegendsCommand.register(e.getDispatcher()));
        LOG.info("Exile Legends loading");
    }
}
