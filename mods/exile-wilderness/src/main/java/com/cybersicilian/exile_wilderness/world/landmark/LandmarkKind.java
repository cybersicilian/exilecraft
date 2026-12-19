package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.realm.model.Site;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The landmark kinds. Each has the culture that built it (its names come from that culture's syllables), how its
 * title reads, how far it reaches from its origin, and the builder that lays its blocks. The roster is in
 * docs/worldgen.md, "Landmarks"; a kind joins this list when it is built.
 */
public enum LandmarkKind {
    OBSERVATORY("observatory", LandmarkNames.Culture.STARWATCH, List.of("%s Observatory", "Observatory at %s", "%s Starwatch"),
            16, 14, 26, 0, ObservatoryBuilder::build),

    // Vanilla's structures, rebuilt (docs/worldgen.md, "Vanilla structures, rebuilt"; #157). Each replaces one
    // vanilla structure set, which this mod's data switches off.
    /** Replaces the swamp hut: a hedge alchemist's stilt house over the water, with her cauldron and her notes. */
    HEDGE_HUT("hedge_hut", LandmarkNames.Culture.SETTLER, List.of("Hedge House at %s", "%s Stilt House", "Hedgewife's Hut at %s"),
            8, 12, 12, 4, HedgeHutBuilder::build),
    /** Replaces the ruined portal: an Artificer attempt to open the way below without the Foundry, which failed. */
    FAILED_GATE("failed_gate", LandmarkNames.Culture.ARTIFICER, List.of("Failed Gate of %s", "%s Gate", "Broken Gate at %s"),
            10, 8, 14, 0, FailedGateBuilder::build),
    /** Replaces the stronghold: an Artificer vault under a gatehouse, holding the one ring of frames that opens on the End. */
    SEALED_GATE("sealed_gate", LandmarkNames.Culture.ARTIFICER, List.of("Sealed Gate of %s", "%s Vault", "Sealed Gate at %s"),
            14, 18, 7, 0, SealedGateBuilder::build),
    /** Replaces the pillager outpost: a Hollowed watchtower, its sigil, its tents and its captive. */
    HOLLOWED_WATCH("hollowed_watch", LandmarkNames.Culture.HOLLOWED, List.of("%s Watch", "Hollowed Watch at %s", "Watchtower of %s"),
            13, 10, 26, 0, HollowedWatchBuilder::build),
    /** Replaces the woodland mansion: a Hollowed manor of dark oak, held by evokers and vindicators. */
    HOLLOWED_HALL("hollowed_hall", LandmarkNames.Culture.HOLLOWED, List.of("%s Manor", "Hollowed Hall of %s", "%s Hall"),
            13, 8, 20, 0, HollowedHallBuilder::build),
    /** Replaces the desert pyramid: an Artificer reliquary half drowned in sand, its vault sealed with a trap. */
    RELIQUARY("reliquary", LandmarkNames.Culture.ARTIFICER, List.of("Reliquary of %s", "Sand Reliquary at %s", "%s Tomb"),
            13, 16, 14, 0, ReliquaryBuilder::build),
    /**
     * The deep desert tomb (#1196, in place of YUNG's retired desert temples): a pyramid over a winding stair of traps
     * down to a buried star, muffled in wool, and the order's chests.
     */
    STAR_TOMB("star_tomb", LandmarkNames.Culture.ARTIFICER, List.of("Star Tomb of %s", "%s Pyramid", "Buried Star of %s"),
            16, 32, 17, 0, StarTombBuilder::build),
    /** Replaces the jungle temple: an Artificer tomb the jungle took, a dart passage and a lever puzzle over its vault. */
    OVERGROWN_RELIQUARY("overgrown_reliquary", LandmarkNames.Culture.ARTIFICER,
            List.of("Overgrown Reliquary of %s", "%s Temple", "Green Tomb of %s"), 8, 10, 12, 0, OvergrownReliquaryBuilder::build),
    /** Replaces the shipwreck: a settlers' barge gone down at the coast, its supply, map and strongbox chests. */
    FOUNDERED_BARGE("foundered_barge", LandmarkNames.Culture.SETTLER, List.of("The %s Barge", "Wreck of the %s"), 8, 3, 5,
            new Siting(48, 4, true), SeaAndBuriedBuilders::founderedBarge),
    /** Replaces the ocean ruins: broken Artificer houses on the sea floor, silted finds, the drowned. */
    DROWNED_QUARTER("drowned_quarter", LandmarkNames.Culture.ARTIFICER, List.of("Drowned Quarter of %s", "%s Under the Sea"),
            10, 4, 4, new Siting(48, 4, true), SeaAndBuriedBuilders::drownedQuarter),
    /** Replaces the buried treasure: a strongroom under a beach, a cairn and lantern over it. A find, not announced. */
    SMUGGLERS_CACHE("smugglers_cache", LandmarkNames.Culture.SETTLER, List.of("%s Cache"), 3, 9, 3,
            new Siting(2, 2, false), SeaAndBuriedBuilders::smugglersCache),
    /** Replaces the trail ruins: a settlers' village buried by ash, roofs and a tower top showing, finds in the fill. */
    ASH_BURIED_VILLAGE("ash_buried_village", LandmarkNames.Culture.SETTLER, List.of("Ash-Buried %s", "Buried Village of %s"),
            11, 8, 4, 0, SeaAndBuriedBuilders::ashBuriedVillage),
    /** Replaces the mineshaft: an Artificer pit head over a timbered shaft, four railed galleries, a cave spider nest. */
    OLD_WORKINGS("old_workings", LandmarkNames.Culture.ARTIFICER, List.of("%s Workings", "Old Workings of %s"), 19, 26, 7,
            new Siting(0, 3, false), DeepBuilders::oldWorkings),
    /** Replaces the ocean monument: an Artificer hall on the deep sea floor round a resonator column, elder guardians. */
    DROWNED_RESONATOR("drowned_resonator", LandmarkNames.Culture.ARTIFICER, List.of("Drowned Resonator of %s", "%s Resonator"),
            14, 6, 18, new Siting(96, 6, true), DeepBuilders::drownedResonator),
    /**
     * Replaces the ancient city: deepslate houses round the Warden's plaza in a cavern it carves, at its structure's
     * floor_y; sensors and shriekers warn before anything wakes.
     */
    HUSHED_CITY("hushed_city", LandmarkNames.Culture.ARTIFICER, List.of("Hushed City of %s", "%s Under the Dark"), 22, 3, 16, 0,
            DeepBuilders::hushedCity),
    /** Replaces the bastion remnant: a Hollowed hold of gilded blackstone, piglins and brutes, its hoard behind a dart run. */
    GILDED_HOLD("gilded_hold", LandmarkNames.Culture.HOLLOWED, List.of("Gilded Hold of %s", "%s Bulwark"), 13, 12, 10, 0,
            NetherBuilders::gildedHold),
    /** Replaces the End city: a purpur spire with a ship moored at its top; the ship's stern holds the elytra chest (#936). */
    MOORING_SPIRE("mooring_spire", LandmarkNames.Culture.STARWATCH, List.of("Mooring Spire of %s", "%s Mooring"), 19, 12, 38, 0,
            EndBuilders::mooringSpire),
    /** A settlers' bell tower half-drowned in swamp shallows, its bell still hung (the Tolling Ring). */
    BELL_TOWER("bell_tower", LandmarkNames.Culture.SETTLER, List.of("%s Bell Tower", "Drowned Bell of %s", "Belfry at %s"),
            6, 14, 14, 6, BellTowerBuilder::build),
    /** Replaces the igloo: a trapper's lodge sunk in the snow, with a cold cellar under the floor. */
    TRAPPER_LODGE("trapper_lodge", LandmarkNames.Culture.SETTLER, List.of("%s Lodge", "Trapper's Lodge at %s", "%s Fur Post"),
            9, 10, 10, 0, TrapperLodgeBuilder::build),

    // The wayside (docs/worldgen.md, "The wayside"): small traces of people, far more common than landmarks and
    // placed by vanilla's random spread rather than by ring. They are not announced or recorded: a camp is a find,
    // not a place on the map.
    /** A survivors' camp gone cold: a dead fire, a bedroll under a lean-to, a pack left behind. */
    COLD_CAMP("cold_camp", LandmarkNames.Culture.SETTLER, List.of("%s Camp"), 6, 4, 6, Siting.WAYSIDE_FLAT, SettlerWayside::coldCamp),
    /** A roadside shrine: a stone niche, candles someone may still light, an offering. */
    WAYSIDE_SHRINE("wayside_shrine", LandmarkNames.Culture.SETTLER, List.of("%s Shrine"), 3, 4, 6, Siting.WAYSIDE_FLAT, SettlerWayside::shrine),
    /** A well head over a shaft that already reaches the water table (fluids are finite). */
    OLD_WELL("old_well", LandmarkNames.Culture.SETTLER, List.of("%s Well"), 3, 48, 6, Siting.WAYSIDE_FLAT, SettlerWayside::well),
    /** A hunter's raised stand at a forest edge, with a ladder, a railing and a drying rack below. */
    HUNTERS_STAND("hunters_stand", LandmarkNames.Culture.SETTLER, List.of("%s Stand"), 4, 4, 10, Siting.WAYSIDE_FLAT, SettlerWayside::huntersStand),
    /** A beekeeper's yard: hives on posts with their bees, flowers, a shed with the honey. */
    APIARY("apiary", LandmarkNames.Culture.SETTLER, List.of("%s Apiary"), 6, 4, 6, Siting.WAYSIDE_FLAT, HusbandryWayside::apiary),
    /** A dry-stone sheepfold with its flock, a trough and the hay. */
    SHEEPFOLD("sheepfold", LandmarkNames.Culture.SETTLER, List.of("%s Fold"), 7, 4, 5, Siting.WAYSIDE_FLAT, HusbandryWayside::sheepfold),
    /** A line of the Artificers' relay pylons along a ridge, pointing at the Foundry; more of them fallen the farther out. */
    RELAY_PYLON("relay_pylon", LandmarkNames.Culture.ARTIFICER, List.of("%s Relay"), 40, 4, 14, Siting.WAYSIDE_HIGH, RelayPylonBuilder::build),
    /** A surveyor's post fallen in: a cold lamp, a chart table and the last survey note. */
    SURVEY_POST("survey_post", LandmarkNames.Culture.ARTIFICER, List.of("Survey Post %s"), 5, 4, 7, Siting.WAYSIDE_FLAT, SurveyPostBuilder::build),
    /** A tuning tower sunk in its rubble on the high ground, its bell frame empty: the Tolling Ring hung there (#43). */
    TUNING_TOWER("tuning_tower", LandmarkNames.Culture.ARTIFICER, List.of("%s Tower"), 7, 10, 18, Siting.WAYSIDE_HIGH, TuningTowerBuilder::build),
    /** A roofless Artificer workshop: a cracked kiln, gearwork seized mid-fit, a day book that stops mid-sentence (#43). */
    WORKSHOP_RUIN("workshop_ruin", LandmarkNames.Culture.ARTIFICER, List.of("%s Works"), 6, 6, 7, Siting.WAYSIDE_FLAT, WorkshopRuinBuilder::build),
    /** A blade driven into a mossy boulder by an Iteration of an earlier cycle; strength or a bar draws it (#1181). */
    BLADE_STONE("blade_stone", LandmarkNames.Culture.SETTLER, List.of("%s Stone"), 3, 4, 4, Siting.WAYSIDE_FLAT, BladeStone::build),

    // The Welkin's summits (docs/welkin.md, "Summits"): sited on a great peak's top by their structure's "summit"
    // field and titled with the peak's own name from the overworld's geography.
    /** A climbers' cairn, a tapering heap with its flag, its register and a sign: the peak's name and height. */
    SUMMIT_CAIRN("summit_cairn", LandmarkNames.Culture.SETTLER, List.of("%s Cairn"), 6, 10, 9, 0, SummitBuilders::cairn),
    /**
     * The Artificers' storm-watch on a summit broad enough to hold the Gale Orrery: its rod on a dais, the pins'
     * footings, a fallen armillary ring and wind-breaks.
     */
    STORM_WATCH("storm_watch", LandmarkNames.Culture.ARTIFICER, List.of("Storm-Watch of %s", "%s Storm-Watch"), 16, 16, 8, 0,
            SummitBuilders::stormWatch),
    /** A signal beacon: a campfire laid on hay in a stone basin, unlit, for a smoke seen from the peaks about. */
    SIGNAL_BEACON("signal_beacon", LandmarkNames.Culture.SETTLER, List.of("%s Beacon"), 5, 9, 4, 0, SummitFinds::beacon),
    /** The eagles' eyrie: a great nest, a pair of bald eagles, and their hoard under the lining. */
    EYRIE("eyrie", LandmarkNames.Culture.SETTLER, List.of("%s Eyrie"), 5, 7, 4, 0, SummitFinds::eyrie),
    /** An Artificer trig station: a pillar with the peak's name and height, and a log that charts the places in sight. */
    TRIG_STATION("trig_station", LandmarkNames.Culture.ARTIFICER, List.of("%s Trig"), 3, 9, 5, 0, SummitFinds::trigStation),
    /** A lost expedition's last camp, only up in the thin air: tents, a dead fire, snow, and the pack they left. */
    LOST_EXPEDITION("lost_expedition", LandmarkNames.Culture.SETTLER, List.of("Last Camp on %s"), 7, 8, 4, 0,
            SummitFinds::lostExpedition),
    /** A Starwatch dome: the Starwatch's high observatory, ruined, its telescope still aimed north, and its chart log. */
    STARWATCH_DOME("starwatch_dome", LandmarkNames.Culture.STARWATCH, List.of("%s Dome", "Starwatch on %s"), 5, 9, 9, 0,
            SummitFinds::starwatchDome),

    // One verb-grounded landmark per Exile Wilderness land biome (#3402; docs/biome-audit.md).
    FLINT_KNAPPERS_PIT("flint_knappers_pit", LandmarkNames.Culture.SETTLER, List.of("%s Flint Pit"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::flintKnappersPit),
    LOESS_DUGOUT("loess_dugout", LandmarkNames.Culture.SETTLER, List.of("%s Dugout"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::loessDugout),
    MAMMOTH_SHELTER("mammoth_shelter", LandmarkNames.Culture.SETTLER, List.of("%s Bone Shelter"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::mammothShelter),
    SALT_BOILER_SHED("salt_boiler_shed", LandmarkNames.Culture.SETTLER, List.of("%s Salt Pans"), 6, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::saltBoilerShed),
    CHARCOAL_HEARTH("charcoal_hearth", LandmarkNames.Culture.SETTLER, List.of("%s Charcoal Clamp"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::charcoalHearth),
    ALPINE_BOTHY("alpine_bothy", LandmarkNames.Culture.SETTLER, List.of("%s Bothy"), 5, 5, 5, Siting.WAYSIDE_HIGH, BiomeLandmarks::alpineBothy),
    BLUEBELL_ARBOUR("bluebell_arbour", LandmarkNames.Culture.SETTLER, List.of("%s Arbour"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::bluebellArbour),
    INKMAKERS_BENCH("inkmakers_bench", LandmarkNames.Culture.SETTLER, List.of("%s Inkmaker's Bench"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::inkmakersBench),
    HEDGERS_STILE("hedgers_stile", LandmarkNames.Culture.SETTLER, List.of("%s Stile"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::hedgersStile),
    RESIN_TAPPERS_CAMP("resin_tappers_camp", LandmarkNames.Culture.SETTLER, List.of("%s Resin Camp"), 5, 4, 6, Siting.WAYSIDE_FLAT, BiomeLandmarks::resinTappersCamp),
    PEAT_STACK("peat_stack", LandmarkNames.Culture.SETTLER, List.of("%s Peat Stack"), 5, 4, 5, new Siting(1, 2, false), BiomeLandmarks::peatStack),
    SCREE_CAIRN_SHELTER("scree_cairn_shelter", LandmarkNames.Culture.SETTLER, List.of("%s Scree Refuge"), 4, 5, 5, Siting.WAYSIDE_HIGH, BiomeLandmarks::screeCairnShelter),
    HERBALISTS_DRYING_FRAME("herbalists_drying_frame", LandmarkNames.Culture.SETTLER, List.of("%s Drying Frame"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::herbalistsDryingFrame),
    LOGGERS_SAWPIT("loggers_sawpit", LandmarkNames.Culture.SETTLER, List.of("%s Sawpit"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::loggersSawpit),
    BERRY_PRESS_SHED("berry_press_shed", LandmarkNames.Culture.SETTLER, List.of("%s Berry Press"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::berryPressShed),
    EINHARS_MOOT_STONE("einhars_moot_stone", LandmarkNames.Culture.SETTLER, List.of("%s Moot Stone"), 5, 4, 6, Siting.WAYSIDE_FLAT, BiomeLandmarks::einharsMootStone),
    HAY_RICK("hay_rick", LandmarkNames.Culture.SETTLER, List.of("%s Hay Rick"), 5, 4, 6, Siting.WAYSIDE_FLAT, BiomeLandmarks::hayRick),
    WINDBREAK_BIVOUAC("windbreak_bivouac", LandmarkNames.Culture.SETTLER, List.of("%s Bivouac"), 4, 4, 5, Siting.WAYSIDE_HIGH, BiomeLandmarks::windbreakBivouac),
    HERDERS_CORRAL("herders_corral", LandmarkNames.Culture.SETTLER, List.of("%s Corral"), 6, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::herdersCorral),
    SLUICE_ROCKER("sluice_rocker", LandmarkNames.Culture.SETTLER, List.of("%s Sluice"), 5, 4, 5, new Siting(1, 2, false), BiomeLandmarks::sluiceRocker),
    PERMAFROST_CACHE("permafrost_cache", LandmarkNames.Culture.SETTLER, List.of("%s Meat Cache"), 4, 4, 7, Siting.WAYSIDE_FLAT, BiomeLandmarks::permafrostCache),
    STUMP_HALL("stump_hall", LandmarkNames.Culture.SETTLER, List.of("%s Stump Refuge"), 5, 4, 6, Siting.WAYSIDE_FLAT, BiomeLandmarks::stumpHall),
    HOT_SPRING_BATHHOUSE("hot_spring_bathhouse", LandmarkNames.Culture.SETTLER, List.of("%s Bath"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::hotSpringBathhouse),
    FULGURITE_ROD("fulgurite_rod", LandmarkNames.Culture.ARTIFICER, List.of("%s Lightning Post"), 4, 4, 7, Siting.WAYSIDE_FLAT, BiomeLandmarks::fulguriteRod),
    BONE_SCAVENGERS_BLIND("bone_scavengers_blind", LandmarkNames.Culture.SETTLER, List.of("%s Bone Blind"), 5, 4, 7, Siting.WAYSIDE_FLAT, BiomeLandmarks::boneScavengersBlind),
    COCHINEAL_ARBOUR("cochineal_arbour", LandmarkNames.Culture.SETTLER, List.of("%s Dye Shade"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::cochinealArbour),
    FOG_LANTERN_POST("fog_lantern_post", LandmarkNames.Culture.SETTLER, List.of("%s Waypost"), 4, 4, 7, Siting.WAYSIDE_FLAT, BiomeLandmarks::fogLanternPost),
    GORSE_KILN("gorse_kiln", LandmarkNames.Culture.SETTLER, List.of("%s Field Kiln"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::gorseKiln),
    HURDLE_MAKERS_YARD("hurdle_makers_yard", LandmarkNames.Culture.SETTLER, List.of("%s Hurdle Yard"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::hurdleMakersYard),
    BASALT_ASSAY_CAMP("basalt_assay_camp", LandmarkNames.Culture.ARTIFICER, List.of("%s Assay Post"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::basaltAssayCamp),
    CIDER_PRESS("cider_press", LandmarkNames.Culture.SETTLER, List.of("%s Cider Press"), 5, 4, 5, Siting.WAYSIDE_FLAT, BiomeLandmarks::ciderPress),
    REED_CUTTERS_JETTY("reed_cutters_jetty", LandmarkNames.Culture.SETTLER, List.of("%s Jetty"), 5, 5, 5, new Siting(2, 2, false), BiomeLandmarks::reedCuttersJetty),
    SARGASSO_DRIFT_WRECK("sargasso_drift_wreck", LandmarkNames.Culture.SETTLER, List.of("The %s Hulk", "%s Drift Wreck"), 7, 7, 5, new Siting(96, 3, false), BiomeLandmarks::sargassoDriftWreck),
    TRENCH_WHALE_CACHE("trench_whale_cache", LandmarkNames.Culture.HOLLOWED, List.of("The %s Fall", "%s Abyssal Cache"), 7, 7, 5, new Siting(160, 3, false), BiomeLandmarks::trenchWhaleCache),
    // Places at sea and on the coast (docs/oceans.md): one per sea or coast biome that had none, and the Lighthouse.
    /** Kelp Forest: a cutters' raft moored over the kelp, its drying rack hung with kelp. Stands on the water. */
    KELP_CUTTERS_RAFT("kelp_cutters_raft", LandmarkNames.Culture.SETTLER, List.of("%s Kelp Raft"), 4, 3, 5, new Siting(64, 0, false), SeaLandmarks::kelpCuttersRaft),
    /** Shoals: a fish weir, two lines of stakes that run the fish into a pen, and the weir keeper's stage. */
    FISH_WEIR("fish_weir", LandmarkNames.Culture.SETTLER, List.of("%s Weir"), 8, 8, 5, new Siting(24, 0, false), SeaLandmarks::fishWeir),
    /** Ice Shelf: an ice fishers' camp round a hole kept open under a tripod, a windbreak and a sledge. */
    ICE_FISHERS_CAMP("ice_fishers_camp", LandmarkNames.Culture.SETTLER, List.of("%s Ice Camp"), 4, 3, 5, new Siting(96, 0, false), SeaLandmarks::iceFishersCamp),
    /** Vent Field: an Artificer diving bell left on the sea floor, air still in it, its hoist chain up to a float. */
    SUNK_BELL("sunk_bell", LandmarkNames.Culture.ARTIFICER, List.of("The %s Bell", "%s Sunk Bell"), 4, 3, 9, new Siting(96, 4, false), SeaLandmarks::sunkBell),
    /** Tidal Flats: a clam diggers' stage on stilts over the mud, baskets and a drying rack. */
    CLAM_DIGGERS_STAGE("clam_diggers_stage", LandmarkNames.Culture.SETTLER, List.of("%s Clam Stage"), 4, 5, 5, new Siting(2, 2, false), SeaLandmarks::clamDiggersStage),
    /** Salt Marsh: a glasswort burners' pit, the ash raked into heaps for the soda. */
    GLASSWORT_BURNERS_PIT("glasswort_burners_pit", LandmarkNames.Culture.SETTLER, List.of("%s Ash Pit"), 4, 4, 5, new Siting(1, 2, false), SeaLandmarks::glasswortBurnersPit),
    /** Black Sand Coast: an iron-sand sluice, a stepped trough with riffles and a heap of washed sand. */
    IRON_SAND_SLUICE("iron_sand_sluice", LandmarkNames.Culture.SETTLER, List.of("%s Sluice"), 5, 4, 5, Siting.WAYSIDE_FLAT, SeaLandmarks::ironSandSluice),
    /** The Lighthouse (docs/worldgen.md, the landmark table): a settlers' light on the shore, the keeper's log inside. */
    LIGHTHOUSE("lighthouse", LandmarkNames.Culture.SETTLER, List.of("%s Light", "Lighthouse of %s"), 4, 6, 20, new Siting(0, 3, true), SeaLandmarks::lighthouse),
    // The Fathom's floor (docs/fathom.md, "Structures"; FathomLandmarks). All lie on the sea floor, however deep.
    // Any slope: the abyssal plain rolls too steeply for a flat footprint (a boot found one waystation in 5,000 blocks
    // when they asked for one); each stands on footings.
    /** Abyssal plain: a Tread waystation, a shell dome holding air on the caravan road, and its way-lamps. */
    TREAD_WAYSTATION("tread_waystation", LandmarkNames.Culture.HOLDFOLK, List.of("%s Waystation", "The %s Lamps"), 15, 6, 9,
            new Siting(Siting.ANY_DEPTH, 0, true), FathomLandmarks::treadWaystation),
    /** Abyssal plain: a lamp garden, rows of lamp polyps grown for the road. */
    LAMP_GARDEN("lamp_garden", LandmarkNames.Culture.HOLDFOLK, List.of("%s Lamp Garden"), 8, 6, 8,
            new Siting(Siting.ANY_DEPTH, 0, false), FathomLandmarks::lampGarden),
    /** Abyssal plain: a dead hold, three flooded chambers of shell whose air failed. The deep's dungeon. */
    DEAD_HOLD("dead_hold", LandmarkNames.Culture.HOLDFOLK, List.of("Dead Hold of %s", "%s, the Drowned Hold"), 17, 7, 8,
            new Siting(Siting.ANY_DEPTH, 0, true), FathomLandmarks::deadHold),
    /** Hadal trench: a Deep One warren, pillars round a pit and its altar, and the Holds' marker to go no deeper. */
    DEEP_ONE_WARREN("deep_one_warren", LandmarkNames.Culture.HOLDFOLK, List.of("The %s Warren", "%s Pit"), 9, 9, 8,
            new Siting(Siting.ANY_DEPTH, 0, true), FathomLandmarks::deepOneWarren),
    /** Abyssal plain: a leviathan fall, the bones of something that sank from the midnight water. */
    LEVIATHAN_FALL("leviathan_fall", LandmarkNames.Culture.HOLDFOLK, List.of("The %s Fall"), 18, 5, 7,
            new Siting(Siting.ANY_DEPTH, 0, false), FathomLandmarks::leviathanFall),
    /** Abyssal plain: a settlers' barge from the surface that fell the whole way, its ledger still in it. */
    LONG_FALL_WRECK("long_fall_wreck", LandmarkNames.Culture.SETTLER, List.of("%s"), 8, 3, 5,
            new Siting(Siting.ANY_DEPTH, 0, false), FathomLandmarks::longFallWreck);

    /**
     * How a kind picks its spot and whether it is announced. wetDepth: how deep water may stand over the ground (0:
     * dry ground only). maxSlope: the most the ground may rise or fall across the footprint (0: any slope; the
     * highest spot wins). announce: shown as a title and recorded on the player when first walked into.
     */
    record Siting(int wetDepth, int maxSlope, boolean announce) {
        static final Siting WAYSIDE_FLAT = new Siting(0, 2, false);
        static final Siting WAYSIDE_HIGH = new Siting(0, 0, false);
        /** A wetDepth for the Fathom's floor: any depth of water the dimension can hold. */
        static final int ANY_DEPTH = 2048;
    }

    /**
     * Whether this kind lies on the sea floor: its origin is then the ground under the water, not the water's top
     * ({@link LandmarkStructure}). A kind that stands in water on stilts or floats on it stays on the surface.
     */
    boolean seabed() {
        return switch (this) {
            case FOUNDERED_BARGE, DROWNED_QUARTER, DROWNED_RESONATOR, SARGASSO_DRIFT_WRECK, TRENCH_WHALE_CACHE, SUNK_BELL,
                 TREAD_WAYSTATION, LAMP_GARDEN, DEAD_HOLD, DEEP_ONE_WARREN, LEVIATHAN_FALL, LONG_FALL_WRECK -> true;
            default -> false;
        };
    }

    /** Lays the blocks. Called once per chunk the landmark touches; must be deterministic in its random source. */
    public interface Builder {
        void build(LandmarkPiece piece, Placer placer, RandomSource rnd);
    }

    final String id;
    final LandmarkNames.Culture culture;
    final List<String> titles;
    final int reach;
    final int below;
    final int above;
    /** How deep the water may stand over the ground where it's built (0: dry ground only; a stilt house allows some). */
    final int wetDepth;
    final int maxSlope;
    final boolean announce;
    final Builder builder;

    LandmarkKind(String id, LandmarkNames.Culture culture, List<String> titles, int reach, int below, int above, int wetDepth,
                 Builder builder) {
        this(id, culture, titles, reach, below, above, new Siting(wetDepth, 0, true), builder);
    }

    LandmarkKind(String id, LandmarkNames.Culture culture, List<String> titles, int reach, int below, int above, Siting siting,
                 Builder builder) {
        this.id = id;
        this.culture = culture;
        this.titles = titles;
        this.reach = reach;
        this.below = below;
        this.above = above;
        this.wetDepth = siting.wetDepth();
        this.maxSlope = siting.maxSlope();
        this.announce = siting.announce();
        this.builder = builder;
    }

    /**
     * The ledger sites a landmark of this kind stands for when one its people built lies near (#1634): its book then tells
     * that site's account. Empty: the history makes no such place, and the book names no one.
     */
    Set<Site.Kind> stands() {
        return switch (this) {
            case OBSERVATORY -> EnumSet.of(Site.Kind.ORDER_HOUSE, Site.Kind.WATCHTOWER);
            case HEDGE_HUT -> EnumSet.of(Site.Kind.HAMLET, Site.Kind.SHRINE);
            case FAILED_GATE -> EnumSet.of(Site.Kind.ORDER_HOUSE);
            case SEALED_GATE -> EnumSet.of(Site.Kind.VAULT);
            case HOLLOWED_WATCH -> EnumSet.of(Site.Kind.WATCHTOWER, Site.Kind.CAMP);
            case HOLLOWED_HALL -> EnumSet.of(Site.Kind.SEAT, Site.Kind.HAMLET);
            case RELIQUARY, STAR_TOMB, OVERGROWN_RELIQUARY -> EnumSet.of(Site.Kind.TOMB);
            case ASH_BURIED_VILLAGE -> EnumSet.of(Site.Kind.HAMLET);
            case BELL_TOWER -> EnumSet.of(Site.Kind.HAMLET);
            case TRAPPER_LODGE, COLD_CAMP -> EnumSet.of(Site.Kind.CAMP);
            case WAYSIDE_SHRINE -> EnumSet.of(Site.Kind.SHRINE);
            case SURVEY_POST -> EnumSet.of(Site.Kind.ROAD, Site.Kind.BRIDGE);
            case TUNING_TOWER -> EnumSet.of(Site.Kind.WATCHTOWER);
            case WORKSHOP_RUIN, OLD_WORKINGS -> EnumSet.of(Site.Kind.MINE);
            default -> EnumSet.noneOf(Site.Kind.class);
        };
    }

    BoundingBox box(BlockPos o) {
        return new BoundingBox(o.getX() - reach, o.getY() - below, o.getZ() - reach, o.getX() + reach, o.getY() + above, o.getZ() + reach);
    }

    public String id() {
        return id;
    }

    static LandmarkKind byId(String id) {
        for (LandmarkKind k : values()) {
            if (k.id.equals(id)) {
                return k;
            }
        }
        return null;
    }
}
