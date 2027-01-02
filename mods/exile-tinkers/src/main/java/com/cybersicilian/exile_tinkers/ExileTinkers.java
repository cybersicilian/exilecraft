package com.cybersicilian.exile_tinkers;

import com.cybersicilian.exile_tinkers.bridge.AccessoryCategory;
import com.cybersicilian.exile_tinkers.bridge.ApothBridge;
import com.cybersicilian.exile_tinkers.bridge.BridgeTables;
import com.cybersicilian.exile_tinkers.bridge.ResonanceCosts;
import com.cybersicilian.exile_tinkers.compat.FoundryBreakers;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Exile Tinkers: the pack's gear layer. Every tool, weapon and armor piece is a Tinkers' Construct build; Apotheosis
 * adds rarity, affixes and gems on top. This mod holds the seam between the two (package {@code bridge}), the pack's
 * own tool types and modifiers, and the Frontier hook that lets Nether-metal heads cut Foundry stone.
 */
@Mod(ExileTinkers.MODID)
public final class ExileTinkers {
    public static final String MODID = "exile_tinkers";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileTinkers(IEventBus modBus, ModContainer container) {
        TinkersItems.register(modBus);
        com.cybersicilian.exile_tinkers.artefact.summon.Summons.register(modBus);
        com.cybersicilian.exile_tinkers.recipes.ModifierCrystalIngredient.register(modBus);
        com.cybersicilian.exile_core.greenhouse.BioticGear.install(new GrownGear());
        com.cybersicilian.exile_tinkers.classtools.ClassTools.register(modBus);   // the class tools' verbs (#542)
        com.cybersicilian.exile_tinkers.vessel.Vessels.register(modBus);   // wands and staves (#736)
        com.cybersicilian.exile_tinkers.jewel.Jewels.register(modBus);
        com.cybersicilian.exile_tinkers.act0.Act0.register(modBus);
        com.cybersicilian.exile_tinkers.forge.Forge.register(modBus);
        com.cybersicilian.exile_tinkers.assembly.Assembly.register(modBus);
        com.cybersicilian.exile_tinkers.gunsmith.Gunsmith.register(modBus);
        com.cybersicilian.exile_tinkers.jewel.Jewelry.register(modBus);
        com.cybersicilian.exile_tinkers.lapidary.Lapidary.register(modBus);   // the lapidary wheel, rough and cut gems (#683)
        com.cybersicilian.exile_tinkers.vise.Vise.register(modBus);
        com.cybersicilian.exile_tinkers.look.Looks.register(modBus);
        com.cybersicilian.exile_tinkers.prefab.Prefabs.register(modBus);
        com.cybersicilian.exile_tinkers.artefact.ArtefactItems.register(modBus);   // the 132 Artefacts' items (#2509)
        com.cybersicilian.exile_tinkers.spoils.SpoilItems.register(modBus);   // the boss spoils' 128 arms (#3594)
        com.cybersicilian.exile_tinkers.spoils.SpoilDrops.register();   // one piece a player a kill (#3594)
        com.cybersicilian.exile_tinkers.prefab.LegendaryLoot.register(modBus);
        com.cybersicilian.exile_tinkers.prefab.RandomPart.register(modBus);   // parts of the act's materials in loot (#127)
        com.cybersicilian.exile_tinkers.trophy.TrophyParts.register();   // bosses' trophy parts and the Tinker-Smith's swap (#2984)
        com.cybersicilian.exile_tinkers.resist.MaterialResists.register(modBus);
        com.cybersicilian.exile_tinkers.molten.MoldPour.register(modBus);
        com.cybersicilian.exile_tinkers.chem.ToolCorrosion.register(modBus);   // rust from makeup, and oiling (#982)
        com.cybersicilian.exile_tinkers.molten.MoltenMetals.register(modBus);
        com.cybersicilian.exile_tinkers.bridge.Hollowing.register(modBus);   // irreversible Hollowing gamble at Haunt hearts (#3244)
        com.cybersicilian.exile_tinkers.vise.Vise.register(com.cybersicilian.exile_tinkers.bridge.GemSetting.INSTANCE);
        com.cybersicilian.exile_tinkers.bridge.ViseSamples.register();
        com.cybersicilian.exile_tinkers.vise.Vise.register(com.cybersicilian.exile_tinkers.bridge.AccessoryUnmaking.INSTANCE);   // after gems, so they are pried first (#2421 gemcutting.unmake)
        com.cybersicilian.exile_tinkers.vise.Vise.register(com.cybersicilian.exile_tinkers.vise.WorktableWork.INSTANCE);   // the modifier worktable's work, by hand (#2560)
        com.cybersicilian.exile_tinkers.vise.Vise.register(com.cybersicilian.exile_tinkers.vise.Engraving.INSTANCE);   // naming, from a book and quill (#2559); before the station, which would take a written book as Writable (#3570)
        com.cybersicilian.exile_tinkers.vise.Vise.register(com.cybersicilian.exile_tinkers.vise.StationWork.INSTANCE);   // the Tinker Station's: repair, modifiers, part swap (#2559)
        modBus.addListener(TinkersModifiers::register);
        modBus.addListener(com.cybersicilian.exile_tinkers.artefact.verb.ArtefactVerbs::registerModifiers);   // Artefact born verbs (#2585)
        com.cybersicilian.exile_tinkers.artefact.verb.ArtefactVerbs.register();
        modBus.addListener(com.cybersicilian.exile_tinkers.artefact.ArtifactTraitModifiers::registerModifiers);   // generated artifact traits (#3287)
        modBus.addListener(com.cybersicilian.exile_tinkers.modifier.metal.MetalTraits::registerModifiers);   // the six mod metals' traits (#3511)
        com.cybersicilian.exile_tinkers.artefact.ArtifactTraitModifiers.register();
        modBus.addListener(AccessoryCategory::register);
        modBus.addListener(com.cybersicilian.exile_tinkers.jewel.GemStaffCategory::register);
        modBus.addListener(this::commonSetup);
        NeoForge.EVENT_BUS.register(ApothBridge.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_tinkers.bridge.gembonus.GemBonuses.class);   // custom gem bonus types (#1511)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.modifier.Kindling::onBurnTime);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.modifier.ThunderstrikeModifier::spareWielder);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.modifier.BreathingTank::onTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.vessel.BladeCasting::onHit);   // Rune Strike, Spellblade (#2421)
        com.cybersicilian.exile_tinkers.modifier.BroadheadModifier.register();
        com.cybersicilian.exile_tinkers.modifier.DisplaceModifier.register();
        com.cybersicilian.exile_tinkers.modifier.Hushed.register();
        com.cybersicilian.exile_tinkers.modifier.ObsidianFacing.register();   // a raised plated shield stops a blast (#2986)
        com.cybersicilian.exile_tinkers.vessel.VesselTraits.register();   // vessel trait verbs (#2401)
        com.cybersicilian.exile_tinkers.modifier.WreckingModifier.register();
        com.cybersicilian.exile_tinkers.modifier.AfterringModifier.register();   // the Dissonant boss drops (#1019)
        com.cybersicilian.exile_tinkers.modifier.BrittleCastModifier.register();
        com.cybersicilian.exile_tinkers.modifier.OverreachModifier.register();   // the Sapper Leviathan's Dissonant drop (#2999)
        com.cybersicilian.exile_tinkers.modifier.WindwardModifier.register();    // the Iron Harrier's Dissonant drop (#3001)
        com.cybersicilian.exile_tinkers.modifier.PincerModifier.register();      // the Crane Foreman's Dissonant drop (#3000)
        com.cybersicilian.exile_tinkers.modifier.TailLampModifier.register();    // the Hundredcar's Dissonant drop (#3078)
        com.cybersicilian.exile_tinkers.modifier.ConcordModifier.register(modBus);   // the Concord Engine's Dissonant drop (#2074)
        com.cybersicilian.exile_tinkers.modifier.UpdraftModifier.register();
        com.cybersicilian.exile_tinkers.modifier.UnmooredModifier.register();
        com.cybersicilian.exile_tinkers.modifier.HeraldryModifier.register();   // Dreadvelvet's trait, the Dread Queen's drop (#3113)
        com.cybersicilian.exile_tinkers.modifier.TaprootModifier.register();    // Gloamroot's trait, the Mother's drop (#3161)
        com.cybersicilian.exile_tinkers.modifier.HushModifier.register();       // Gravewax's trait, the Dread Lich's drop (#3201)
        com.cybersicilian.exile_tinkers.modifier.CradlingModifier.register();   // the Gleam Consort's Dissonant drop (#3147)
        com.cybersicilian.exile_tinkers.modifier.PutBackModifier.register();    // Wakesteel's trait, the Archon's drop (#3454)
        com.cybersicilian.exile_tinkers.modifier.RewakeModifier.register();     // the Archon's Dissonant drop (#3454)
        com.cybersicilian.exile_tinkers.modifier.AfterimageModifier.register();  // the Remembered Fall's Dissonant drop (#3454)
        com.cybersicilian.exile_tinkers.modifier.CloseOrderModifier.register();  // the Broken Chord's Dissonant drop (#3454)
        com.cybersicilian.exile_tinkers.modifier.ThrownVoiceModifier.register(); // the First Voice's Dissonant drop (#3454)
        com.cybersicilian.exile_tinkers.modifier.DenyingModifier.register();    // Tithebone's trait, the Wither's drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.WingbeatModifier.register(modBus);   // dragon membrane's trait, the Dragon's drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.TithingModifier.register();    // the Wither's Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.AnchorlineModifier.register(); // the Ender Dragon's Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.SmoulderModifier.register();   // Kaplan's Dissonant drop (#1942)
        com.cybersicilian.exile_tinkers.modifier.CrosswindModifier.register();  // the Keeper of Winds' Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.UndertowModifier.register();   // the Keeper of Tides' Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.GlareModifier.register();      // the Keeper of Suns' Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.LampbearerModifier.register(); // the Keeper of the Meridian's Dissonant drop (#3455)
        com.cybersicilian.exile_tinkers.modifier.LockspringModifier.register(); // the Escapement's Dissonant drop (#3459)
        com.cybersicilian.exile_tinkers.modifier.ReturnStrokeModifier.register(); // the Arc Tyrant's Dissonant drop (#3459)
        com.cybersicilian.exile_tinkers.modifier.SunfedModifier.register();   // verdigris alloy plating in daylight (#934)
        com.cybersicilian.exile_tinkers.modifier.Shrouded.register();
        com.cybersicilian.exile_tinkers.modifier.SonicWard.register();
        com.cybersicilian.exile_tinkers.modifier.Encore.register();   // Vohr Ym Terat's Dissonant drop (#2069)
        com.cybersicilian.exile_tinkers.modifier.RagingPlate.register();   // the Warrior prefab's Raging on armour (#3018)
        com.cybersicilian.exile_tinkers.modifier.ArrowCatching.register();   // the Wooden prefab's caught arrows (#3018)
        com.cybersicilian.exile_tinkers.modifier.Spellward.register();   // the Robe prefab's fire on attackers (#3019)
        com.cybersicilian.exile_tinkers.modifier.SkeletonGuise.register();   // the Bone prefab's guise (#3019)
        com.cybersicilian.exile_tinkers.modifier.SteamGadgets.register(modBus);   // the Steampunk prefab's gadgets (#3020)
        com.cybersicilian.exile_tinkers.modifier.AfflictionGear.register();   // hunter prefabs + beast-form fur armour (#3310)
        com.cybersicilian.exile_tinkers.modifier.DraconicModifiers.register();   // Shielded, Undying, Linked from Draconic fusion (#3245)
        com.cybersicilian.exile_tinkers.station.Worktops.register();
        BridgeTables.register(NeoForge.EVENT_BUS);
        com.cybersicilian.exile_tinkers.compat.WeatheringTools.register(NeoForge.EVENT_BUS);
        com.cybersicilian.exile_tinkers.molten.CastIron.register(NeoForge.EVENT_BUS);   // the smith's cast-iron line (#3320)
        ResonanceCosts.register(NeoForge.EVENT_BUS);
        com.cybersicilian.exile_tinkers.bridge.WorldTiers.register(NeoForge.EVENT_BUS);
        com.cybersicilian.exile_tinkers.bridge.TinkersBuilds.register(NeoForge.EVENT_BUS);   // elites' and invaders' gear as Tinkers builds (#2503)
        com.cybersicilian.exile_tinkers.modifier.Spectralibur.register();   // #2503
        com.cybersicilian.exile_tinkers.compat.TierEight.register(NeoForge.EVENT_BUS);
        com.cybersicilian.exile_tinkers.jewel.GemStaves.register();
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) {
            com.cybersicilian.exile_tinkers.compat.irons.GemStaffCasting.register();
        }
        LOGGER.info("Exile Tinkers loading");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(FoundryBreakers::hookFrontier);
        event.enqueueWork(com.cybersicilian.exile_tinkers.bridge.gembonus.GemBonuses::register);   // before gems load (#1511)
        com.cybersicilian.exile_tinkers.compat.TinkersWares.register();
        com.cybersicilian.exile_tinkers.compat.TinkersWield.register();   // head material's act -> wield level (#241)
        com.cybersicilian.exile_tinkers.compat.BandolierThrow.register();   // knives thrown from the ammo slot (#2985)
        com.cybersicilian.exile_tinkers.modifier.LeadLining.register();
        com.cybersicilian.exile_tinkers.modifier.GroundingBand.register();   // worn earth against the Stormwire (#3453)
        com.cybersicilian.exile_tinkers.modifier.Respirator.register();   // a filter in the helmet (#935)
        com.cybersicilian.exile_tinkers.modifier.BreathingTank.register();   // worn air against thin air (#1608)
        com.cybersicilian.exile_tinkers.modifier.Conduction.register();
        com.cybersicilian.exile_tinkers.infinity.InfinityTools.register();
        com.cybersicilian.exile_tinkers.forge.HeadFacings.init();
        com.cybersicilian.exile_tinkers.bridge.RangedTools.register();
        com.cybersicilian.exile_tinkers.modifier.GoggleLens.register();   // goggles set in a helmet (#2503)
        com.cybersicilian.exile_tinkers.trophy.LineageTool.register();   // the Starforge's second verb (#1175)
        com.cybersicilian.exile_tinkers.modifier.Unbinding.register();   // leashed mobs, and Frontier's pegs (#2050)
        com.cybersicilian.exile_tinkers.modifier.Passkey.register();   // chiavellite turns locks (#3002)
        com.cybersicilian.exile_tinkers.modifier.metal.MetalTraits.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
