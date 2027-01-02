package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.body.BodyConfig;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * The body's door for other systems (Design tab: The body; Sickness). Food calls {@link #hurt} when a player starves
 * and {@link #sicken} for food poisoning; pollution and Arcana call {@link #expose}; flasks and dishes call
 * {@link #treat} and {@link #cure}; stamina, parkour, study and crafting read {@link #penalties}. Treating a wound
 * trains nothing.
 */
public final class ExileBody {
    /** {@code config/exile_core-body.toml}: every number of {@link BodyConfig}, with its defaults. */
    static final com.cybersicilian.exile_core.config.RecordConfig<BodyConfig> SETTINGS =
            new com.cybersicilian.exile_core.config.RecordConfig<>(BodyConfig.class, BodyConfig.DEFAULTS, "exile_core-body.toml", "body");

    static BodyBackend backend = BodyBackend.NONE;
    private static ToIntFunction<Player> limbBonus = p -> 0;
    private static boolean knitting;

    private ExileBody() {}

    /** The body's numbers from Exile Core's config (the defaults until it loads). */
    public static BodyConfig cfg() { return SETTINGS.get(); }

    public static BodyData data(Player player) { return player.getData(BodyInit.BODY); }

    /** Whether part health exists (First Aid New is loaded). */
    public static boolean cool(ServerPlayer player) { return backend.cool(player); }

    public static boolean present() { return backend.present(); }

    /** The character system tells the body how much health every limb gains (Heart Containers and gear: {@code Vitals}). */
    public static void setLimbBonusSource(ToIntFunction<Player> source) { limbBonus = source; }

    static int limbBonus(Player player) { return Math.max(0, limbBonus.applyAsInt(player)); }

    public static boolean downed(ServerPlayer player) {
        return player.isAlive() && backend.downed(player);
    }

    /** Only a live, downed character can get up. The backend owns the countdown and resync. */
    public static boolean revive(ServerPlayer player) {
        return player.isAlive() && backend.revive(player);
    }

    /** The six parts now, or null without First Aid. */
    public static BodyHealth health(ServerPlayer player) { return backend.read(player); }

    /**
     * A brew's medicine reaches the body's pain state (#1796: the painkilling draught, the stimulant flask). False
     * without First Aid, whose pain it is.
     */
    public static boolean medicate(ServerPlayer player, BodyBackend.Medicine medicine) {
        return backend.medicate(player, medicine);
    }

    /** Includes both ordinary damage and direct limb injuries. */
    public static long unhurtTicks(ServerPlayer p) { return p.level().getGameTime() - data(p).lastHurtTick; }

    /** The penalties of the last body update (once a second): stamina, study, crafting and parkour read these. */
    public static BodyPenalties penalties(Player player) { return data(player).penalties; }

    /**
     * Hurts one part, or places the hurt by its cause when {@code part} is null (starving hurts the torso, a fall
     * the legs). Kills the player if the torso reaches zero.
     */
    public static void hurt(ServerPlayer player, BodyPart part, float amount, HitLocator.Kind cause) {
        if (amount <= 0 || !player.isAlive()) return;   // the dead take no more hurts
        DamageSource source = switch (cause) {
            case STARVATION -> player.damageSources().starve();
            case FALL -> player.damageSources().fall();
            default -> player.damageSources().generic();
        };
        BodyData d = data(player);
        d.lastHurtTick = player.level().getGameTime();
        if (part != null) {
            backend.damage(player, part, amount, source);
            d.wounds.hit(part);
            return;
        }
        BodyHealth body = backend.read(player);
        if (body == null) {
            player.hurt(source, amount);
            return;
        }
        HitLocator.Hit hit = switch (cause) {
            case STARVATION -> HitLocator.Hit.starvation();
            case FALL -> HitLocator.Hit.fall();
            case UNLOCATED -> HitLocator.Hit.unlocated();
            case DIRECTIONAL -> HitLocator.Hit.at(0.6, BodyPart.Side.NONE, player.getRandom().nextDouble());
        };
        for (Map.Entry<BodyPart, Double> e : HitLocator.locate(hit, body, cfg()).entrySet()) {
            backend.damage(player, e.getKey(), (float) (amount * e.getValue()), source);
            d.wounds.hit(e.getKey());
        }
    }

    /**
     * Hurts one part with the caller's own damage source (a boss's named blow): a death by it reads as that source,
     * where {@link #hurt(ServerPlayer, BodyPart, float, HitLocator.Kind)} makes a plain one. Without part health it is
     * a plain hurt by {@code source}. Armour is the caller's to take off first.
     */
    public static void hurt(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
        if (amount <= 0 || !player.isAlive()) return;
        BodyData d = data(player);
        d.lastHurtTick = player.level().getGameTime();
        backend.damage(player, part, amount, source);
        if (backend.present()) d.wounds.hit(part);
    }

    /**
     * Puts every part back to the health {@code then} holds (#3112, the Archon's put-back): a part hurt since is
     * healed to it, a part healed since is taken back down to it. Never kills: the torso is left with at least 1.
     * False without part health, when the caller sets the hearts itself.
     */
    public static boolean restore(ServerPlayer player, BodyHealth then) {
        BodyHealth now = backend.read(player);
        if (now == null || then == null || !player.isAlive()) return false;
        knitting = true;
        try {
            for (BodyPart p : BodyPart.values()) {
                double want = Math.min(then.health(p), now.max(p));
                if (p.fatalAtZero()) want = Math.max(1.0, want);
                double gap = want - now.health(p);
                if (gap > 0.01) backend.heal(player, p, (float) gap);
                else if (gap < -0.01) backend.damage(player, p, (float) -gap, player.damageSources().generic());
            }
        } finally {
            knitting = false;
        }
        data(player).previous = null; // a put-back is not a hit; re-read next second
        return true;
    }

    /** Sets a sickness in at once (for example food poisoning from a spoiled meal). Returns false if already sick. */
    public static boolean sicken(ServerPlayer player, Sickness sickness) {
        return sicken(player, sickness, 0);
    }

    /** A source can impose a minimum duration even on a body immune to ordinary food poisoning. */
    public static boolean sicken(ServerPlayer player, Sickness sickness, double minimum) {
        double scale = Math.max(minimum, com.cybersicilian.exile_core.character.Characters.sicknessScale(player, sickness));
        boolean set = data(player).sicknesses.sicken(sickness, cfg(), scale);
        if (set) feel(player, true);
        return set;
    }

    /**
     * Adds exposure toward a sickness (pollution, Resonance); the caller scales it by perks and backgrounds. Returns
     * true when the sickness sets in.
     */
    public static boolean expose(ServerPlayer player, Sickness sickness, double amount) {
        amount *= com.cybersicilian.exile_core.character.Characters.sicknessScale(player, sickness);   // species and flaws
        boolean set = data(player).sicknesses.expose(sickness, amount, cfg());
        if (set) feel(player, true);
        return set;
    }

    /** Applies a cure (a restorative flask, a medicinal dish, a town healer); returns what it cured. */
    public static Set<Sickness> cure(ServerPlayer player, Sickness.Cure cure) {
        Set<Sickness> cured = data(player).sicknesses.cure(cure);
        if (!cured.isEmpty()) feel(player, false);
        return cured;
    }

    /**
     * How a sickness setting in (or lifting) feels, with no text: a queasy shudder and a sneeze of particles, or a
     * relieved breath and a few motes. The body figure in the corner shows the sickness tint while it lasts.
     */
    public static void feel(ServerPlayer player, boolean sick) {
        net.minecraft.world.phys.Vec3 head = player.position().add(0, 1.5, 0);
        if (sick) {
            player.playNotifySound(net.minecraft.sounds.SoundEvents.PLAYER_HURT, net.minecraft.sounds.SoundSource.PLAYERS, 0.4f, 0.6f);
            Cue.motes(player.serverLevel(), head, net.minecraft.core.particles.ParticleTypes.SNEEZE, 6, 0.2);
        } else {
            player.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.2f);
            Cue.motes(player.serverLevel(), head, net.minecraft.core.particles.ParticleTypes.WAX_OFF, 5, 0.3);
        }
    }

    /**
     * Treats one part with a bandage, splint or flask ({@code flaskHeal} is a flask's strength from its formula).
     * Returns the health healed, 0 if this treatment does nothing for that part. Trains nothing.
     */
    public static float treat(ServerPlayer target, Treatment treatment, BodyPart part, double flaskHeal) {
        BodyHealth body = backend.read(target);
        if (body == null || unmendable(target)) return 0;
        BodyData d = data(target);
        double healed = Treatments.apply(treatment, part, body, d.wounds, flaskHeal, cfg());
        if (healed <= 0) return 0;
        float done = backend.heal(target, part, (float) healed);
        d.previous = null; // a heal is not a hit; re-read next second
        return done;
    }

    /**
     * A healing flask's heal through the body (#80): the most hurt part takes it. Returns false without part health,
     * so the caller heals as usual.
     */
    public static boolean flask(ServerPlayer target, double heal) {
        BodyHealth body = backend.read(target);
        if (body == null) return false;
        Treatments.target(Treatment.FLASK, body, data(target).wounds).ifPresent(p -> treat(target, Treatment.FLASK, p, heal));
        return true;
    }

    /** Treats the part that most needs it (a bandage or splint used on yourself or a friend). */
    public static Optional<BodyPart> treatNeediest(ServerPlayer target, Treatment treatment) {
        BodyHealth body = backend.read(target);
        // A rejected treatment must not consume the item or award a treatment advancement.
        if (body == null || unmendable(target)) return Optional.empty();
        Optional<BodyPart> part = Treatments.target(treatment, body, data(target).wounds);
        part.ifPresent(p -> treat(target, treatment, p, 0));
        return part;
    }

    /**
     * What a town healer would mend: the health missing over every part (vanilla's missing hearts without First Aid),
     * and the sicknesses only a healer cures.
     */
    public record Ailing(double missing, Set<Sickness> sicknesses) {
        public boolean well() { return missing < 0.5 && sicknesses.isEmpty(); }
    }

    public static Ailing ailing(ServerPlayer player) {
        BodyHealth body = backend.read(player);
        double missing = 0;
        if (body == null) missing = Math.max(0, player.getMaxHealth() - player.getHealth());
        else for (BodyPart p : BodyPart.values()) missing += Math.max(0, body.max(p) - body.health(p));
        Set<Sickness> sick = java.util.EnumSet.noneOf(Sickness.class);
        for (Sickness s : data(player).sicknesses.active()) if (s.cure == Sickness.Cure.TOWN_HEALER) sick.add(s);
        return new Ailing(missing, sick);
    }

    /**
     * A town healer's care (the Mender): every part healed in full, which no flask or bandage does (those follow
     * {@link Treatments}), and what a healer cures, cured. Returns the health restored.
     */
    public static double mend(ServerPlayer player) {
        double restored = mendWounds(player);
        cure(player, Sickness.Cure.TOWN_HEALER);
        return restored;
    }

    /** Every part healed in full, and nothing cured. Returns the health restored. */
    public static double mendWounds(ServerPlayer player) {
        BodyHealth body = backend.read(player);
        double restored = 0;
        if (unmendable(player)) {
            // a body no care mends (a Gravewoken's) is still cured below
        } else if (body == null) {
            restored = Math.max(0, player.getMaxHealth() - player.getHealth());
            player.heal((float) restored);
        } else {
            for (BodyPart p : BodyPart.values()) {
                double gap = body.max(p) - body.health(p);
                if (gap > 0) restored += backend.heal(player, p, (float) gap);
            }
            data(player).previous = null; // a heal is not a hit; re-read next second
        }
        return restored;
    }

    /** Whether no care mends this body, only a kill ({@link #restore}). */
    private static boolean unmendable(ServerPlayer p) {
        return com.cybersicilian.exile_core.character.Characters.has(p, com.cybersicilian.exile_core.character.CharacterVerbs.UNMENDABLE);
    }

    /** True while {@link #restore} heals, so what refuses other heals lets this one by. Server thread only. */
    public static boolean knitting() { return knitting; }

    /** Mend only the requested injury, without spilling a surplus to another part. */
    public static float knit(ServerPlayer player, BodyPart part, float amount) {
        if (amount<=0 || unmendable(player)) return 0;
        boolean previous = knitting;
        try {
            knitting = true;
            float done = backend.heal(player,part,amount);
            if (done>0) data(player).previous = null;
            return done;
        } finally {
            knitting = previous;
        }
    }

    /** Closes wounds by the body's own nature: the most hurt parts first (or the hearts). Returns the health restored. */
    public static double knit(ServerPlayer player, float amount) {
        return unmendable(player) ? 0 : restore(player, amount);
    }

    /** Bypasses the healing restriction. Only for kill-earned health and explicit trial resets. */
    public static double restore(ServerPlayer player, float amount) {
        BodyHealth body = backend.read(player);
        knitting = true;
        try {
            if (body == null) {
                float before = player.getHealth();
                player.heal(amount);
                return player.getHealth() - before;
            }
            float left = amount;
            while (left > 0) {
                BodyPart worst = null;
                for (BodyPart p : BodyPart.values()) {
                    if (body.max(p) - body.health(p) > 0 && (worst == null || body.fraction(p) < body.fraction(worst))) worst = p;
                }
                if (worst == null) break;
                float done = backend.heal(player, worst, left);
                if (done <= 0) break;
                left -= done;
                body = backend.read(player);
            }
            data(player).previous = null; // a heal is not a hit; re-read next second
            return amount - left;
        } finally {
            knitting = false;
        }
    }

    /** Resolve a failed rescue without letting a ward block the outcome or pass damage to an ally. */
    public static void finishDeath(ServerPlayer player, DamageSource source) {
        if (player.isAlive()) backend.finishDeath(player, source);
    }

    /** Keeps a body that should have died standing: its vital parts (or its hearts) left with at least {@code health}. */
    public static void keepAlive(ServerPlayer player, float health) {
        player.setHealth(health);
        BodyHealth body = backend.read(player);
        if (body == null) return;
        knitting = true;
        try {
            for (BodyPart p : new BodyPart[] {BodyPart.HEAD, BodyPart.TORSO}) {
                if (body.health(p) < health) backend.heal(player, p, (float) (health - body.health(p)));
            }
        } finally {
            knitting = false;
        }
        data(player).previous = null;
    }

    public static Component name(Sickness s) { return Component.translatable("exile_core.body.sickness." + s.id()); }

    public static Component name(BodyPart p) { return Component.translatable("exile_core.body.part." + p.id()); }
}
