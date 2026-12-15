package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The environmental affinities (docs/progression/skills-niche-9.md): one skill for each harm of docs/resistances.md,
 * trained by living through it, all on one ladder. {@link Resistances#lands} multiplies {@link #share} into every harm
 * and sickness dose; the rungs that need the hit itself act here. Cold is Shivering's, which keeps its own unlocks.
 */
public final class Affinities {
    /** A harm's skill and the bonus that takes off it. */
    public record Affinity(String skill, String stat) {}

    public static final Map<Resist, Affinity> OF = Map.ofEntries(
            Map.entry(Resist.FIRE, new Affinity("emberskin", "emberskin.fire_harm")),
            Map.entry(Resist.COLD, new Affinity("shivering", "shivering.chill_gained")),
            Map.entry(Resist.LIGHTNING, new Affinity("grounding", "grounding.lightning_harm")),
            Map.entry(Resist.POISON, new Affinity("antivenom", "antivenom.poison_harm")),
            Map.entry(Resist.ACID, new Affinity("corrosion", "corrosion.acid_harm")),
            Map.entry(Resist.DECAY, new Affinity("rotproof", "rotproof.decay_harm")),
            Map.entry(Resist.ARCANE, new Affinity("spellshock", "spellshock.arcane_harm")),
            Map.entry(Resist.AIR, new Affinity("deep_breaths", "deep_breaths.foul_air_harm")),
            Map.entry(Resist.RADIATION, new Affinity("afterglow", "afterglow.radiation_harm")),
            Map.entry(Resist.PRESSURE, new Affinity("under_pressure", "under_pressure.pressure_harm")));

    static final int HALVED = 20, SHELTER = 45, SPARED = 70, IMMUNE = 99;
    static final int HALVED_EVERY = 200, SPARED_TICKS = 100, SPARED_EVERY = 1200, DOSE_EVERY = 200, FRESH = 10;
    static final double SHELTER_RANGE = 4, SHELTERED = 0.75, LOW = 0.25;

    private static ResourceLocation act(Resist r) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "endure_" + r.id());
    }

    private static int level(ServerPlayer p, Resist r) {
        return Skill.byId(OF.get(r).skill()).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Shivering keeps its own unlocks but the last, which is the ladder's. */
    private static boolean rung(ServerPlayer p, Resist r, int rung) {
        return (r != Resist.COLD || rung == IMMUNE) && level(p, r) >= rung;
    }

    /** The share of a harm or a dose that lands on this player by their affinity and their allies'. */
    public static double share(ServerPlayer p, Resist r) {
        return share((LivingEntity) p, r);
    }

    /** The share of a harm or dose that lands on any living creature by its affinity stat and (for players) allies. */
    public static double share(LivingEntity e, Resist r) {
        if (e == null) return 1.0;
        if (NicheActs.real(e) && r.dosed() && rung((ServerPlayer) e, r, IMMUNE)) return 0;
        double share = Math.max(0.1, 1.0 - Math.min(0.9, ExileSkills.bonus(e, OF.get(r).stat())));
        if (NicheActs.real(e)) {
            ServerPlayer p = (ServerPlayer) e;
            for (Player ally : p.level().players()) {
                if (ally != p && ally.isAlive() && NicheActs.real(ally) && ally.distanceTo(p) <= SHELTER_RANGE
                        && rung((ServerPlayer) ally, r, SHELTER)) return share * SHELTERED;
            }
        }
        return share;
    }

    /** A dose of a place's sickness that landed: it trains, a little and not too often. */
    public static void dosed(ServerPlayer p, Resist r) {
        if (NicheActs.real(p) && NicheActs.rationed(p, "dose_" + r.id(), DOSE_EVERY)) NicheActs.credit(p, act(r), null, 0);
    }

    /** The rungs of a hit. After {@link Resistances}' own listener, which has taken the share already. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onHarm(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        Resist r = Resistances.against(e.getSource());
        if (r == null) return;
        if (e.getSource().getEntity() == null && rung(p, r, IMMUNE) || spared(p, r)) {
            e.setCanceled(true);
        } else if (p.invulnerableTime <= FRESH && rung(p, r, HALVED) && NicheActs.rationed(p, "halved_" + r.id(), HALVED_EVERY)) {
            e.setAmount(e.getAmount() / 2);
        }
    }

    /** Whether the harm is held off: five seconds from the hit that came under a quarter health, once a minute. */
    private static boolean spared(ServerPlayer p, Resist r) {
        if (!rung(p, r, SPARED)) return false;
        String key = "spared_" + r.id();
        boolean low = p.getHealth() - 0.01 <= p.getMaxHealth() * LOW;
        if (low && NicheActs.rationed(p, key, SPARED_EVERY)) return true;
        return NicheActs.memo(p).contains(key) && p.level().getGameTime() - NicheActs.memo(p).getLong(key) < SPARED_TICKS;
    }

    /** What you live through trains its affinity. First Aid ends the vanilla hurt, so the hit is read before armour. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivedThrough(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        Resist r = Resistances.against(e.getSource());
        if (r == null || p.invulnerableTime > FRESH || p.getHealth() - e.getAmount() <= 0) return;
        NicheActs.credit(p, act(r), null, (int) e.getAmount());
    }
}
