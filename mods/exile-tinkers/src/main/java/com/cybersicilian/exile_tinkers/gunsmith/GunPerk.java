package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import java.util.List;
import java.util.Optional;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

/**
 * One gun perk (#609, docs/warfare.md "Perks become vise modifiers"): Superb Warfare's perks, made ours and seated in
 * any gun at the gunsmith's vise, on Iron's Arms and Create: Gunsmithing guns alike ({@link GunPerks}). A perk is
 * data on the gun, not a modifier of either mod, so one effect path serves both: its rounds' damage is scaled where
 * they hit ({@link #damage}), a hit may leave an effect ({@link #onHit}), a kill may do something for the shooter
 * ({@link #onKill}), and the shot itself may change as the gun's forms change it ({@link #shot}: fire rate, damage by
 * the magazine). One perk of each {@link Kind} per gun, as in Superb Warfare.
 *
 * @param id     the item's path, also the perk's id on the gun
 * @param kind   which of the gun's three perk places it takes
 * @param act    its act (ledger row in guns.csv; the recipe is the gate)
 * @param damage how much harder a round of this gun hits this target (1 = unchanged)
 * @param onHit  what a landed round does besides its damage (nothing for most)
 * @param onKill what a kill with the gun does for the shooter (nothing for most)
 * @param shot   conditional shot effects, joined to the gun's form effects per shot ({@code ShotMemory.effects}); never
 *               {@link GunForm.When#ALWAYS}, so they are never baked into the build
 */
public record GunPerk(String id, Kind kind, int act, Damage damage, OnHit onHit, OnKill onKill, List<GunForm.Effect> shot) {
    /** Superb Warfare's three perk places: what the round is, what the gun does, how hard it hits. */
    public enum Kind { AMMO, FUNCTION, DAMAGE }

    /** A perk that only scales damage. */
    public GunPerk(String id, Kind kind, int act, Damage damage) {
        this(id, kind, act, damage, h -> { }, (s, g) -> { });
    }

    /** A perk that acts where its rounds land, and on kills, but leaves the shot alone. */
    public GunPerk(String id, Kind kind, int act, Damage damage, OnHit onHit, OnKill onKill) {
        this(id, kind, act, damage, onHit, onKill, List.of());
    }

    /** A perk that changes only the shot. */
    private static GunPerk shotOnly(String id, Kind kind, int act, GunForm.Effect effect) {
        return new GunPerk(id, kind, act, h -> 1.0, h -> { }, (s, g) -> { }, List.of(effect));
    }

    /**
     * One round landing: who it hit, who fired it (null when no living shooter), whether it struck the head (the
     * impact point at or above the target's eyes less a quarter block) or the gut (between 30% and 70% of the
     * target's height), how many kills the shooter has in their open kill window (0 when shut), and how many hits in
     * a row the shooter has already landed on this same target (0 on the first); {@code melee} is a bayonet blow with
     * the gun in hand rather than a round (only the bayonet perks weigh those).
     */
    public record Hit(LivingEntity target, LivingEntity shooter, boolean headshot, boolean gutshot, int streak, int chain,
                      boolean melee) {
        /** A round's hit (not the bayonet). */
        public Hit(LivingEntity target, LivingEntity shooter, boolean headshot, boolean gutshot, int streak, int chain) {
            this(target, shooter, headshot, gutshot, streak, chain, false);
        }

        /** A hit with no gut-shot test, no chain, and a kill window that is open (one kill) or shut. */
        public Hit(LivingEntity target, LivingEntity shooter, boolean headshot, boolean afterKill) {
            this(target, shooter, headshot, false, afterKill ? 1 : 0, 0);
        }

        /** Whether the shooter's kill window is open. */
        public boolean afterKill() {
            return streak > 0;
        }
    }

    /** A round's damage multiplier for one hit. */
    @FunctionalInterface
    public interface Damage {
        double against(Hit hit);
    }

    /** What a landed round does besides its damage. */
    @FunctionalInterface
    public interface OnHit {
        void landed(Hit hit);
    }

    /** What a kill with the gun does for the shooter; {@code held} is the shooter's main-hand stack (maybe not a gun). */
    @FunctionalInterface
    public interface OnKill {
        void killed(LivingEntity shooter, ItemStack held);
    }

    /** Silver Round: undead take half again as much. */
    public static final GunPerk SILVER_ROUND = new GunPerk("silver_round", Kind.AMMO, 2,
            h -> h.target().getType().is(EntityTypeTags.UNDEAD) ? 1.5 : 1.0);
    /** JHP Round: up to half again against bare flesh, nothing extra against 20 armour (a full diamond suit). */
    public static final GunPerk JHP_ROUND = new GunPerk("jhp_round", Kind.AMMO, 2,
            h -> 1.0 + 0.5 * Math.max(0.0, 1.0 - h.target().getArmorValue() / 20.0));
    /** Monster Hunter: a fifth more against anything hostile. */
    public static final GunPerk MONSTER_HUNTER = new GunPerk("monster_hunter", Kind.DAMAGE, 2,
            h -> h.target() instanceof Enemy ? 1.2 : 1.0);

    /** Head Seeker: a third more on a headshot. */
    public static final GunPerk HEAD_SEEKER = new GunPerk("head_seeker", Kind.FUNCTION, 3,
            h -> h.headshot() ? 1.3 : 1.0);
    /** Kill Clip: for five seconds after a kill with this gun, its rounds hit a quarter harder. */
    public static final GunPerk KILL_CLIP = new GunPerk("kill_clip", Kind.DAMAGE, 3,
            h -> h.afterKill() ? 1.25 : 1.0);

    /** How long a Riot Round's slowness and weakness last, in ticks. */
    static final int RIOT_TICKS = 60;
    /** Riot Round: a third more against illagers (the Hollowed), and every hit slows and weakens for three seconds. */
    public static final GunPerk RIOT_ROUND = new GunPerk("riot_round", Kind.AMMO, 1,
            h -> h.target().getType().is(EntityTypeTags.ILLAGER) ? 1.3 : 1.0,
            h -> {
                h.target().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RIOT_TICKS, 0), h.shooter());
                h.target().addEffect(new MobEffectInstance(MobEffects.WEAKNESS, RIOT_TICKS, 0), h.shooter());
            },
            (s, g) -> { });
    /** Aqua Round: half again against water creatures, a fifth more against anything else standing in water. */
    public static final GunPerk AQUA_ROUND = new GunPerk("aqua_round", Kind.AMMO, 3,
            h -> h.target().getType().is(EntityTypeTags.AQUATIC) ? 1.5 : h.target().isInWater() ? 1.2 : 1.0);
    /** Vorpal: half again against bosses ({@code #c:bosses}). */
    public static final GunPerk VORPAL = new GunPerk("vorpal", Kind.DAMAGE, 5,
            h -> h.target().getType().is(Tags.EntityTypes.BOSSES) ? 1.5 : 1.0);
    /** Gutshot Straight: a fifth more on a gut shot. */
    public static final GunPerk GUTSHOT_STRAIGHT = new GunPerk("gutshot_straight", Kind.FUNCTION, 4,
            h -> h.gutshot() ? 1.2 : 1.0);
    /** Killing Tally: a tenth more for each kill in the open kill window, up to five. */
    public static final GunPerk KILLING_TALLY = new GunPerk("killing_tally", Kind.DAMAGE, 4,
            h -> 1.0 + 0.1 * Math.min(h.streak(), 5));
    /** Target Lock: a tenth more for each earlier hit in a row on the same target, up to four. */
    public static final GunPerk TARGET_LOCK = new GunPerk("target_lock", Kind.DAMAGE, 4,
            h -> 1.0 + 0.1 * Math.min(h.chain(), 4));

    /** How much a Heal Clip kill heals the shooter, and players near them by half that. */
    static final float HEAL_CLIP_HEALTH = 4F;
    /** How near (blocks) an ally must be for Heal Clip's share. */
    static final double HEAL_CLIP_RANGE = 8;
    /** Heal Clip: a kill heals the shooter two hearts and every other player within eight blocks one. */
    public static final GunPerk HEAL_CLIP = new GunPerk("heal_clip", Kind.FUNCTION, 4, h -> 1.0, h -> { },
            (s, g) -> {
                s.heal(HEAL_CLIP_HEALTH);
                for (Player p : s.level().getEntitiesOfClass(Player.class, s.getBoundingBox().inflate(HEAL_CLIP_RANGE))) {
                    if (p != s) p.heal(HEAL_CLIP_HEALTH / 2);
                }
            });
    /** Subsistence: a kill refills the gun in hand at once, at most once every {@link GunPerks#SUBSISTENCE_REST} ticks. */
    public static final GunPerk SUBSISTENCE = new GunPerk("subsistence", Kind.FUNCTION, 3, h -> 1.0, h -> { },
            GunPerks::subsist);

    /** Desperado: for five seconds after a kill, the gun fires a third faster (Iron's Arms; NTGL's rate is build-time). */
    public static final GunPerk DESPERADO = shotOnly("desperado", Kind.FUNCTION, 5,
            new GunForm.Effect(GunForm.When.BLOODED, GunForm.Stat.FIRE_RATE, GunForm.Op.MULTIPLY, 1.3));
    /** High Impact Reserves: the magazine's last round hits half again as hard. */
    public static final GunPerk HIGH_IMPACT_RESERVES = shotOnly("high_impact_reserves", Kind.DAMAGE, 3,
            new GunForm.Effect(GunForm.When.LAST_ROUND, GunForm.Stat.DAMAGE, GunForm.Op.MULTIPLY, 1.5));
    /** Fair Means: the second hit in a row on one target lands a third harder. */
    public static final GunPerk FAIR_MEANS = new GunPerk("fair_means", Kind.DAMAGE, 3,
            h -> h.chain() == 1 ? 1.3 : 1.0);
    /** Fourth Time's the Charm: every fourth headshot in a row refills the gun in hand. */
    public static final GunPerk FOURTH_TIMES_THE_CHARM = new GunPerk("fourth_times_the_charm", Kind.FUNCTION, 5,
            h -> 1.0, GunPerks::charm, (s, g) -> { });
    /** How much a Field Doctor round heals another player it strikes. */
    static final float FIELD_DOCTOR_HEALTH = 3F;
    /** Field Doctor: rounds do no harm to other players and heal them a heart and a half instead. */
    public static final GunPerk FIELD_DOCTOR = new GunPerk("field_doctor", Kind.FUNCTION, 4,
            h -> GunPerks.ally(h) ? 0.0 : 1.0,
            h -> {
                if (GunPerks.ally(h)) h.target().heal(FIELD_DOCTOR_HEALTH);
            },
            (s, g) -> { });

    /** Firefly: a headshot sets the target alight for three seconds. */
    public static final GunPerk FIREFLY = new GunPerk("firefly", Kind.AMMO, 4, h -> 1.0,
            h -> {
                if (h.headshot()) h.target().igniteForSeconds(3);
            },
            (s, g) -> { });
    /** How long Magnificent Howl's strength lasts, in ticks, and how near (blocks) an ally must be to share it. */
    static final int HOWL_TICKS = 100;
    static final double HOWL_RANGE = 8;
    /** Magnificent Howl: a kill gives the shooter and every player within eight blocks Strength I for five seconds. */
    public static final GunPerk MAGNIFICENT_HOWL = new GunPerk("magnificent_howl", Kind.DAMAGE, 6, h -> 1.0, h -> { },
            (s, g) -> {
                s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, HOWL_TICKS, 0));
                for (Player p : s.level().getEntitiesOfClass(Player.class, s.getBoundingBox().inflate(HOWL_RANGE))) {
                    if (p != s) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, HOWL_TICKS, 0));
                }
            });

    /** Brain Storm: for three seconds after a headshot, every round hits a quarter harder. */
    public static final GunPerk BRAIN_STORM = new GunPerk("brain_storm", Kind.FUNCTION, 5,
            h -> !h.melee() && GunPerks.brainStormed(h.shooter()) ? 1.25 : 1.0, GunPerks::brainStorm, (s, g) -> { });
    /** Cast No Shadows: a bayonet blow on a target that is not facing you lands half again as hard. */
    public static final GunPerk CAST_NO_SHADOWS = new GunPerk("cast_no_shadows", Kind.DAMAGE, 4,
            h -> h.melee() && GunPerks.unseen(h) ? 1.5 : 1.0);
    /** One-Two Punch: a bayonet blow makes the gun's rounds hit a third harder for three seconds. */
    public static final GunPerk ONE_TWO_PUNCH = new GunPerk("one_two_punch", Kind.FUNCTION, 4,
            h -> !h.melee() && GunPerks.punched(h.shooter()) ? 1.3 : 1.0, GunPerks::punch, (s, g) -> { });
    /** Turbocharger: Create: Gunsmithing's gatling fires a quarter faster (its NTGL rate, rewritten when seated). */
    public static final GunPerk TURBOCHARGER = new GunPerk("turbocharger", Kind.FUNCTION, 4, h -> 1.0);
    /** Powerful Cooler: Create: Gunsmithing's blazegun reloads its fuel in 60% of the time (rewritten when seated). */
    public static final GunPerk POWERFUL_COOLER = new GunPerk("powerful_cooler", Kind.FUNCTION, 4, h -> 1.0);

    /** Every perk, in the order their items are registered. */
    public static final List<GunPerk> ALL = List.of(SILVER_ROUND, JHP_ROUND, MONSTER_HUNTER, HEAD_SEEKER, KILL_CLIP,
            RIOT_ROUND, AQUA_ROUND, VORPAL, GUTSHOT_STRAIGHT, KILLING_TALLY, TARGET_LOCK, HEAL_CLIP, SUBSISTENCE,
            DESPERADO, HIGH_IMPACT_RESERVES, FAIR_MEANS, FOURTH_TIMES_THE_CHARM, FIELD_DOCTOR, FIREFLY, MAGNIFICENT_HOWL,
            BRAIN_STORM, CAST_NO_SHADOWS, ONE_TWO_PUNCH, TURBOCHARGER, POWERFUL_COOLER);

    /** The perks a blow with the gun in hand (the bayonet) is weighed by; every other perk weighs rounds only. */
    public static final List<GunPerk> MELEE = List.of(CAST_NO_SHADOWS, ONE_TWO_PUNCH);
    /** Perks that seat only on one gun (item id), because they change that gun's own machinery. */
    public static final java.util.Map<GunPerk, String> ONLY_ON = java.util.Map.of(
            TURBOCHARGER, "cgs:gatling", POWERFUL_COOLER, "cgs:blazegun");

    public static Optional<GunPerk> byId(String id) {
        return ALL.stream().filter(p -> p.id.equals(id)).findFirst();
    }
}
