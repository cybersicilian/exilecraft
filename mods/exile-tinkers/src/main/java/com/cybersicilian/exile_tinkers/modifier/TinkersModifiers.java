package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;

/**
 * Smash, tolling, cling, uplift, unmoored, aegis, thunderstrike, shatter, broadhead, displace and the depth verbs
 * (wrecking, burrowing, abyssal sight, echolocation) are static modifiers; the rest are data in
 * {@code data/exile_tinkers/tinkering/modifiers} and only declared here so a missing file is logged.
 */
public final class TinkersModifiers {
    public static final ModifierId SMASH = new ModifierId(ExileTinkers.id("smash"));
    public static final ModifierId TOLLING = new ModifierId(ExileTinkers.id("tolling"));
    /** Bellwood's trait: double damage to what holds (Span keys, breakable boss zones, #3133). */
    public static final ModifierId UNPINNING = new ModifierId(ExileTinkers.id("unpinning"));
    /** Zanite's trait: a piton that stops a fall (#633). */
    public static final ModifierId CLING = new ModifierId(ExileTinkers.id("cling"));
    /** Gravitite's trait: full hits throw the target up (#633). */
    public static final ModifierId UPLIFT = new ModifierId(ExileTinkers.id("uplift"));
    /** Moonhorn's trait, the Selenarch's drop (Act 9, #2290): half again the damage on a target off the ground. */
    public static final ModifierId UNMOORED = new ModifierId(ExileTinkers.id("unmoored"));
    /** Immersive Armors' divine set: a hit glances off, then the ward recharges (docs/gear/immersive-armors.md). */
    public static final ModifierId AEGIS = new ModifierId(ExileTinkers.id("aegis"));
    /** Wither on hit; on armor, attackers wither and the wearer shrugs off Wither I (R3, #541; Immersive Armors' wither set). */
    public static final ModifierId WITHERING = new ModifierId(ExileTinkers.id("withering"));
    public static final ModifierId THUNDERSTRIKE = new ModifierId(ExileTinkers.id("thunderstrike"));
    /** The Undergarden's metals (#616): froststeel's Shatter is code; utherium's Rotbane and forgotten metal's
     * Homeground are data. */
    public static final ModifierId SHATTER = new ModifierId(ExileTinkers.id("shatter"));
    public static final ModifierId ROTBANE = new ModifierId(ExileTinkers.id("rotbane"));
    public static final ModifierId HOMEGROUND = new ModifierId(ExileTinkers.id("homeground"));
    /** Cinderite's trait (#1337): faster through Foundry stone than any other breaker head (data). */
    public static final ModifierId SLAGCUTTER = new ModifierId(ExileTinkers.id("slagcutter"));
    /** The Act 3, 6 and 8 fight verbs (#1073): amethyst bronze's broadhead and Enderite's Displace are code; the echo
     * shard's Hushed is a data modifier read by {@link Hushed}. */
    public static final ModifierId BROADHEAD = new ModifierId(ExileTinkers.id("broadhead"));
    public static final ModifierId DISPLACE = new ModifierId(ExileTinkers.id("displace"));
    /** Starsteel's trait, the Act 7 fight verb (#934): a full swing spends the mana bar to strike through armour. */
    public static final ModifierId RESONANT = new ModifierId(ExileTinkers.id("resonant"));
    /** Verdigris alloy's trait, the Act 3 fight verb (#934): stronger in clear daylight, on blades and plating. */
    public static final ModifierId SUNFED = new ModifierId(ExileTinkers.id("sunfed"));
    /** The depth drops' verbs (#347): heavyweight's Wrecking, corrodent teeth's Burrowing, abyssal amethyst's Abyssal
     * Sight and sculk bone's Echolocation are code; shadow silk's Shrouded and resonarium's Sonic Ward are data read by
     * {@link Shrouded} and {@link SonicWard}. */
    public static final ModifierId WRECKING = new ModifierId(ExileTinkers.id("wrecking"));
    public static final ModifierId BURROWING = new ModifierId(ExileTinkers.id("burrowing"));
    public static final ModifierId ABYSSAL_SIGHT = new ModifierId(ExileTinkers.id("abyssal_sight"));
    public static final ModifierId ECHOLOCATION = new ModifierId(ExileTinkers.id("echolocation"));
    /** The athame prefab's born trait (Hexalia, #1497): bleeds resin, cuts lotus, carves the ritual brazier. */
    public static final ModifierId RITUAL_EDGE = new ModifierId(ExileTinkers.id("ritual_edge"));
    /** The kelpweave blade prefab's born trait (Hexalia, #1497): a riptide lunge when wet, and mending when wet. */
    public static final ModifierId TIDE_LUNGE = new ModifierId(ExileTinkers.id("tide_lunge"));
    /** Hexalia prefabs' data traits (#1497): the thornbow's arrowless bleeding shots, the Moonweave set's longer brews
     * (read by Exile Core through #exile_core:lengthens_brews). */
    public static final ModifierId THORNSHOT = new ModifierId(ExileTinkers.id("thornshot"));
    public static final ModifierId MOONWOVEN = new ModifierId(ExileTinkers.id("moonwoven"));
    /** The class tool types' born verbs (#542, classtools/): the sling's slinging, the mace's denting, the whip's
     * marking, the Brass horn's call and the Lute's song. */
    public static final ModifierId SLINGING = new ModifierId(ExileTinkers.id("slinging"));
    public static final ModifierId DENTING = new ModifierId(ExileTinkers.id("denting"));
    public static final ModifierId MARKING = new ModifierId(ExileTinkers.id("marking"));
    public static final ModifierId CALL = new ModifierId(ExileTinkers.id("call"));
    public static final ModifierId SONG = new ModifierId(ExileTinkers.id("song"));
    /** The flail's born verb (#2488): hold use to whirl the head round you. */
    public static final ModifierId WHIRLING = new ModifierId(ExileTinkers.id("whirling"));
    /** The Thrummother's Dissonant drop (#2651): below a quarter of your health, hostile mobs near you freeze. */
    public static final ModifierId PIPING = new ModifierId(ExileTinkers.id("piping"));
    /** The Ooze Regent's Dissonant drop (#2732): the fifth gel-coated hit in 4 seconds roots a mob. */
    public static final ModifierId GUMMED = new ModifierId(ExileTinkers.id("gummed"));
    /** The Act 1-3 bosses' Dissonant-only drops (#1019, DESIGN-CALLS bosses 11), each set from its own modifier crystal:
     * the Tolling Ring's Afterring, the Foundry Keeper's Brittle Cast, the Slag Regent's Smother, the Gale Orrery's
     * Updraft. */
    public static final ModifierId AFTERRING = new ModifierId(ExileTinkers.id("afterring"));
    public static final ModifierId BRITTLE_CAST = new ModifierId(ExileTinkers.id("brittle_cast"));
    /** The Sapper Leviathan's Dissonant drop (#2999). */
    public static final ModifierId OVERREACH = new ModifierId(ExileTinkers.id("overreach"));
    /** The Iron Harrier's Dissonant-only drop (#3001): {@link WindwardModifier}. */
    public static final ModifierId WINDWARD = new ModifierId(ExileTinkers.id("windward"));
    /** The Crane Foreman's Dissonant-only drop (#3000): {@link PincerModifier}. */
    public static final ModifierId PINCER = new ModifierId(ExileTinkers.id("pincer"));
    /** The Hundredcar's Dissonant-only drop (#3078): {@link TailLampModifier}. */
    public static final ModifierId TAIL_LAMP = new ModifierId(ExileTinkers.id("tail_lamp"));
    public static final ModifierId SMOTHER = new ModifierId(ExileTinkers.id("smother"));
    /** The Dread Queen's (#3113): Dreadvelvet's trait, Heraldry (a mark an ally's next blow pays off), and her
     * Dissonant-only drop, Levied (a fifth more on a mounted foe). */
    public static final ModifierId HERALDRY = new ModifierId(ExileTinkers.id("heraldry"));
    public static final ModifierId LEVIED = new ModifierId(ExileTinkers.id("levied"));
    /** The Mother's (#3161): Gloamroot's trait, Taproot (a struck foe is held to the ground for 2 seconds). */
    public static final ModifierId TAPROOT = new ModifierId(ExileTinkers.id("taproot"));
    /** The Dread Lich's (#3201): Gravewax's trait, Hush (a struck foe cannot heal for 4 seconds), and his
     * Dissonant-only drop, Interred (a fifth more on a foe in a pit or a doorway). */
    public static final ModifierId HUSH = new ModifierId(ExileTinkers.id("hush"));
    public static final ModifierId INTERRED = new ModifierId(ExileTinkers.id("interred"));
    /** The Prism Choir's Dissonant-only drop (#3454): {@link ReturningModifier}, a shot that hits a block goes once more. */
    public static final ModifierId RETURNING = new ModifierId(ExileTinkers.id("returning"));
    /** The Archon's (#3454): Wakesteel's trait {@link PutBackModifier} and his Dissonant-only drop {@link RewakeModifier}. */
    public static final ModifierId PUT_BACK = new ModifierId(ExileTinkers.id("put_back"));
    public static final ModifierId REWAKE = new ModifierId(ExileTinkers.id("rewake"));
    /** The three Echoes' Dissonant-only drops (#3454): {@link AfterimageModifier}, {@link CloseOrderModifier},
     * {@link ThrownVoiceModifier}. */
    public static final ModifierId AFTERIMAGE = new ModifierId(ExileTinkers.id("afterimage"));
    public static final ModifierId CLOSE_ORDER = new ModifierId(ExileTinkers.id("close_order"));
    public static final ModifierId THROWN_VOICE = new ModifierId(ExileTinkers.id("thrown_voice"));
    /** The boss materials' traits (#3455): Warden carapace's Listening (what hunts you glows while you sneak still),
     * Tithebone's Denying (what strikes the wearer cannot heal) and dragon membrane's Wingbeat (one beat a glide). */
    public static final ModifierId LISTENING = new ModifierId(ExileTinkers.id("listening"));
    public static final ModifierId DENYING = new ModifierId(ExileTinkers.id("denying"));
    public static final ModifierId WINGBEAT = new ModifierId(ExileTinkers.id("wingbeat"));
    /** The Starborn Plate as plating (Ian 2026-12-14, #3509): {@link LodestarModifier}, a sneaking wearer draws in every
     * foe that sees them. */
    public static final ModifierId LODESTAR = new ModifierId(ExileTinkers.id("lodestar"));
    /** The Wither's and the Ender Dragon's Dissonant-only drops (#3455): {@link TithingModifier},
     * {@link AnchorlineModifier}. */
    public static final ModifierId TITHING = new ModifierId(ExileTinkers.id("tithing"));
    public static final ModifierId ANCHORLINE = new ModifierId(ExileTinkers.id("anchorline"));
    /** Kaplan's Dissonant-only drop (#1942, Ian 2026-12-13): {@link SmoulderModifier}. */
    public static final ModifierId SMOULDER = new ModifierId(ExileTinkers.id("smoulder"));
    /** The four Meridian Keepers' Dissonant-only drops (#3455): Winds' {@link CrosswindModifier} (the plan's
     * "Windward", a name the Harrier's drop holds), Tides' {@link UndertowModifier}, Suns' {@link GlareModifier} and
     * the Meridian's {@link LampbearerModifier}. */
    public static final ModifierId CROSSWIND = new ModifierId(ExileTinkers.id("crosswind"));
    public static final ModifierId UNDERTOW = new ModifierId(ExileTinkers.id("undertow"));
    public static final ModifierId GLARE = new ModifierId(ExileTinkers.id("glare"));
    public static final ModifierId LAMPBEARER = new ModifierId(ExileTinkers.id("lampbearer"));
    /** The three Reach bosses' Dissonant-only drops (#3459): the Escapement's {@link LockspringModifier}, the Crucible
     * Wyrm's {@link GaffModifier} and the Arc Tyrant's {@link ReturnStrokeModifier}. */
    public static final ModifierId LOCKSPRING = new ModifierId(ExileTinkers.id("lockspring"));
    public static final ModifierId GAFF = new ModifierId(ExileTinkers.id("gaff"));
    public static final ModifierId RETURN_STROKE = new ModifierId(ExileTinkers.id("return_stroke"));
    /** Cradling, the Gleam Consort's Dissonant-only drop (#3147): the chestplate that shares an ally's hit. */
    public static final ModifierId CRADLING = new ModifierId(ExileTinkers.id("cradling"));
    public static final ModifierId UPDRAFT = new ModifierId(ExileTinkers.id("gale_step"));
    /** The Ooze Regent's cured slime binding (#2732): one more upgrade slot (data). */
    public static final ModifierId CURED_BINDING = new ModifierId(ExileTinkers.id("cured_binding"));
    /** One Apotheosis socket per level; the bridge writes it to the stack's sockets component. */
    public static final ModifierId SOCKET = new ModifierId(ExileTinkers.id("socket"));
    /** The rawhide binding's trait: a tool used wet wears half as fast (data). */
    public static final ModifierId SHRINK_TIGHT = new ModifierId(ExileTinkers.id("shrink_tight"));
    /** Larvikite Caverns & Marble Galleries trophy modifiers: underground dark-sight, petrifying ward, phalanx breach. */
    public static final ModifierId SCHILLER_SIGHT = new ModifierId(ExileTinkers.id("schiller_sight"));
    public static final ModifierId GORGONS_GLARE = new ModifierId(ExileTinkers.id("gorgons_glare"));
    public static final ModifierId PHALANX_CAST = new ModifierId(ExileTinkers.id("phalanx_cast"));
    /** Infinity material's trait (#3246): takes no wear at all; data modifier in tinkering/modifiers/endless.json. */
    public static final ModifierId ENDLESS = new ModifierId(ExileTinkers.id("endless"));
    public static final List<ModifierId> RARITIES = List.of(
            new ModifierId(ExileTinkers.id("rarity_uncommon")),
            new ModifierId(ExileTinkers.id("rarity_rare")),
            new ModifierId(ExileTinkers.id("rarity_epic")),
            new ModifierId(ExileTinkers.id("rarity_mythic")));

    private TinkersModifiers() {
    }

    static void registerStatic(ModifierManager.ModifierRegistrationEvent event) {
        event.registerStatic(SMASH, new SmashModifier());
        event.registerStatic(TOLLING, new TollingModifier());
        event.registerStatic(UNPINNING, new UnpinningModifier());
        event.registerStatic(CLING, new ClingModifier());
        event.registerStatic(UPLIFT, new UpliftModifier());
        event.registerStatic(UNMOORED, new UnmooredModifier());
        event.registerStatic(AEGIS, new AegisModifier());
        event.registerStatic(THUNDERSTRIKE, new ThunderstrikeModifier());
        event.registerStatic(SHATTER, new ShatterModifier());
        event.registerStatic(BROADHEAD, new BroadheadModifier());
        event.registerStatic(DISPLACE, new DisplaceModifier());
        event.registerStatic(RESONANT, new ResonantModifier());
        event.registerStatic(SUNFED, new SunfedModifier());
        event.registerStatic(WRECKING, new WreckingModifier());
        event.registerStatic(BURROWING, new BurrowingModifier());
        event.registerStatic(ABYSSAL_SIGHT, new AbyssalSightModifier());
        event.registerStatic(SCHILLER_SIGHT, new SchillerSightModifier());
        event.registerStatic(GORGONS_GLARE, new GorgonsGlareModifier());
        event.registerStatic(PHALANX_CAST, new PhalanxCastModifier());
        event.registerStatic(ECHOLOCATION, new EcholocationModifier());
        event.registerStatic(RITUAL_EDGE, new RitualEdgeModifier());
        event.registerStatic(TIDE_LUNGE, new TideLungeModifier());
        // Every rod's born trait (fishing/RodKinds): the limb's material sets Fishing power. The kinds' own traits are data.
        event.registerStatic(com.cybersicilian.exile_tinkers.fishing.RodKinds.ANGLING, new com.cybersicilian.exile_tinkers.fishing.AnglingModifier());
        event.registerStatic(SLINGING, new com.cybersicilian.exile_tinkers.classtools.SlingingModifier());
        event.registerStatic(DENTING, new com.cybersicilian.exile_tinkers.classtools.DentingModifier());
        event.registerStatic(MARKING, new com.cybersicilian.exile_tinkers.classtools.MarkingModifier());
        event.registerStatic(CALL, new com.cybersicilian.exile_tinkers.classtools.CallModifier());
        event.registerStatic(SONG, new com.cybersicilian.exile_tinkers.classtools.SongModifier());
        event.registerStatic(WHIRLING, new com.cybersicilian.exile_tinkers.classtools.WhirlingModifier());
        event.registerStatic(PIPING, new PipingModifier());
        event.registerStatic(GUMMED, new GummedModifier());
        event.registerStatic(AFTERRING, new AfterringModifier());
        event.registerStatic(BRITTLE_CAST, new BrittleCastModifier());
        event.registerStatic(OVERREACH, new OverreachModifier());
        event.registerStatic(WINDWARD, new WindwardModifier());
        event.registerStatic(PINCER, new PincerModifier());
        event.registerStatic(TAIL_LAMP, new TailLampModifier());
        event.registerStatic(SMOTHER, new SmotherModifier());
        event.registerStatic(HERALDRY, new HeraldryModifier());
        event.registerStatic(LEVIED, new LeviedModifier());
        event.registerStatic(TAPROOT, new TaprootModifier());
        event.registerStatic(HUSH, new HushModifier());
        event.registerStatic(INTERRED, new InterredModifier());
        event.registerStatic(RETURNING, new ReturningModifier());
        event.registerStatic(PUT_BACK, new PutBackModifier());
        event.registerStatic(REWAKE, new RewakeModifier());
        event.registerStatic(AFTERIMAGE, new AfterimageModifier());
        event.registerStatic(CLOSE_ORDER, new CloseOrderModifier());
        event.registerStatic(THROWN_VOICE, new ThrownVoiceModifier());
        event.registerStatic(CRADLING, new CradlingModifier());
        event.registerStatic(LISTENING, new ListeningModifier());
        event.registerStatic(DENYING, new DenyingModifier());
        event.registerStatic(WINGBEAT, new WingbeatModifier());
        event.registerStatic(LODESTAR, new LodestarModifier());
        event.registerStatic(TITHING, new TithingModifier());
        event.registerStatic(ANCHORLINE, new AnchorlineModifier());
        event.registerStatic(SMOULDER, new SmoulderModifier());
        event.registerStatic(CROSSWIND, new CrosswindModifier());
        event.registerStatic(UNDERTOW, new UndertowModifier());
        event.registerStatic(GLARE, new GlareModifier());
        event.registerStatic(LAMPBEARER, new LampbearerModifier());
        event.registerStatic(LOCKSPRING, new LockspringModifier());
        event.registerStatic(GAFF, new GaffModifier());
        event.registerStatic(RETURN_STROKE, new ReturnStrokeModifier());
        event.registerStatic(UPDRAFT, new UpdraftModifier());
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) {
            com.cybersicilian.exile_tinkers.compat.botania.BotaniaTraits.register(event);
        }
        event.registerExpected(SOCKET);
        event.registerExpected(CURED_BINDING);
        event.registerExpected(ROTBANE);
        event.registerExpected(HOMEGROUND);
        event.registerExpected(SLAGCUTTER);
        event.registerExpected(SHRINK_TIGHT);
        event.registerExpected(WITHERING);
        event.registerExpected(Kindling.KINDLING);
        event.registerExpected(Hushed.HUSHED);
        event.registerExpected(Shrouded.SHROUDED);
        event.registerExpected(Shrouded.VEILED);
        event.registerExpected(THORNSHOT);
        event.registerExpected(MOONWOVEN);
        event.registerExpected(SonicWard.SONIC_WARD);
        event.registerExpected(Encore.ENCORE);   // #2069
        event.registerExpected(LeadLining.LEAD_LINED);
        event.registerExpected(GroundingBand.GROUNDING_BAND);   // #3453
        event.registerExpected(Respirator.RESPIRATOR);   // #935
        event.registerExpected(BeeProof.BEE_PROOF);   // #935: the apiarist's suit
        event.registerExpected(FurLining.FUR_LINED);
        event.registerExpected(ObsidianFacing.OBSIDIAN_FACED);   // #2986
        event.registerExpected(GunHats.BANDOLIER);
        event.registerExpected(GunHats.OPENING_SHOT);
        event.registerExpected(Conduction.LIGHTNING_ROD);
        event.registerExpected(GoggleLens.GOGGLES);   // #2503
        event.registerExpected(Spectralibur.SPECTRALIBUR);   // #2503
        event.registerExpected(ENDLESS);   // Infinity material trait (#3246)
        RARITIES.forEach(event::registerExpected);
    }

    public static void register(ModifierManager.ModifierRegistrationEvent event) {
        registerStatic(event);
    }
}
