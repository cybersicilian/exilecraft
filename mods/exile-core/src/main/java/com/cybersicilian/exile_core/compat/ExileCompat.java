package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Wires the roster's third-party mods into Exile Core's systems (design bible: One mod feel, and Skills and perks tab:
 * every action trains exactly one skill). Most wiring is data: skill XP, weapon tags, furniture and machine XP files
 * under {@code data/exile_core/}. The classes here are the small event glue, one per mod, each loaded only when its
 * mod is. The full map is docs/wiring.md.
 */
public final class ExileCompat {
    public static final String CREATE = "create";
    public static final String AE2 = "ae2";
    public static final String ORITECH = "oritech";
    public static final String DYNAMIC_TREES = "dynamictrees";
    public static final String APOTHEOSIS = "apotheosis";
    public static final String TINKERS = "tconstruct";
    /** Curios: the accessory slots, and the ammo slots (compat/curios, gear/AmmoSlots). */
    public static final String CURIOS = "curios";
    public static final String SOPHISTICATED_BACKPACKS = "sophisticatedbackpacks";
    public static final String CARRY_ON = "carryon";
    /** Supplementaries: every book sets down as a book pile, the pack's own books on a sneak-use (compat/books). */
    public static final String SUPPLEMENTARIES = "supplementaries";
    /** Weather, Storms &amp; Tornadoes: the weather engine behind Core's {@code Sky} (compat/weather2). */
    public static final String WEATHER2 = "weather2";
    /** Serene Seasons: the season, for the weather rules (compat/sereneseasons). */
    public static final String SERENE_SEASONS = "sereneseasons";
    /** Goety: its lich form turns Core's bodily needs off (compat/goety, #669). */
    public static final String GOETY = "goety";
    /** Botania: mana pools get a Liquid Resonance face (compat/botania, #384). */
    public static final String BOTANIA = "botania";
    /** Twilight Forest: its pool becomes a see-through portal when a portal mod is present (compat/twilight). */
    public static final String TWILIGHT = "twilightforest";
    /** Ars Nouveau: Source jars get a Liquid Resonance face (compat/ars, #384). */
    public static final String ARS = "ars_nouveau";
    /** Neo Vitae: the altar speaks Liquid Resonance (compat/vitae, #384). */
    public static final String VITAE = "neovitae";
    /** ParCool: its stamina type is Exile's meter (compat/movement). */
    public static final String PARCOOL = "parcool";

    private ExileCompat() {}

    /** Called once from Exile Core's constructor. */
    public static void init(IEventBus modBus) {
        CompatAttachments.TYPES.register(modBus);
        com.cybersicilian.exile_core.compat.vampirism.MotherFight.PARTICLES.register(modBus);   // exile_core:mother/pulse and /lash (#3161)
        MachineHum.init(modBus);   // exile_core:machine_hum, the game event running machines send to sculk (#1487)
        SpeciesFeature.register(modBus);   // exile_core:species, a named Dynamic Trees species as a feature (#1305)
        TrunkNestFeature.register(modBus);   // exile_core:trunk_nest, a nest at a living tree's foot (#1312)
        com.cybersicilian.exile_core.vehicle.WaysideVehicleFeature.register(modBus);   // exile_core:wayside_vehicle, a real cart in the wild
        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new MachineBuilding());
        game.addListener((AddReloadListenerEvent e) -> e.addListener(MachineXpTable.INSTANCE));
        game.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> MixinAudit.report());   // #1383

        ModList mods = ModList.get();
        if (mods.isLoaded(CREATE)) CreateCompat.init(modBus, game);
        if (mods.isLoaded("computercraft"))
            com.cybersicilian.exile_core.compat.computercraft.ProgramDesk.init(modBus, game);
        if (mods.isLoaded("light_bulb_addon_create_crafts_and__addions")) PylonArmFrame.init(game);   // the arm is IE's frame (#3370)
        if (mods.isLoaded(AE2)) {
            com.cybersicilian.exile_core.compat.ae2.AssemblyEncoder.init(modBus);
            Ae2Compat.init(game);
        }
        if (mods.isLoaded(ORITECH)) OritechCompat.init(game);
        if (mods.isLoaded(DYNAMIC_TREES)) DynamicTreesCompat.init(game);
        if (mods.isLoaded(DYNAMIC_TREES)) DynamicTreesAddon.setup(modBus);   // species for every other wood (#812)
        if (mods.isLoaded(DYNAMIC_TREES)) StructureTrees.init(game);   // templates' trees become living ones (#812, #3497)
        if (mods.isLoaded(APOTHEOSIS)) ApotheosisCompat.init(game);
        if (mods.isLoaded("apothic_enchanting")) com.cybersicilian.exile_core.compat.apothic.ArcanaEnchanting.init(game);   // #2416
        if (mods.isLoaded(TINKERS)) TinkersCompat.init(game);
        if (mods.isLoaded("celestech")) com.cybersicilian.exile_core.compat.celestech.HermeticSeal.init();   // worn air (#942)
        if (mods.isLoaded(CURIOS)) com.cybersicilian.exile_core.compat.curios.CuriosAmmo.init();
        if (mods.isLoaded(CURIOS)) com.cybersicilian.exile_core.compat.curios.CuriosKindSlots.init();   // perk slots, #265
        // Core can construct before the portal bridge registers. Saved pools need the gate either way.
        if (mods.isLoaded(TWILIGHT)) {
            com.cybersicilian.exile_core.compat.twilight.TwilightPools.init();
        }
        if (mods.isLoaded(CURIOS)) {
            CuriosAccessories.init();
            CuriosPool.init();
            com.cybersicilian.exile_core.compat.curios.CuriosShield.init(modBus);
            com.cybersicilian.exile_core.compat.curios.CuriosKit.init();   // kit swap at an armour stand, #2192
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(CuriosAccessoryGameTest.class));
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile_core.gear.KitSwapGameTest.class));
        }
        if (mods.isLoaded("mysticalagriculture")) {   // the crops register through MA's plugin scan (compat/mysticalagriculture)
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile_core.compat.mysticalagriculture.MysticalCropsGameTest.class));
        }
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.incubation.BirdNests.MODID)) {
            com.cybersicilian.exile_core.compat.incubation.BirdNests.init(modBus, game);   // every bird nests (#599)
        }
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.fossils.FossilRevivals.MODID)) {
            com.cybersicilian.exile_core.compat.fossils.FossilRevivals.init(game);   // revivals of merged animals make ours (#2532)
        }
        if (mods.isLoaded(SOPHISTICATED_BACKPACKS)) SophisticatedPacks.init(modBus);
        if (mods.isLoaded(CARRY_ON)) CarryOnCompat.init(game);
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.astikor.Wheelbarrows.MODID)) {
            com.cybersicilian.exile_core.compat.astikor.Wheelbarrows.init(modBus);   // the wheelbarrow and the vehicle backend (vehicle/Vehicles)
        }
        if (mods.isLoaded(SUPPLEMENTARIES)) com.cybersicilian.exile_core.compat.books.SneakPlacedBooks.init(game);   // every book a pile, guides on a sneak
        if (mods.isLoaded(WEATHER2)) com.cybersicilian.exile_core.compat.weather2.Weather2Compat.init(modBus, game);
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.weathering.WeatheringCompat.MODID)) com.cybersicilian.exile_core.compat.weathering.WeatheringCompat.init(game);
        if (mods.isLoaded("complicated_bees")) {
            com.cybersicilian.exile_core.compat.bees.BeeRooms.tests(modBus);   // #751
            com.cybersicilian.exile_core.compat.bees.WildBees.init(game);      // vanilla bees are the common species (#811)
        }
        if (mods.isLoaded(DYNAMIC_TREES)) modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> { e.register(TreeTonicsGameTest.class); e.register(StaticTreesGameTest.class); });   // #809; no static trees
        if (mods.isLoaded(SERENE_SEASONS)) {
            com.cybersicilian.exile_core.compat.sereneseasons.Seasons.init();
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile_core.compat.sereneseasons.LocalSeasonsGameTest.class));   // #1786
        }
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.celestials.LunarOrdeals.MODID)) com.cybersicilian.exile_core.compat.celestials.LunarOrdeals.init();   // lived-through lunar events (#907)
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.cif.FishTraps.MODID)) com.cybersicilian.exile_core.compat.cif.FishTraps.init(modBus);   // Fish Traps (#1062)
        if (mods.isLoaded(GOETY)) com.cybersicilian.exile_core.compat.goety.GoetyLich.init();   // the lich form: no bodily needs (#669) and its tree (forms/)
        if (mods.isLoaded("vampirism")) {   // the vampire and werewolf forms kept by the mods, levelled by our skills (#3056)
            com.cybersicilian.exile_core.compat.vampirism.VampirismForms.init(mods.isLoaded("werewolves"));
            com.cybersicilian.exile_core.compat.vampirism.MotherReveal.init();   // the Mother's intro reveal (#3061)
            com.cybersicilian.exile_core.compat.vampirism.MotherFight.init();    // her pulse, the lever and the root lash (#3161)
        }
        if (mods.isLoaded(PARCOOL)) {
            com.cybersicilian.exile_core.compat.movement.ParCoolStamina.init(modBus);
            com.cybersicilian.exile_core.compat.movement.ParCoolGate.init(game);   // actions by Agility (#933)
            com.cybersicilian.exile_core.compat.movement.ParCoolTraining.init(game);   // moves train Agility (#1377)
        }
        if (mods.isLoaded("paraglider")) {
            com.cybersicilian.exile_core.compat.movement.GliderGusts.init(game);   // #654
            com.cybersicilian.exile_core.compat.movement.ParagliderVessels.init();   // hearts and vessels feed the pools (vitals/Vitals)
        }
        if (mods.isLoaded("effortlessbuilding")) com.cybersicilian.exile_core.compat.effortless.EffortlessCaps.init(modBus, game);   // #2186
        // The Resonance pool is Iron's mana bar (#284); its scroll recycling moves to the one cauldron (#216).
        if (mods.isLoaded("irons_spellbooks")) {
            com.cybersicilian.exile_core.compat.irons.IronsResonance.init(game);
            com.cybersicilian.exile_core.compat.irons.IronsResonance.tests(modBus);
            com.cybersicilian.exile_core.compat.irons.ScrollWash.init();
            com.cybersicilian.exile_core.compat.irons.LodestonePortal.init(game);   // the Moon's portal road (#1291)
        }
        // Liquid Resonance is CEI's fluid, so the faces need it too (compat/resonance).
        boolean resonance = mods.isLoaded(com.cybersicilian.exile_core.compat.resonance.LiquidResonance.MOD);
        if (resonance) com.cybersicilian.exile_core.compat.resonance.grid.ResonanceWorks.init(modBus);
        if (resonance && mods.isLoaded(BOTANIA)) com.cybersicilian.exile_core.compat.botania.ManaPools.init(modBus);
        // Golem automata (automata/): Friends&Foes' tuff and copper golems as bodies; Iron's mana winds cells.
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.friendsandfoes.FriendsAndFoesGolems.MODID)) {
            com.cybersicilian.exile_core.compat.friendsandfoes.FriendsAndFoesGolems.init(modBus);
        }
        if (mods.isLoaded(com.cybersicilian.exile_core.compat.irons.IronsMana.MODID)) {
            com.cybersicilian.exile_core.compat.irons.IronsMana.init();
            com.cybersicilian.exile_core.compat.irons.ManaSkin.init();   // Channeling's Mana Skin (#2421)
            com.cybersicilian.exile_core.compat.irons.SpellshockPerks.init();   // Dead Air, Drink It In, Prickle (#2421)
        }
        if (resonance && mods.isLoaded(ARS)) com.cybersicilian.exile_core.compat.ars.SourceJars.init(modBus);
        if (mods.isLoaded(ARS)) com.cybersicilian.exile_core.compat.ars.CleansingRitual.init();   // Ritual of Cleansing (#2989)
        if (resonance && mods.isLoaded(VITAE)) com.cybersicilian.exile_core.compat.vitae.AltarFaces.init(modBus);
        if (mods.isLoaded(VITAE)) com.cybersicilian.exile_core.compat.vitae.AltarActs.init();   // blood altar trains Arcana (#1030)
        if (mods.isLoaded(VITAE)) com.cybersicilian.exile_core.compat.vitae.HeldSigils.init(modBus);   // Animus' cleansing and mending sigils (#874)
        if (mods.isLoaded(VITAE) && mods.isLoaded(ARS)) com.cybersicilian.exile_core.compat.vitae.DemonRealmRites.init();   // Demon Realm from the brazier (#2505)
    }
}
