package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.alchemy.SenseVerbs;
import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.net.PrivateGlow;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The verbs a lever set names that need code of their own (docs/characters.md); everything else a species or trait
 * does is an attribute, sickness or damage lever. This class holds their ids and what they do once a second; what they
 * do in a fight is {@link StrikeVerbs}, to the body itself {@link BodyVerbs}, and where armour doesn't fit
 * {@link BareBody}; {@link PeopleVerbs} holds the rest of the peoples', {@link BoonVerbs} the boons' and
 * {@link FlawVerbs} the flaws' and {@link OddVerbs} the second pass of classes and species'. Ask with {@link Characters#has}.
 */
public final class CharacterVerbs {
    /** Mosskin: standing in daylight under open sky feeds you. */
    static final String SUN_FED = "sun_fed";
    static final String DEEP_GILLS = "deep_gills";
    /** Tidekin: twenty minutes out of water and rain leave you slow and weak until you are wet again. */
    static final String DRIES_OUT = "dries_out";
    /** Duskfolk: out from under the sky (underground, indoors) you see in the dark. */
    static final String DARKSIGHT = "darksight";
    /** Duskfolk: open daylight saps your strength. */
    static final String SUN_BLIND = "sun_blind";
    /** Cinderborn: water and rain sap your strength and slow you while you are wet. */
    static final String DOUSED = "doused";
    /** Drakekin: where snow falls, under open sky, you are slow and weak. */
    static final String COLD_BLOODED = "cold_blooded";
    /** Drakekin: sneak and use an empty hand to breathe a cone of flame ({@link StrikeVerbs}). */
    static final String BREATH = "breath";
    /** Grimalkin: the first nine killing blows leave you at one heart ({@link BodyVerbs}). */
    static final String NINE_LIVES = "nine_lives";
    /** Aerieborn: glide as on an elytra, with none worn (elytra.BackFlight). */
    public static final String WINGS = "wings";
    /** Aurochs: whoever strikes you up close is butted back and hurt ({@link StrikeVerbs}). */
    static final String HORNS = "horns";
    /** Coilkin: a foe you strike up close is held fast a moment ({@link StrikeVerbs}). */
    static final String COILS = "coils";
    /** Mantlefolk: every accessory slot is open from the start. */
    static final String EIGHT_ARMS = "eight_arms";
    /** Myrmid: bare hands dig as a stone pick and shovel, and harder ones with levels ({@link BodyVerbs}). */
    static final String MANDIBLES = "mandibles";
    /** Myrmid: nothing hastens, slows or teleports you ({@link BodyVerbs}). */
    static final String SET_PACE = "set_pace";
    /** Barrowkin: no bodily needs (body.Needs). */
    static final String UNFED = "unfed";
    /** Barrowkin: no brew can be drunk ({@link BodyVerbs}). */
    static final String DRY = "dry";
    /** Gravewoken: a kill mends your wounds ({@link BodyVerbs}). */
    static final String FED_BY_DEATH = "fed_by_death";
    /** Gravewoken: no medicine, brew or spell heals you ({@link BodyVerbs}, body.ExileBody). */
    public static final String UNMENDABLE = "unmendable";
    /** Smokeborn: when Resonance runs low, hearts burn into it, never past half. */
    static final String BLOOD_FIRE = "blood_fire";
    /** Fellborn: boons and flaws wake as the character grows. */
    static final String TURNING_BLOOD = "turning_blood";
    /** Fenhulk: wounds close by themselves while there are calories to burn. */
    static final String KNITTING = "knitting";
    /** Fenhulk: calories burn twice as fast. */
    static final String EATS_FOR_TWO = "eats_for_two";
    /** Scentfolk: crouched still, the living things near you show through walls. */
    static final String KEEN_NOSE = "keen_nose";
    /** Runehand: the screens that charge Resonance charge you none (Exile Tinkers' ResonanceCosts). */
    public static final String RUNE_HAND = "rune_hand";
    /** Runehand: no spell can be cast from a tome (compat/irons). */
    public static final String TOMELESS = "tomeless";
    /** Shardborn: magic strikes half as hard and the rest fills your Resonance ({@link StrikeVerbs}). */
    static final String DRINKS_MAGIC = "drinks_magic";
    /** Smallfolk: meat and fish make you sick ({@link BodyVerbs}). */
    static final String GRAZER = "grazer";
    /** Kobold: foes notice you from half as far ({@link StrikeVerbs}). */
    static final String UNNOTICED = "unnoticed";
    /** Graven: poison and withering never take you ({@link BodyVerbs}). */
    static final String STONE_FLESH = "stone_flesh";

    /** A share of the calorie reserve the sun gives each second (about half of it over a sunny day's ten minutes). */
    static final double SUN_SHARE_PER_SECOND = 0.0008;
    static final int DRY_TICKS = 20 * 60 * 20;
    /** Smokeborn: below this share of the bar hearts burn, a heart every two seconds for an eighth of the bar. */
    static final double FIRE_BELOW = 0.25, FIRE_GIVES = 0.125;
    static final float FIRE_COST = 2f;
    /** Fenhulk: half a heart closes this often. */
    static final int KNIT_TICKS = 80;
    static final double BURNS = 2;
    /** Fellborn: the character levels a boon wakes at, and whether a flaw wakes with it. */
    static final int[] TURN_AT = {10, 25, 45};
    static final boolean[] TURN_FLAW = {true, false, true};
    static final double NOSE_RANGE = 16;

    /** Where each crouching player stood a second ago, who hasn't moved since, and whose outlines are its own verbs'. */
    private static final Map<UUID, Vec3> STOOD = new ConcurrentHashMap<>();
    private static final Set<UUID> STILL = ConcurrentHashMap.newKeySet(), SCENTING = ConcurrentHashMap.newKeySet();
    /** What other systems show a player through walls, lit with the species' own ({@link #sight}). */
    private static final List<Function<ServerPlayer, ? extends Collection<? extends Entity>>> SIGHTS = new CopyOnWriteArrayList<>();
    private static final List<java.util.function.Predicate<ServerPlayer>> DARK_EYES = new CopyOnWriteArrayList<>();

    private CharacterVerbs() {}

    static void init(IEventBus modBus) {
        Needs.exempt(p -> Characters.has(p, UNFED));
        NeoForge.EVENT_BUS.register(new StrikeVerbs());
        NeoForge.EVENT_BUS.register(new BodyVerbs());
        NeoForge.EVENT_BUS.register(new PeopleVerbs());
        NeoForge.EVENT_BUS.register(new BoonVerbs());
        NeoForge.EVENT_BUS.register(new KnackVerbs());
        NeoForge.EVENT_BUS.register(new FlawVerbs());
        NeoForge.EVENT_BUS.register(new FlawEvents());
        NeoForge.EVENT_BUS.register(new OddVerbs());
        sight(BoonVerbs::scout);
        WrittenFeatVerbs.init();   // feats written for the pool, brought into play (#3461)
        CreatureFeatVerbs.init();  // pool feats of creatures and finding: Purr, Pig Caller, Bleat, Bee Beard, Mason's Ear, ... (#3461)
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                BackgroundPick.grantBoon(p);
                FlawEvents.restore(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) clearTransient(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) FlawEvents.restore(p);
        });
        StrikeVerbs.init(modBus);
    }

    /** Local observations belong to the outgoing body, not the account that will wake next. */
    static void clearTransient(ServerPlayer p) {
        UUID account = p.getUUID();
        STOOD.remove(account);
        STILL.remove(account);
        SCENTING.remove(account);
        com.cybersicilian.exile_core.skills.WerewolfHunt.forget(account);
        OddVerbs.forget(account);
        PeopleVerbs.forget(account);
        CreatureFeatVerbs.forget(account);
        WrittenFeatVerbs.forget(account);
        FlawVerbs.forget(p);
        FlawEvents.forget(p);
    }

    static void tick(ServerPlayer p) {
        if (!Characters.created(p)) return;
        stand(p);
        if (has(p, SUN_FED)) sunFeed(p);
        if (has(p, DRIES_OUT)) dryOut(p);
        if (has(p, DEEP_GILLS) && p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                && !p.hasEffect(MobEffects.WATER_BREATHING))
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, false));
        if (has(p, DARKSIGHT) || has(p, BoonVerbs.NIGHT_EYES) || darkEyed(p)) darksight(p);
        if (has(p, SUN_BLIND) && underOpenDay(p)) sap(p, false);
        if (has(p, DOUSED) && p.isInWaterRainOrBubble()) sap(p, true);
        if (has(p, COLD_BLOODED) && inSnowCountry(p)) {
            sap(p, true);
            ExileHints.fire(p, "exile_core:character", "cold_blooded");
        }
        if (has(p, BLOOD_FIRE) && p.tickCount % 40 == 0) bloodFire(p);
        if (has(p, TURNING_BLOOD)) turn(p);
        if (has(p, KNITTING) && p.tickCount % KNIT_TICKS == 0 && p.isAlive() && fed(p)) BodyVerbs.pulse(p, false);
        ExileXp.of(p).calories().setBurn((has(p, EATS_FOR_TWO) ? BURNS : 1)
                * com.cybersicilian.exile_core.skills.Overachiever.appetite(p));
        outline(p);
        PeopleVerbs.tick(p);
        BoonVerbs.tick(p);
        FlawVerbs.tick(p);
        FlawEvents.travel(p);
        OddVerbs.tick(p);
        AccessoryPool.open(p, has(p, EIGHT_ARMS));
        BareBody.tick(p);
    }

    private static boolean has(ServerPlayer p, String verb) { return Characters.has(p, verb); }

    static boolean underOpenDay(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        return LocalSky.dayAt(level, p.blockPosition()) && !level.isRainingAt(p.blockPosition()) && level.canSeeSky(p.blockPosition().above());
    }

    private static boolean inSnowCountry(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        return level.canSeeSky(p.blockPosition().above())
                && level.getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition());
    }

    /** Out under the sky at night with any moon up and no rain: light enough for night eyes. */
    private static boolean moonlit(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        return !LocalSky.dayAt(level, p.blockPosition()) && level.getMoonBrightness() > 0 && !level.isRainingAt(p.blockPosition());
    }

    /**
     * Night vision where the body's own eyes serve: a Duskfolk's with no sky overhead, night eyes by the moon. Long
     * enough not to flicker, ambient so a drunk potion is never taken.
     */
    private static void darksight(ServerPlayer p) {
        // a form's eyes (the vampire's Dark Sight, #1108) serve wherever they say, sky or no sky
        boolean sky = p.serverLevel().canSeeSky(p.blockPosition().above());
        boolean dark = darkEyed(p) || (sky ? has(p, BoonVerbs.NIGHT_EYES) && moonlit(p) : has(p, DARKSIGHT));
        MobEffectInstance on = p.getEffect(MobEffects.NIGHT_VISION);
        if (dark && (on == null || on.isAmbient() && on.getDuration() < 300)) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, true));
        } else if (!dark && on != null && on.isAmbient()) {
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** A species' price that saps strength for as long as its condition holds (and slows too, if {@code slow}). */
    static void sap(ServerPlayer p, boolean slow) {
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
        if (slow) {
            boolean limp = has(p, FlawVerbs.OLD_WOUND) && Sky.wetFromSky(p.level(), p.blockPosition());
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, limp ? 1 : 0, true, false, true));
        }
    }

    private static void sunFeed(ServerPlayer p) {
        if (!underOpenDay(p)) return;
        PlayerData data = ExileXp.of(p);
        if (data.needsOff()) return;
        data.calories().eat(data.calories().max() * SUN_SHARE_PER_SECOND);
    }

    private static void dryOut(ServerPlayer p) {
        CharacterData d = p.getData(Characters.DATA);
        if (p.isInWaterRainOrBubble()) {
            d.dryTicks = 0;
            return;
        }
        d.dryTicks += 20;
        if (d.dryTicks < DRY_TICKS) return;
        if (d.dryTicks == DRY_TICKS) {   // gills going dry flop like a landed fish; the Notes say why, once
            p.playNotifySound(SoundEvents.COD_FLOP, SoundSource.PLAYERS, 0.8F, 0.8F);
            ExileHints.fire(p, "exile_core:character", "drying");
        }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
    }

    /** Still magic for death messages, but a price rather than an incoming spell. */
    static final class BloodCost extends DamageSource {
        BloodCost(ServerPlayer p) { super(p.damageSources().source(DamageTypes.MAGIC).typeHolder()); }
    }

    /** Below a quarter of the bar a heart burns into it, never past half of what the body holds. */
    private static void bloodFire(ServerPlayer p) {
        int cap = ResonancePool.capacity(p);
        if (cap <= 0 || ResonancePool.amount(p) >= cap * FIRE_BELOW || p.isCreative() || p.isSpectator()) return;
        if (p.getHealth() - FIRE_COST < p.getMaxHealth() / 2) return;
        if (!p.hurt(new BloodCost(p), FIRE_COST)) return;
        ResonancePool.add(p, Math.max(1, (int) (cap * FIRE_GIVES)));
        Cue.motes(p.serverLevel(), p.position().add(0, 1.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 8, 0.3);
        ExileHints.fire(p, "exile_core:character", "blood_fire");
    }

    /** At each turning a boon the character doesn't hold wakes in it, and at the first and the last a flaw too. */
    private static void turn(ServerPlayer p) {
        CharacterData d = p.getData(Characters.DATA);
        Progress progress = ExileXp.of(p).progress();
        if (d.turnings >= TURN_AT.length || progress.characterLevel() < TURN_AT[d.turnings]) return;
        boolean flawToo = TURN_FLAW[d.turnings++];
        List<String> boons = new ArrayList<>();
        for (Feats.Feat f : SkillTable.feats().values()) {
            if (!progress.hasFeat(f.id()) && CharacterTable.traits().value(f.id()) == 1 && !BackgroundPick.blocked(p, f.id())) boons.add(f.id());
        }
        if (!boons.isEmpty()) progress.takeBoon(boons.get(p.getRandom().nextInt(boons.size())));
        if (flawToo) {
            List<String> flaws = new ArrayList<>();
            String own = SkillTable.backgrounds().containsKey(progress.background())
                    ? d.classFlaw(SkillTable.backgrounds().get(progress.background())) : "";
            for (Flaw f : CharacterTable.flaws().values()) {
                if (f.pickable(d.species) && CharacterTable.traits().value(f.id()) == 1 && !d.flaws.contains(f.id()) && !f.id().equals(own)
                        && !BackgroundPick.blocked(p, f.id())) flaws.add(f.id());
            }
            if (!flaws.isEmpty()) d.flaws.add(flaws.get(p.getRandom().nextInt(flaws.size())));
        }
        Cue.burst(p.serverLevel(), p.position().add(0, 1.2, 0), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 0.6f, 0.7f,
                ParticleTypes.CRIMSON_SPORE, 40);
        ExileHints.fire(p, "exile_core:character", "turning");
        p.syncData(Characters.DATA);   // every client grows the horns a step (#1744)
        Characters.reapply(p);
    }

    static boolean fed(ServerPlayer p) {
        PlayerData data = ExileXp.of(p);
        return data.needsOff() || !data.calories().empty();
    }

    /** Notes whether the player has stayed put at a crouch since the last second. */
    private static void stand(ServerPlayer p) {
        Vec3 was = p.isCrouching() ? STOOD.put(p.getUUID(), p.position()) : STOOD.remove(p.getUUID());
        if (p.isCrouching() && was != null && was.distanceToSqr(p.position()) < 0.01) STILL.add(p.getUUID());
        else STILL.remove(p.getUUID());
    }

    /** Whether the player is crouching and hasn't moved for a second. */
    static boolean still(Player p) { return STILL.contains(p.getUUID()) && p.isCrouching(); }

    /**
     * Adds something another system shows a player through walls, to them alone (a werewolf's Keen Nose, a lich's Grave
     * Sight): asked once a second, lit together with the species' outlines, since one player has one private glow.
     */
    public static void sight(Function<ServerPlayer, ? extends Collection<? extends Entity>> source) { SIGHTS.add(source); }

    /**
     * Registers eyes that serve in the dark by something other than species (a form's: the vampire's Dark Sight,
     * #1108): while {@code serve} holds for a player they keep the same ambient night vision as darksight, with no
     * flicker between the two, and it lapses within twenty seconds once it stops holding.
     */
    public static void darkEyes(java.util.function.Predicate<ServerPlayer> serve) { DARK_EYES.add(serve); }

    private static boolean darkEyed(ServerPlayer p) {
        for (java.util.function.Predicate<ServerPlayer> eyes : DARK_EYES) if (eyes.test(p)) return true;
        return false;
    }

    /**
     * What shows through walls to this player alone: living things a still nose sorts out, the kind it bears a grudge,
     * and what each {@link #sight} shows them.
     */
    private static void outline(ServerPlayer p) {
        if (SenseVerbs.soulsighted(p)) return;
        Set<Entity> lit = new HashSet<>(BoonVerbs.grudged(p));
        lit.addAll(OddVerbs.marked(p));
        for (Function<ServerPlayer, ? extends Collection<? extends Entity>> sight : SIGHTS) lit.addAll(sight.apply(p));
        if (has(p, KEEN_NOSE) && still(p)) {
            lit.addAll(p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(NOSE_RANGE),
                    l -> l != p && l.isAlive() && !(l instanceof ArmorStand) && l.distanceTo(p) <= NOSE_RANGE));
        }
        if (!lit.isEmpty()) {
            PrivateGlow.show(p, lit);
            SCENTING.add(p.getUUID());
        } else if (SCENTING.remove(p.getUUID())) {
            PrivateGlow.clear(p);
        }
    }

    /** Whether the player's outlines are its own verbs', so nothing else puts them out. */
    public static boolean scenting(ServerPlayer p) { return SCENTING.contains(p.getUUID()); }
}
