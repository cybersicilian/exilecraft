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
 * multiplier, the room scanner, and the removal of vanilla XP (design bible, Exilecraft).
 */
@Mod(ExileCore.MODID)
public final class ExileCore {
    public static final String MODID = "exile_core";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileCore(IEventBus modBus, ModContainer container) {
        ExileAttachments.TYPES.register(modBus);
        com.cybersicilian.exile_core.progress.CreativeSections.init(modBus);
        com.cybersicilian.exile_core.net.TrialInbox.init(modBus);
        com.cybersicilian.exile_core.world.update.WorldUpdates.init(modBus);
        com.cybersicilian.exile_core.lore.LoreBooks.init(modBus);
        com.cybersicilian.exile_core.tongue.Hearing.init(modBus);   // Linguistics: who understands whom (docs/languages.md)
        com.cybersicilian.exile_core.history.History.init(modBus);   // the History skill and its timeline (docs/history-skill.md)
        com.cybersicilian.exile_core.history.LoreDrops.init(modBus);   // historians' lines on the loading screen (docs/history-skill.md)
        com.cybersicilian.exile_core.gear.BrokenGear.init(modBus);
        com.cybersicilian.exile_core.gear.OffhandActions.init();
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> { e.register(com.cybersicilian.exile_core.gear.GearGameTest.class); e.register(com.cybersicilian.exile_core.kit.StarterKitGameTest.class); e.register(com.cybersicilian.exile_core.food.campfire.BowDrillGameTest.class); e.register(com.cybersicilian.exile_core.storage.PackAnimalGameTest.class); e.register(com.cybersicilian.exile_core.body.continence.ContinenceGameTest.class); e.register(com.cybersicilian.exile_core.power.PowerGameTest.class); e.register(com.cybersicilian.exile_core.vanity.VanityGameTest.class); });
        Alchemy.init(modBus);
        com.cybersicilian.exile_core.pottery.PotteryRegistry.init(modBus);
        com.cybersicilian.exile_core.cosmetics.HeadMugs.init(modBus);
        com.cybersicilian.exile_core.work.WorkRegistry.init(modBus);
        com.cybersicilian.exile_core.lumber.LumberRegistry.init(modBus);
        com.cybersicilian.exile_core.dressing.DressingRegistry.init(modBus);   // the ore ladder's hand and crank rungs (#2336)
        com.cybersicilian.exile_core.quern.QuernRegistry.init(modBus);   // the grain ladder's crank rung (#2331)
        com.cybersicilian.exile_core.stock.StockRegistry.init(modBus);   // the metal stock ladder's hand and crank rungs (#2337)
        com.cybersicilian.exile_core.rockhound.Specimens.init(modBus);
        com.cybersicilian.exile_core.rockhound.OreSamples.init(modBus);   // surface ore samples over shallow veins (#792)
        com.cybersicilian.exile_core.cyber.Cyberspace.init(modBus);   // the Cyberspace store and the neural jack (#2375)
        com.cybersicilian.exile_core.holder.Holders.init(modBus);   // one-kind holders that keep each thing whole (docs/holders.md)
        com.cybersicilian.exile_core.skills.ChestFinds.init(modBus);
        com.cybersicilian.exile_core.lore.TreatiseFinds.init(modBus); // treatises in their act's chests (#2926)
        com.cybersicilian.exile_core.skills.SkillLevels.init(modBus);   // bonus skill levels from gear, past 99
        com.cybersicilian.exile_core.skills.SkillStats.init(modBus);    // direct skill stats & system hooks across entities
        com.cybersicilian.exile_core.smelting.SmeltingRegistry.init(modBus);
        com.cybersicilian.exile_core.heat.PyrrhiumCoil.init(modBus);   // fuel-free heat as a ring of coils (#448)
        if (FMLEnvironment.dist == Dist.CLIENT) ExileClient.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.gear.client.BrokenClient.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.client.motion.MotionClient.init(modBus, container);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.adrenaline.client.AdrenalineClient.init(modBus);
        JevSetup.init(modBus, container);
        com.cybersicilian.exile_core.matter.MaterialBlocks.init();
        com.cybersicilian.exile_core.sim.SimSetup.init(container);
        com.cybersicilian.exile_core.ledger.Ledger.init(modBus);
        com.cybersicilian.exile_core.geo.GeoFrames.init(modBus);   // places as latitude, longitude, altitude
        com.cybersicilian.exile_core.sky.LocalSky.init();   // the sun where you stand (docs/sky.md)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.geo.client.GeoClient.init();
        com.cybersicilian.exile_core.cue.Cue.init(modBus);
        com.cybersicilian.exile_core.stoneworks.StoneRegistry.init(modBus);   // the stone ladder's hand and crank rungs (#2335)
        com.cybersicilian.exile_core.house.Houses.init();
        com.cybersicilian.exile_core.house.Buildings.init();   // what building you stand in and whose, for the location tag
        com.cybersicilian.exile_core.world.CoreRoomTraits.init();   // what grow, clean and cold rooms add to a room's traits
        com.cybersicilian.exile_core.house.RoomCards.init();   // the room you stand in, its owner and uses, for the room panel
        com.cybersicilian.exile_core.house.Sleep.init();
        com.cybersicilian.exile_core.body.Grime.init(modBus);
        com.cybersicilian.exile_core.storage.nearby.NearbyStorage.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.ledger.client.LedgerClient.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.ui.client.creative.CreativeTabList.init();   // every creative tab in one list
        BodyInit.init(modBus, container);
        com.cybersicilian.exile_core.body.continence.ExileContinence.init(modBus);
        com.cybersicilian.exile_core.body.Needs.init();
        com.cybersicilian.exile_core.body.BodyTemperature.init();   // chill and heat: docs/body-temperature.md
        com.cybersicilian.exile_core.forms.Forms.init(modBus);   // werewolf, vampire, lich and their trees
        com.cybersicilian.exile_core.agility.Agility.init(modBus, container);
        com.cybersicilian.exile_core.survey.Survey.init(modBus, container);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(com.cybersicilian.exile_core.survey.MovementAndSicknessGameTest.class);
            e.register(com.cybersicilian.exile_core.survey.InstrumentReadingsGameTest.class);
        });
        com.cybersicilian.exile_core.implant.ImplantInit.init(modBus, container);
        com.cybersicilian.exile_core.adrenaline.Adrenaline.init(modBus);
        com.cybersicilian.exile_core.skills.Bravery.init(modBus);   // steadies the view in a fight
        com.cybersicilian.exile_core.skills.Senses.init(modBus);   // Navigation and Self Awareness sharpen the HUD
        com.cybersicilian.exile_core.skills.Precision.init(modBus);   // Precision: how exactly figures read
        com.cybersicilian.exile_core.naming.NameTags.init(modBus);
        com.cybersicilian.exile_core.character.Characters.init(modBus, container);   // sleepers and character creation (docs/characters.md)
        com.cybersicilian.exile_core.company.Fellows.init(modBus, container);   // parties, houses, the rubber band (docs/companies.md)
        com.cybersicilian.exile_core.strike.StrikeConfig.register(container);   // nukes.claims: claimed ground in a crater (#3401)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.character.client.CharacterClient.init(modBus);
        com.cybersicilian.exile_core.lockpick.Lockpick.init(modBus);   // locks and picks (#1431)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.naming.client.NameTagScreen.install();
        com.cybersicilian.exile_core.killcam.KillCams.init(modBus);
        com.cybersicilian.exile_core.bossfight.BossFights.init(modBus);   // respawn waits and wipes in boss fights
        com.cybersicilian.exile_core.scene.Scenes.init(modBus);
        com.cybersicilian.exile_core.music.StorySilence.init(modBus);   // the night after the Warden (#1256)
        com.cybersicilian.exile_core.research.ResearchKits.init(modBus);   // one research kit per act, for Manifold's lab (#1145)
        com.cybersicilian.exile_core.music.BiomeDiscs.init(modBus);   // biome music discs, recorded on a wax disc (#1181)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.scene.client.Cinematics.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.scene.client.SceneClient.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.killcam.client.KillCamClient.init(container);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.client.optional.OptionalParts.init(container);   // soundtrack and DH switches
        com.cybersicilian.exile_core.credits.Credits.init(modBus);   // the credits page after the ending (#1257)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.credits.client.CreditsScreen.register();
        com.cybersicilian.exile_core.stamina.Stamina.init(modBus);
        com.cybersicilian.exile_core.food.SureFoot.init(modBus);
        com.cybersicilian.exile_core.inventory.ExileInventory.init(modBus);
        com.cybersicilian.exile_core.vehicle.HoldMenu.init(modBus);   // a vehicle's hold, limited by weight (vehicle/Loads)
        com.cybersicilian.exile_core.vehicle.WorkHeads.init(modBus);   // industrial vehicle work heads: loader/excavator buckets, dump bed (#3071)
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                e.register(com.cybersicilian.exile_core.vehicle.VehicleWorkHeadsGameTest.class));
        com.cybersicilian.exile_core.accessory.AccessoryRegistry.init(modBus);
        com.cybersicilian.exile_core.gadget.Gadgets.init(modBus);   // wings, jetpacks, grappling hooks
        com.cybersicilian.exile_core.trinket.Pieces.init(modBus);   // sixteen worn pieces after other games' accessories
        com.cybersicilian.exile_core.purse.Purse.init(modBus);
        com.cybersicilian.exile_core.shop.PriceSlip.init(modBus);   // price slips carried between towns (#2125)
        com.cybersicilian.exile_core.pickpocket.Pickpocket.init(modBus);   // pickpocketing (#1430)
        com.cybersicilian.exile_core.explosive.Explosives.init(modBus);   // thrown charges, Terraria's spread (docs/explosives.md)
        com.cybersicilian.exile_core.crime.CrimeItems.init(modBus);   // firebomb, fuse trail, plunder sack (#1552)
        com.cybersicilian.exile_core.mine.DeepMine.init(modBus);   // firedamp, the canary, the Davy lamp, cave-ins (#321)
        if (FMLEnvironment.dist == Dist.CLIENT && net.neoforged.fml.ModList.get().isLoaded("geckolib"))
            com.cybersicilian.exile_core.remodel.client.RemodelClient.init(modBus);   // other mods' mobs on our models (docs/creatures.md)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.pickpocket.client.PocketClient.init();
        com.cybersicilian.exile_core.vanity.Vanity.init(modBus);
        com.cybersicilian.exile_core.resist.Resistances.init(modBus);   // what clothes and armour resist (docs/resistances.md)
        com.cybersicilian.exile_core.paint.Paints.init(modBus);   // paint on any placed block (#1555)
        com.cybersicilian.exile_core.loot.ActAtLeast.register(modBus);   // mob drops by act (#127)
        com.cybersicilian.exile_core.loot.FieldFinds.init(modBus);
        com.cybersicilian.exile_core.loot.find.Finds.init(modBus);   // structures' loot as finds, take-only and per player (docs/loot-finds.md)
        com.cybersicilian.exile_core.artefact.Artefacts.init(modBus);   // one-per-server weapons (#2485)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.artefact.client.ArtefactTooltip.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.purse.client.PurseClient.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.itemtext.ItemTextClient.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.itemtext.ItemSubtitles.init();
        // Health, stamina and mana grow from vessels and gear, never from levels (Ian, 2026-12-09).
        com.cybersicilian.exile_core.vitals.Vitals.init(modBus);
        // Spell foci (#3565): off-hand spell power by act.
        com.cybersicilian.exile_core.compat.irons.focus.SpellFoci.init(modBus);
        com.cybersicilian.exile_core.body.ExileBody.setLimbBonusSource(com.cybersicilian.exile_core.vitals.Vitals::limbBonus);
        ExileCompat.init(modBus);
        com.cybersicilian.exile_core.spellcraft.Spellcraft.init(modBus);
        com.cybersicilian.exile_core.skills.Fishing.init(modBus);
        com.cybersicilian.exile_core.food.ExileFood.init(modBus);
        com.cybersicilian.exile_core.hints.ExileHints.init(modBus, container);
        com.cybersicilian.exile_core.recipes.Met.init(modBus);
        com.cybersicilian.exile_core.recipes.found.Found.init(modBus);
        com.cybersicilian.exile_core.kit.StarterKits.init(modBus);
        com.cybersicilian.exile_core.power.ExilePower.init(modBus, container);
        com.cybersicilian.exile_core.budget.StateCensus.init();
        com.cybersicilian.exile_core.wiring.Wiring.init(modBus);
        com.cybersicilian.exile_core.budget.DfuCacheTrim.init();
        com.cybersicilian.exile_core.budget.TemplateExpiry.init();
        com.cybersicilian.exile_core.budget.SpawnPregen.init();
        com.cybersicilian.exile_core.world.gen.ParallelSteps.init(container);   // chunk steps on all workers (#1317)
        com.cybersicilian.exile_core.world.prep.PrepLifecycle.init();   // world making as stages, for the loading screen
        if (FMLEnvironment.dist == Dist.CLIENT) {
            try {
                com.cybersicilian.exile_core.world.prep.PrepLog.install();   // the server's latest line, for the loading screen
            } catch (LinkageError ex) { // no log4j-core to hook: the screen just goes without the line
                LOGGER.warn("World prep: can't follow the log ({})", ex.toString());
            }
        }
        com.cybersicilian.exile_core.critters.Gilding.init(modBus, container);
        com.cybersicilian.exile_core.progress.ProgressTriggers.init(modBus);   // also the act card and the tab sidecars
        com.cybersicilian.exile_core.progress.TreeIcons.init(modBus);   // emblem items: tree icons of formed machines with no item
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.cybersicilian.exile_core.progress.client.ActCardClient.init();
            com.cybersicilian.exile_core.progress.client.ActFogClient.init();
        }
        com.cybersicilian.exile_core.automata.Automata.init(modBus);
        com.cybersicilian.exile_core.gear.ChargeCells.init(modBus);   // charge cells, the third ammunition (#1173)

        com.cybersicilian.exile_core.congruency.CongruencyInit.init(modBus);
        com.cybersicilian.exile_core.storage.StorageRegistry.init(modBus, container);
        com.cybersicilian.exile_core.defense.DefenseRegistry.init(modBus);
        com.cybersicilian.exile_core.storage.StockpileRegistry.init(modBus);
        com.cybersicilian.exile_core.multiblock.MultiblockRegistry.init(modBus);
        com.cybersicilian.exile_core.multiblock.installation.InstallationParts.init(modBus);
        com.cybersicilian.exile_core.crafting.CraftingRegistry.init(modBus);
        com.cybersicilian.exile_core.ui.board.BoardRelay.init(modBus);   // world boards seen by the players around
        com.cybersicilian.exile_core.workshop.Workshops.init(modBus);
        com.cybersicilian.exile_core.crafting.AssemblyKits.init(modBus);   // half-built tier parts (gtnh.json)
        com.cybersicilian.exile_core.chemistry.FantasyElements.init(modBus);
        com.cybersicilian.exile_core.chemistry.ShardBath.init(modBus);   // doped shards (#1123)
        com.cybersicilian.exile_core.chemistry.SaltLine.init(modBus);
        com.cybersicilian.exile_core.chemistry.ChemistsChart.init(modBus);
        com.cybersicilian.exile_core.keep.KeptState.init(modBus);
        com.cybersicilian.exile_core.world.FiniteWorld.init(modBus);
        com.cybersicilian.exile_core.world.WorldlyVessels.init(modBus);
        // The data tables a recipe viewer reads, shared with joining clients (viewer/ViewerTables).
        com.cybersicilian.exile_core.viewer.ViewerTables.init(modBus);
        com.cybersicilian.exile_core.viewer.ViewerTables.shareCore();
        com.cybersicilian.exile_core.hunt.HuntTrophies.init(modBus);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(com.cybersicilian.exile_core.hunt.HuntTrophyGameTest.class));
        com.cybersicilian.exile_core.world.weather.WeatherHazards.init(modBus);
        com.cybersicilian.exile_core.compat.resonance.ResonanceNames.init(modBus);
        // Paragliders' Zelda names renamed for the pack; a top pack, since ParCool's ordering puts Core before it.
        com.cybersicilian.exile_core.compat.TopPacks.register(modBus, "paraglider_names", "Exile: Paragliders' names");
        // Switches run on power (#405): every mod's text says power, not redstone signal (tools/lang/power_words.py, #1352).
        com.cybersicilian.exile_core.compat.TopPacks.register(modBus, "power_words", "Exile: Signals and Power");
        // One name, one thing (#1622): where two mods named different things alike, one is renamed.
        com.cybersicilian.exile_core.compat.TopPacks.register(modBus, "one_name", "Exile: one name, one thing");
        // Ores drawn as their minerals (2026-12-09): one overlay per ore over every host rock (tools/textures/ore_models.py).
        com.cybersicilian.exile_core.compat.TopPacks.register(modBus, "ore_look", "Exile: ores drawn as their minerals");
        // Other mods' blocks in the pack's look (#917, #958): textures block_faces.py writes for Create, Steam 'n' Rails
        // and Bells & Whistles, so they win over those mods' own whatever the load order.
        com.cybersicilian.exile_core.compat.TopPacks.register(modBus, "mod_look", "Exile: other mods' blocks in the pack's look");
        com.cybersicilian.exile_core.bestiary.BestiaryInit.init(modBus, container);

        com.cybersicilian.exile_core.combat.CombatInit.init(modBus, container);
        com.cybersicilian.exile_core.pollution.PollutionRegistry.init(modBus, container);
        com.cybersicilian.exile_core.boost.MachineBoosts.init(modBus);   // drive shards and echo cores (#1116)
        com.cybersicilian.exile_core.technique.Techniques.init(modBus);   // timed player animations (#1457)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.technique.client.TechniqueClient.init();
        com.cybersicilian.exile_core.calendar.WorldCalendar.init(modBus);   // the reckoning of the Fall (docs/calendar.md)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.calendar.client.CalendarTooltip.init();
        com.cybersicilian.exile_core.stealth.Stealth.init(modBus);   // the real Sight and the Rogue's Stealth (#1429)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.stealth.client.StealthClient.init(modBus);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(com.cybersicilian.exile_core.stealth.StealthGameTest.class));

        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new com.cybersicilian.exile_core.gear.GearEvents());
        game.register(new com.cybersicilian.exile_core.gear.KitSwap());   // kit swap at an armour stand, #2192
        game.register(new com.cybersicilian.exile_core.gear.NoArmor());
        game.register(new com.cybersicilian.exile_core.gear.WornPlacement());
        game.register(new VanillaXpRemoval());
        game.register(new WorkEvents());
        game.register(new com.cybersicilian.exile_core.event.GiantTrees()); // giant trees pay per tree (#71)
        game.register(new com.cybersicilian.exile_core.event.HarvestEvents());
        game.register(new CombatEvents());
        game.register(new com.cybersicilian.exile_core.event.SkillActs());
        game.register(new com.cybersicilian.exile_core.combat.Warband());
        game.register(new com.cybersicilian.exile_core.event.NicheActs());
        game.register(new com.cybersicilian.exile_core.event.NicheTicks());
        game.register(new com.cybersicilian.exile_core.event.NicheMakes());
        game.register(new com.cybersicilian.exile_core.event.NicheMods());
        com.cybersicilian.exile_core.event.CrimeActs.init(game);   // the crime skills that need no law (#1501)
        game.register(new SkillEffects());
        game.register(new com.cybersicilian.exile_core.skills.SkillPassives());
        game.register(new com.cybersicilian.exile_core.skills.SettlePerks());   // Settle perk verbs (#98)
        game.register(new com.cybersicilian.exile_core.skills.Affinities());   // docs/progression/skills-niche-9.md
        game.register(new com.cybersicilian.exile_core.skills.Hardiness());
        game.register(new com.cybersicilian.exile_core.skills.Footing());
        com.cybersicilian.exile_core.skills.superskill.SuperPerks.init(game);   // docs/progression/superskills.md
        com.cybersicilian.exile_core.world.DimensionLocks.init(game);
        com.cybersicilian.exile_core.event.MobLevels.init(game);
        com.cybersicilian.exile_core.event.MobStages.init(game);   // young by level, grown later (#2497)
        com.cybersicilian.exile_core.event.ActUses.init(game);   // riding and calling held in an act (#2497)
        com.cybersicilian.exile_core.progress.StepLocks.init(game);   // the core route's locks (tools/stages/spine.json)
        com.cybersicilian.exile_core.skills.WarriorPerks.init();   // Warrior perks by weapon kind (#98)
        com.cybersicilian.exile_core.skills.SentinelPerks.init();   // Sentinel perks: shield, plate, guarding (#98)
        com.cybersicilian.exile_core.skills.MiningPerks.init();   // Mining hand perks: stairs, cut stone, tap test (#98)
        com.cybersicilian.exile_core.skills.ArcheryPerks.init();   // Archery hit perks: headshots, snares (#2421)
        com.cybersicilian.exile_core.combat.RangedAim.init(modBus);   // ranged shots stray until their skill is levelled (Abiotic Factor)
        com.cybersicilian.exile_core.skills.ArcheryVolleys.init();   // Archery loose perks: Piercing, Rain, Stormfront (#2421)
        com.cybersicilian.exile_core.skills.GunneryPerks.init();   // Gunnery hit perks: Point Blank, Crippling Shot (#2421)
        com.cybersicilian.exile_core.skills.MishapPerks.init();   // Falling, Bomb Squad, Cursed, Getting Ambushed perks (#2421)
        com.cybersicilian.exile_core.skills.GritPerks.init();   // Haymaker, Witching Hour, Last Legs perks (#2421)
        com.cybersicilian.exile_core.skills.LastStandPerks.init();   // Live to Run Again, Not Today (#2421)
        com.cybersicilian.exile_core.skills.StreetPerks.init();   // Breaststroke, Bad Omen, Brick, Scritches (#2421)
        com.cybersicilian.exile_core.skills.StillnessPerks.init();   // Standing Still: Steady, Coiled, Immovable Object (#2421)
        com.cybersicilian.exile_core.skills.RestPerks.init();   // Break Fast, Light Feet, Walk It Off, Cannonball, Catnap, Well Rested (#2421)
        com.cybersicilian.exile_core.skills.MovePerks.init();   // Pounce, Bounce, Barge, Kick Up Dust, Distraction, Trail Gone Cold (#2421)
        com.cybersicilian.exile_core.skills.NightPerks.init();   // Phantom Bait, Zombie Walk, Frostbite, Frosted Breath, Deep Dweller (#2421)
        com.cybersicilian.exile_core.skills.WildPerks.init();   // Eye of the Storm, Static, Gills, Wolf Kin, Hamstring, Bull, Warning Shot (#2421)
        com.cybersicilian.exile_core.skills.HazardPerks.init();   // Overload, Arc, Splash Back, Pitted, Forged, Trailblazer, Venomous, Wash It Off, Hot Touch (#2421)
        com.cybersicilian.exile_core.skills.KnockaboutPerks.init();   // Drain, Mole, Hexed Ground, Clang (#2421)
        com.cybersicilian.exile_core.skills.BruntPerks.init();   // Still Standing, Pass It On, Relay, Ride Down (#2421)
        com.cybersicilian.exile_core.skills.LieLowPerks.init();   // Cling, Snow Angel, Impale, Rain Dance (#2421)
        com.cybersicilian.exile_core.skills.ChasePerks.init();   // Not the Fastest, Waiting Game (#2421)
        com.cybersicilian.exile_core.skills.WerewolfPerks.init();   // beast shape: Claws, Shrug It Off, Moonlit Mending, Undying Beast (#2421)
        com.cybersicilian.exile_core.skills.VampirePerks.init();   // Mesmerize, Hemorrhage, Sanguine Tide, Lord of Night (#2421)
        com.cybersicilian.exile_core.skills.RecoveryPerks.init();   // Put Your Feet Up, Scab Over, Walk It Off, Warm Blood, Back for More (#2421)
        com.cybersicilian.exile_core.skills.TidyPerks.init();   // Dust Off (#2421)
        com.cybersicilian.exile_core.skills.MannersPerks.init();   // Belch, Doff, Doorbell (#2421)
        com.cybersicilian.exile_core.skills.ThrownStones.init();   // a dropped stone: Pebble Drop, Distraction (#2421)
        com.cybersicilian.exile_core.skills.LichPerks.init();   // Lich: Chill Touch, necromancy, dread (#2421)
        com.cybersicilian.exile_core.skills.ResiliencePerks.init();   // Resilience: Callus (#2421)
        com.cybersicilian.exile_core.skills.FirePerks.init();   // on fire: Pat It Out, Flare, Stop Drop and Roll (#2421)
        com.cybersicilian.exile_core.skills.OddJobPerks.init();   // Strong Stomach, Shiny (#2421)
        com.cybersicilian.exile_core.skills.BodyPerks.init();   // Lungful, Already Dead, Bleed It Out (#2421)
        com.cybersicilian.exile_core.skills.EngineeringPerks.init();   // Insulation (#2421)
        com.cybersicilian.exile_core.skills.KnackPerks.init();   // Cut Loose, Stalactite Drop, Swatter, Down the Collar (#2421)
        com.cybersicilian.exile_core.skills.TouchPerks.init();   // empty hand on an ally or TNT: breath, poison, Hot Potato (#2421)
        com.cybersicilian.exile_core.skills.StealthPerks.init();   // Quiet Gate, In Character, Play Dead (#2421)
        com.cybersicilian.exile_core.skills.LoggingPerks.init();  // Logging hand perks: bark, timber, limbing (#2421)
        com.cybersicilian.exile_core.skills.ArcanaPerks.init();   // Arcana: hum, tingle, grounding, resonant soul, charged strike, pick early, resonant coupling, living tome (#2421)
        com.cybersicilian.exile_core.skills.ChannelingPerks.init();   // Channeling: spillover, bank shot, staff parry, trade cards, next card, field shuffle (#2421)
        com.cybersicilian.exile_core.food.CookingPerks.init();   // Cooking: big pot, remedy cook, banquet (#2421)
        com.cybersicilian.exile_core.skills.superskill.IndustrialistPerks.init();   // Industrialist: spoil heap (#2421)
        com.cybersicilian.exile_core.skills.EnchantingPerks.init();   // Enchanting: lift, break curse, reroll (#2421)
        com.cybersicilian.exile_core.skills.ThrowPerks.init();   // Throwing: Hobble, Ricochet, Tether, Thunderspear, Volley Throw (#2421)
        com.cybersicilian.exile_core.skills.ThrowReturn.init();   // Throwing Edge, Quick Catch, Twin Throw (#2421)
        com.cybersicilian.exile_core.skills.SentinelGuard.init();   // Sentinel: Interpose, Thin Line, Drag to Safety, Dead Weight (#2421)
        com.cybersicilian.exile_core.skills.ChannelPerks.init();   // Channeling: Echo (#2421)
        com.cybersicilian.exile_core.skills.HugLickPerks.init();   // Hugging and Licking (#2421)
        com.cybersicilian.exile_core.skills.SeedSpitting.init();   // Seed Spitting: the spit and its perks (#2421)
        com.cybersicilian.exile_core.skills.HelmPerks.init();   // Helm: Steady Deck, Man Overboard, Dark Running (#2421)
        com.cybersicilian.exile_core.skills.CompanionPerks.init();   // Riding Bond, Petting Pack Leader and Emotional Support (#2421)
        com.cybersicilian.exile_core.skills.WaterPerks.init();   // Undertow, Pop the Cork, Tremor (#2421)
        com.cybersicilian.exile_core.skills.FarmPerks.init();   // Farming: Shake the Tree, Tree Sense (#2421)
        com.cybersicilian.exile_core.skills.ForagePerks.init();     // Foraging: Poultice, Off the Land (#2421)
        com.cybersicilian.exile_core.skills.HusbandryPerks.init();  // Husbandry: Rotational Grazing, Pollination Routes (#2421)
        com.cybersicilian.exile_core.skills.TradePerks.init();      // Trade: Sharp Eye fair-price tooltip (#1818)
        com.cybersicilian.exile_core.skills.HuntingPerks.init();    // Hunting: Trophy Score inspection (#1818)
        com.cybersicilian.exile_core.skills.FightSync.init(modBus);   // client-side fight perks: Arc Shot, Quick Draw, Field of Fire (#2421)
        com.cybersicilian.exile_core.reading.ReadingPerks.init(modBus);   // Reading: Bookmark, Read Aloud, Squint, Fine Hand (#2421)
        com.cybersicilian.exile_core.skills.PerkHooks.init(modBus);   // make and odd-jobs perk verbs (#1819, #1821)
        com.cybersicilian.exile_core.skills.NavigationPerks.init(modBus);   // Navigation: the compass card's marks (#2421)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.skills.client.FightClient.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.reading.client.Bookmarks.init();   // Reading's Bookmark (#2421)
        com.cybersicilian.exile_core.compat.guns.Firearms.init();
        if (net.neoforged.fml.ModList.get().isLoaded("ntgl")) com.cybersicilian.exile_core.compat.guns.NtglPerks.init();   // Gunnery: Snap Shot, Fan the Hammer, Last Round, Backblast (#2421)
        if (net.neoforged.fml.ModList.get().isLoaded("ntgl")) com.cybersicilian.exile_core.compat.guns.NtglGunsmithing.init();   // Gunsmithing: Suppressor, Percussion Lock (#2421)
        if (net.neoforged.fml.ModList.get().isLoaded("irons_artifice")) {
            com.cybersicilian.exile_core.compat.guns.IronsArmsTurret.init();   // the musket turret's shot (#478)
            com.cybersicilian.exile_core.compat.guns.IronsPerks.init();
            com.cybersicilian.exile_core.compat.guns.IronsArmsAmmo.init();   // shots follow the powder grade (#986)
        }
        com.cybersicilian.exile_core.skills.SapperPerks.init();      // Siegecraft: Breaching Charge, Defuse, Undermine (#2421)
        com.cybersicilian.exile_core.skills.SiegePerks.init();       // Siegecraft: Priority, Ammo Chain (#2421)
        com.cybersicilian.exile_core.skills.ConstructPerks.init();   // Summoning: Formation, Rewind, Spotter (#2421)
        com.cybersicilian.exile_core.skills.WardThreshold.init();    // Warding: Threshold, Warded Rest (#2421)
        com.cybersicilian.exile_core.skills.SoothePerks.init();      // Warding: Soothe calms Resonance hallucinations (#2421)
        com.cybersicilian.exile_core.skills.ArmourPadding.init();   // Smithing: Padding (#2421)
        com.cybersicilian.exile_core.skills.ConstructWhistle.init();   // Summoning: Whistle (#2421)
        com.cybersicilian.exile_core.skills.CurseSight.init();         // Enchanting: Read Curse (#2421)
        com.cybersicilian.exile_core.skills.HexWard.init();            // Enchanting: Hex Ward (#2421)
        com.cybersicilian.exile_core.alchemy.BottleTraps.init();        // Alchemy: Bottle Traps (#2421)
        com.cybersicilian.exile_core.alchemy.Fumigation.init();         // Alchemy: Fumigation (#2421)
        com.cybersicilian.exile_core.skills.ScentPerks.init();   // Hunting: Wind Sense, Hide (#2421)
        com.cybersicilian.exile_core.skills.ChartPerks.init();   // Exploration: Triangulate, Cartographer Royal, Star Reader (#2421)
        com.cybersicilian.exile_core.skills.LorePerks.init();    // Exploration: Monster Lore, Calls and Lures (#2421)
        com.cybersicilian.exile_core.skills.FireworkPerks.init();   // Pyrotechnics: Scatter, Homing Rocket (#2421)
        com.cybersicilian.exile_core.skills.UnseenPerks.init();   // Vanish, Tail, Just a Barrel, Cave Ears (#2421)
        com.cybersicilian.exile_core.skills.StormPerks.init();   // Thunderclap, Charged Up, Lightning Rod (#2421)
        com.cybersicilian.exile_core.skills.QuirkPerks.init();   // Allergies, Trinket, Sour Blood, Scream, Moss, Spit It Out, Mirror Curse, I Knew It (#2421)
        com.cybersicilian.exile_core.skills.FieldPerks.init();   // Hoglin Calm, Brute Respect, Hide in the Herd, Hush, Disaster Magnet, Trip, Packed Snow, Dew Trap (#2421)
        com.cybersicilian.exile_core.skills.HornPerks.init();   // Performance songs by goat horn call (#2421)
        com.cybersicilian.exile_core.skills.WardPerks.init();   // Warding: Second Breath, Sanctuary, Last Stand (#2421)
        com.cybersicilian.exile_core.skills.ArmsPerks.init();   // Summoning Baton Mark, Swap, Salvage; Gunnery Suppress, Through and Through, Shell Shock; Counter Battery (#2421)
        com.cybersicilian.exile_core.skills.ArcheryMarks.init();   // Archery: Hunter's Mark, Split Shot, Net Arrows (#2421)
        com.cybersicilian.exile_core.skills.Servants.init();   // the raised dead and thralls (#2421)
        com.cybersicilian.exile_core.skills.LichSouls.init();   // Lich: Reap, Soul Lantern, Soul Shield, Soul Storm (#2421)
        com.cybersicilian.exile_core.skills.WerewolfHunt.init();   // Werewolf: Scent Trail, Pounce, Run Them Down, Moonsworn, Lord of the Hunt, Silverscar (#2421)
        com.cybersicilian.exile_core.skills.WardBonds.init();   // Warding: Lifeline, Aegis Ward, Spell Ward, Rekindle, Tourniquet (#2421)
        com.cybersicilian.exile_core.skills.GunneryRest.init();   // Gunnery: Rest, One Shot (#2421)
        com.cybersicilian.exile_core.skills.TrackPerks.init();   // Hunting: Spoor; Archery: Smoke Arrows (#2421)
        com.cybersicilian.exile_core.skills.HandyPerks.init();   // Pie Face, Tame the Blaze, Blow It Back, Mend in Passing (#2421)
        com.cybersicilian.exile_core.skills.ArcheryDraw.init();   // Archery: Deadeye, Barrage (#2421)
        com.cybersicilian.exile_core.skills.CompanyPerks.init();   // Toast, Pied Piper, Pass It On (#2421)
        com.cybersicilian.exile_core.skills.GlidePerks.init();   // Gliding: Barrel Roll, Strafe, Dive Bomb, Slipstream (#2421)
        com.cybersicilian.exile_core.skills.TrickPerks.init();   // Gentle Touch, Boomerang Brim, Finale, Tip Over (#2421)
        com.cybersicilian.exile_core.skills.SkinPerks.init();   // Wash Off, Hard Head, Glow, Hear It Tick (#2421)
        com.cybersicilian.exile_core.skills.SocialUnlocks.init();   // Social's unlocks and Warm Welcome (#2104)
        com.cybersicilian.exile_core.skills.Overachiever.init();   // Valedictorian's mark on the tab list (#2104)
        com.cybersicilian.exile_core.skills.SocialFieldPerks.init();   // Tag Team, Never Alone, Arcane Mending, Hold Your Nose, Litter Pick, Trench Legs (#2421)
        com.cybersicilian.exile_core.skills.SensePerks.init();   // Gossan, Clay Nose, Geode Sense, Nose for It, Light Fingers (#2421)
        com.cybersicilian.exile_core.skills.HandfulPerks.init();   // Bulk Deal, Gold Standard, Molt, Dirty Fighting, Window Work (#2421)
        com.cybersicilian.exile_core.skills.OddmentPerks.init();   // Jury Rig, Cutting, Brain Freeze, Coffee Run (#2421)
        com.cybersicilian.exile_core.skills.WarriorMoves.init();   // Sunder, Drop Strike, Earthsplitter, Swordsaint, Mounted, Stink Bomb (#2421)
        com.cybersicilian.exile_core.skills.AlongsidePerks.init();   // Watch Your Back, Safety Catch, Nap in Transit, Flying V (#2421)
        com.cybersicilian.exile_core.skills.NoticePerks.init();   // Ember Eyes, Signal Boost, Wash Out, Good Catch (#2421)
        com.cybersicilian.exile_core.skills.HungerPerks.init();   // Grumbling, Pity, Wet Rag (#2421)
        com.cybersicilian.exile_core.skills.DigPerks.init();   // Backfill, Sinkhole (#2421)
        com.cybersicilian.exile_core.skills.HearthPerks.init();   // Bank the Fire, Slab Split (#2421)
        game.addListener((AddReloadListenerEvent e) -> {
            e.addListener(SkillXpTable.INSTANCE);
            e.addListener(com.cybersicilian.exile_core.data.ActXpTable.INSTANCE);
            e.addListener(FoodTable.INSTANCE);
            e.addListener(FurnitureTable.INSTANCE);
            e.addListener(com.cybersicilian.exile_core.world.CleanRooms.INSTANCE);
            e.addListener(SkillTable.SKILLS);
            e.addListener(SkillTable.BACKGROUNDS);
            e.addListener(SkillTable.FEATS);
            e.addListener(com.cybersicilian.exile_core.world.decor.DecorPalettes.INSTANCE);   // structure decor (#602)
            e.addListener(com.cybersicilian.exile_core.naming.PeopleNames.INSTANCE);   // every people's names (docs/naming.md)
            e.addListener(com.cybersicilian.exile_core.heat.BlockHeat.INSTANCE);   // block ignite and melt points (#3227)
        });
        game.addListener((net.neoforged.neoforge.event.TagsUpdatedEvent e) -> com.cybersicilian.exile_core.heat.BlockHeat.tagsChanged());
        game.addListener((net.neoforged.neoforge.event.TagsUpdatedEvent e) -> FurnitureTable.INSTANCE.tagsChanged());
        game.addListener((RegisterCommandsEvent e) -> {
            ExileCommand.register(e.getDispatcher());
            SkillCommands.register(e.getDispatcher());
        });
        LOGGER.info("Exile Core loading");
    }
}
