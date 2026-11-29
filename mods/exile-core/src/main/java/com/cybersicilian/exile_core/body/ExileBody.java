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
    private static ToIntFunction<Player> vitality = p -> 0;

    private ExileBody() {}

    /** The body's numbers from Exile Core's config (the defaults until it loads). */
    public static BodyConfig cfg() { return SETTINGS.get(); }

    public static BodyData data(Player player) { return player.getData(BodyInit.BODY); }

    /** Whether part health exists (First Aid New is loaded). */
    public static boolean present() { return backend.present(); }

    /** The character system tells the body how many Vitality picks a player has (+1 health per limb each). */
    public static void setVitalitySource(ToIntFunction<Player> source) { vitality = source; }

    static int vitality(Player player) { return Math.max(0, vitality.applyAsInt(player)); }

    /** The six parts now, or null without First Aid. */
    public static BodyHealth health(ServerPlayer player) { return backend.read(player); }

    /** The penalties of the last body update (once a second): stamina, study, crafting and parkour read these. */
    public static BodyPenalties penalties(Player player) { return data(player).penalties; }

    /**
     * Hurts one part, or places the hurt by its cause when {@code part} is null (starving hurts the torso, a fall
     * the legs). Kills the player if the torso reaches zero.
     */
    public static void hurt(ServerPlayer player, BodyPart part, float amount, HitLocator.Kind cause) {
        if (amount <= 0) return;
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

    /** Sets a sickness in at once (for example food poisoning from a spoiled meal). Returns false if already sick. */
    public static boolean sicken(ServerPlayer player, Sickness sickness) {
        boolean set = data(player).sicknesses.sicken(sickness, cfg());
        if (set) feel(player, true);
        return set;
    }

    /**
     * Adds exposure toward a sickness (pollution, Resonance); the caller scales it by perks and backgrounds. Returns
     * true when the sickness sets in.
     */
    public static boolean expose(ServerPlayer player, Sickness sickness, double amount) {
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
        if (body == null) return 0;
        BodyData d = data(target);
        double healed = Treatments.apply(treatment, part, body, d.wounds, flaskHeal, cfg());
        if (healed <= 0) return 0;
        float done = backend.heal(target, part, (float) healed);
        d.previous = null; // a heal is not a hit; re-read next second
        return done;
    }

    /** Treats the part that most needs it (a bandage or splint used on yourself or a friend). */
    public static Optional<BodyPart> treatNeediest(ServerPlayer target, Treatment treatment) {
        BodyHealth body = backend.read(target);
        if (body == null) return Optional.empty();
        Optional<BodyPart> part = Treatments.target(treatment, body, data(target).wounds);
        part.ifPresent(p -> treat(target, treatment, p, 0));
        return part;
    }

    public static Component name(Sickness s) { return Component.translatable("exile_core.body.sickness." + s.id()); }

    public static Component name(BodyPart p) { return Component.translatable("exile_core.body.part." + p.id()); }
}
