package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.passive.Passive.Kind;
import com.cybersicilian.exile_core.skills.passive.Passive.Scope;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Every skill's passives of the kinds this package reads, by kind (docs/progression/passives.md). Rebuilt with the
 * skills table ({@code SkillTable.Skills}); a bad row is logged and left out, never fatal.
 */
public final class Passives {
    /** How near an ally an aura reaches (Warding, Coaching). */
    public static final double ALLY_RANGE = 8;
    /** No sum of harm, stamina or wear bonuses takes off more than this. */
    public static final double MOST = 0.9;

    private static volatile Map<Kind, List<Passive>> BY_KIND = Map.of();

    private Passives() {}

    /** Reads every skill file's bonus rows; called when the skills table reloads. */
    public static void load(Map<ResourceLocation, JsonElement> files) {
        Map<Kind, List<Passive>> byKind = new EnumMap<>(Kind.class);
        int read = 0;
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            if (!f.getValue().isJsonObject() || !f.getValue().getAsJsonObject().has("bonuses")) continue;
            read += perkEffects(f.getKey(), f.getValue().getAsJsonObject(), byKind);
            for (JsonElement e : f.getValue().getAsJsonObject().getAsJsonArray("bonuses")) {
                try {
                    Passive p = Passive.parse(e.getAsJsonObject());
                    if (p == null) continue;
                    byKind.computeIfAbsent(p.kind(), k -> new ArrayList<>()).add(p);
                    read++;
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad passive in {}: {} ({})", f.getKey(), e, ex.getMessage());
                }
            }
        }
        byKind.replaceAll((k, v) -> List.copyOf(v));
        BY_KIND = Map.copyOf(byKind);
        ExileCore.LOGGER.info("Exile Core: {} passives read by kind", read);
    }

    /**
     * A skill file's perk effects: each node's optional {@code "effects"} rows, read by the same kinds as the bonus
     * rows, at a flat {@code "value"} while the node is held. Returns how many were read.
     */
    private static int perkEffects(ResourceLocation file, JsonObject table, Map<Kind, List<Passive>> byKind) {
        if (!table.has("branches")) return 0;
        int read = 0;
        String skill = table.get("skill").getAsString();
        for (JsonElement b : table.getAsJsonArray("branches")) {
            for (JsonElement ne : b.getAsJsonObject().getAsJsonArray("nodes")) {
                JsonObject n = ne.getAsJsonObject();
                if (!n.has("effects")) continue;
                String id = skill + "." + n.get("id").getAsString();
                int i = 0;
                for (JsonElement e : n.getAsJsonArray("effects")) {
                    try {
                        Passive p = Passive.perk(e.getAsJsonObject(), id, i++);
                        byKind.computeIfAbsent(p.kind(), k -> new ArrayList<>()).add(p);
                        read++;
                    } catch (RuntimeException ex) {
                        ExileCore.LOGGER.error("Bad perk effect in {} ({}): {} ({})", file, id, e, ex.getMessage());
                    }
                }
            }
        }
        return read;
    }

    public static List<Passive> of(Kind kind) { return BY_KIND.getOrDefault(kind, List.of()); }

    /** The player's bonus for a row, 0 unless its cues all hold (and any armour it asks for is worn). */
    public static double bonus(ServerPlayer p, Passive pv, Cue.Hit hit) {
        double b = pv.perk() != null ? (ExileSkills.has(p, pv.perk()) ? pv.value() : 0) : ExileSkills.bonus(p, pv.stat());
        if (b == 0) return 0;
        if (pv.wearing() != null && !wears(p, pv)) return 0;
        for (Cue c : pv.when()) if (!c.holds(p, hit)) return 0;
        return b;
    }

    private static boolean wears(LivingEntity p, Passive pv) {
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.isArmor() && p.getItemBySlot(slot).is(pv.wearing())) return true;
        }
        return false;
    }

    /** The summed bonus of the player's own rows of a kind that fit (auras aside: those reach others, not you). */
    public static double own(ServerPlayer p, Kind kind, Predicate<Passive> fits, Cue.Hit hit) {
        double sum = 0;
        for (Passive pv : of(kind)) if (pv.scope() != Scope.ALLIES && fits.test(pv)) sum += bonus(p, pv, hit);
        return sum;
    }

    /** A non-player living entity's stat-backed bonus for a row (perk-only rows evaluate to 0). */
    public static double mobBonus(LivingEntity e, Passive pv, Cue.Hit hit) {
        if (e == null || pv.perk() != null) return 0;
        double b = ExileSkills.bonus(e, pv.stat());
        if (b == 0) return 0;
        if (pv.wearing() != null && !wears(e, pv)) return 0;
        for (Cue c : pv.when()) if (!c.holdsForEntity(e, hit)) return 0;
        return b;
    }

    /** The summed bonus of a non-player creature's own rows of a kind that fit. */
    public static double mobOwn(LivingEntity e, Kind kind, Predicate<Passive> fits, Cue.Hit hit) {
        if (e == null) return 0;
        double sum = 0;
        for (Passive pv : of(kind)) if (pv.scope() != Scope.ALLIES && fits.test(pv)) sum += mobBonus(e, pv, hit);
        return sum;
    }

    /**
     * The best aura of a kind that reaches {@code ally} from another player within {@link #ALLY_RANGE}: auras of one
     * kind don't stack, the strongest one counts.
     */
    public static double aura(Entity ally, Kind kind, Predicate<Passive> fits) {
        List<? extends Player> players = ally.level().players();
        if (players.size() < 2) return 0;
        double best = 0;
        for (Player other : players) {
            if (other == ally || !NicheActs.real(other) || other.distanceTo(ally) > ALLY_RANGE) continue;
            for (Passive pv : of(kind)) {
                if (pv.scope() == Scope.ALLIES && fits.test(pv)) best = Math.max(best, bonus((ServerPlayer) other, pv, Cue.Hit.NONE));
            }
        }
        return best;
    }

    /** A share taken off, capped so nothing reaches nothing. */
    public static double less(double sum) { return 1 - Math.min(MOST, sum); }
}
