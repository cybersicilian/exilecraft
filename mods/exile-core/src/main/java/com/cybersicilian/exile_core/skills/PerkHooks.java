package com.cybersicilian.exile_core.skills;

/**
 * Registers the perk verbs wired for the make and odd-jobs follow-ups (#1819, #1821, #1837), so each batch adds its classes
 * here instead of another line in {@code ExileCore}. Hooks that live inside another system (Larder Lord in
 * {@code food/StoredFood}, Grit in {@code combat/ClassAccessories}, Campfire Song in {@code event/NicheMods}) are
 * called from there and need nothing here.
 */
public final class PerkHooks {
    private PerkHooks() {}

    public static void init(net.neoforged.bus.api.IEventBus modBus) {
        com.cybersicilian.exile_core.world.bloom.GardenView.init(modBus);
        PerkAction.init(modBus);
        PreservePerks.init();   // Preserving: Cut Away
        SongPerks.init();       // Musicianship: Perfect Pitch (Campfire Song is called from NicheMods)
        StarPerks.init();       // Stargazing: Lunar Calendar
        HoardPerks.init();      // Hoarding: Jealous, Guard Dog
        GiftPerks.init();       // Gift Giving: Token
        DyePerks.init();        // Dyeing: Dip; Tailoring: Dye Vats
        AffinityPerks.init();   // Grounding: Rubber Soles; Spellshock: Read It; Under Pressure: Equalise (#1837)
        SmithingMakePerks.init(); // Smithing: Field Rivets, Layering, Tempered Shell, Maker's Mark, Forge Welding, Slag Glass (#1819)
        com.cybersicilian.exile_core.alchemy.AlchemyPerks.init(); // Alchemy: Infusion, Cask Ageing, Essences (#1819)
        com.cybersicilian.exile_core.chemistry.ChemistryPerks.init(); // Chemistry: Streak Reader, Nose for It, Assay Grade, Flash Test (#1819)
        TailoringPerks.init();  // Tailoring: Upholstery, Resonant Weave, Tanning Pits, Tooling (#1819)
        GemcuttingPerks.init(); // Gemcutting: Cleave Rough, Crack Geode, Bezel, Inlay, Facet Choice, Recut, Matched Set, Resonant Cut, Fossil Hunter, Specimen Case (#1819)
        GunsmithingPerks.init(); // Gunsmithing: Choke Bore, Swivel Mount, Twin Barrel, Hand Cannon, Clockwork Feed, Many-Lock, Paper Cartridges, Metal Rounds, Loads, Coated Rounds, Resonant Rounds (#1819)
        com.cybersicilian.exile_core.food.EatingPerks.init(); // Eating: Sniff, Leftovers, Spread, Eating Contest (#1821)
        com.cybersicilian.exile_core.implant.CyberneticsPerks.init(); // Cybernetics: Phantom Feel, Interface, Hardened, Uplink (#1821)
        OddJobsWaveThreePerks.init(); // Firemaking, Spelunking, Hugging, Licking, Getting Ambushed, Improvised Armour, Rustling, Pyrotechnics, Vandalism (#1821)
        OddJobsWaveFourPerks.init();  // Bomb Squad, Fasting, Grave Robbing, Insomnia, Gossip, Petting, Plundering, Waste Management, Hats (#1821)
        OddJobsWaveFivePerks.init();  // Bird Feeding, Bounty Hunting, Bribery, Burglary, Carousing, Hoarding (#1821)
        ExplorationPerks.init();      // Exploration: Contour, Naturalist, Blaze Trail, Map Sense, Echo Runner, Atlas Keeper, Worldwalker (#1818)
        ArcanaCraftPerks.init();      // Arcana: all 13 remaining Scribe, Attuner, and Crystalwright perks (#1819)
        ConstructionCraftPerks.init(); // Construction: all 13 remaining Carpenter, Mason, and Glazier perks (#1819)
        EngineeringWavePerks.init();  // Engineering: all 14 remaining Mechanic, Electrician, and Architect perks (#1819)
        SuperAndFightWaveOnePerks.init(); // Super (100% live) + Archery, Throwing, Warding, Gunnery, Sentinel, Channeling (#2421)
        FightWaveTwoPerks.init();     // Fight completion: Siegecraft, Performance, Summoning (100% of Fight live, #2421)
        OddJobsWaveSixPerks.init();   // Bushcraft, Caravaneering, Coaching, Curating, Disguise, Doing Time, Fermentation (#1821)
        OddJobsWaveSevenPerks.init(); // Forgery, Freeloading, Gardening, Getting Lost, Gift Giving, Highway Robbery, Hitchhiking, Hosting (#1821)
        OddJobsWaveEightPerks.init(); // Hydrology, Improvised Weapons, Intimidation, Logistics, Masonry, Middle Management, Musicianship, Napping, Pest Control (#1821)
        OddJobsWaveNinePerks.init();  // Photography, Pottery, Preserving, Programming, Property, Riding, Rummaging, Salvage (#1821)
        Stance.init();                // crouch and sprint edges, read by StancePerks: register before it (#3461)
        StancePerks.init();           // Tuck, Duck, Set Your Feet, Duck Dive, Off the Blocks, Ground Tie, Flare Out, Kick Over, Slam the Door (#3461)
        HandVerbPerks.init();         // Bite the Coin, Test Pit, Blow on It, Singe, Snuff, Listen, Shake It, Water Level, Plumb Bob, Dress Stone, Compost, Tie It Off, Savour, Flour Dust (#3461)
        WeatherAndSensePerks.init();  // Smell Rain, Count the Seconds, One Eye Open, Soul Sight, Dark Eyes, Sniff Powder, Dowse, Read the Smoke (#3461)
        com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks.init(); // Litmus (both), Scratch Test, Waft, Sand Bucket (#3461)
        BuilderPerks.init();          // Architect: String Line, Free Hand, Course by Course (#3461)
        FieldcraftPerks.init();       // Breakfall, Quiet Loose, Sound the Ford, Pace Count, Dibble, Ear to the Ground, Underhand, Walking Staff, Signal Fire, Weather Sign (#3461)
        HandlerPerks.init();          // Feed Bucket, Knee Halter, Check the Teeth, Laying On, Ring Test, Unpick, Cut Thong (#3461)
        RoughLivingPerks.init();      // Take Your Pulse, Warm Up, Stamp Your Feet, Huddle, Straw Stuffing, Drop a Stone, Sleep Rough, Shake Dry (#3461)
        OddJobsWaveTenPerks.init();   // Skating, Snowball Fights, Stargazing, Tax Evasion, Teaching, Tidying, Trapfinding, Undertaking, Watchkeeping (100% of all 1,194 perks live!, #1821)
    }
}
