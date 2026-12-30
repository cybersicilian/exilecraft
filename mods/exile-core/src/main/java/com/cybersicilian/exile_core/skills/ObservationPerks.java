package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.bestiary.Bestiary;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * Observation's perks (#2421, #2143). Tells, Weak Spot, Appraiser and Long Look live on the look-at panel
 * ({@code compat/jade/ObservationJade}, {@code ObservationClient}); Long Look is known on the client through
 * {@link FightSync}.
 * <ul>
 *   <li><b>Field Notes</b>: the first look at a creature notes the biome you saw it in; its Bestiary page shows that as
 *       its habitat until study reveals the whole range, and the page is there from that first look.</li>
 *   <li><b>Tells</b>: a creature about to strike at you shows a red mark on the panel ({@link #tell}).</li>
 *   <li><b>Weak Spot</b>: the panel names the part of a parted creature that breaks first ({@link #weakSpot}).</li>
 * </ul>
 */
public final class ObservationPerks {
    public static final String FIELD_NOTES = "observation.field_notes", APPRAISER = "observation.appraiser",
            LONG_LOOK = "observation.long_look", TELLS = "observation.tells", WEAK_SPOT = "observation.weak_spot";

    /**
     * Which part of a creature breaks first, by its own part system: Exile Frontier's parted mobs and bosses install
     * theirs ({@code boss/parts/Parted#weakSpot}). Empty for a creature with no breakable parts.
     */
    private static volatile Function<Entity, Optional<String>> weakSpots = e -> Optional.empty();

    private ObservationPerks() {}

    /** The look-at panel saw this player look at {@code kind} ("mob:<id>", "block:<id>"). */
    public static void looked(ServerPlayer p, String kind) {
        if (!kind.startsWith("mob:") || !ExileSkills.has(p, FIELD_NOTES)) return;
        ResourceLocation entity = ResourceLocation.tryParse(kind.substring("mob:".length()));
        if (entity == null) return;
        p.level().getBiome(p.blockPosition()).unwrapKey()
                .ifPresent(biome -> Bestiary.studies(p).noteSeen(entity, biome.location().toString()));
    }

    /**
     * Tells: whether {@code e} is about to strike at {@code p}, who holds the perk. It is after them and in reach of
     * its blow, drawing a bow or the like at them, or a creeper swelling.
     */
    public static boolean tell(ServerPlayer p, Entity e) {
        return ExileSkills.has(p, TELLS) && windingUp(p, e);
    }

    static boolean windingUp(ServerPlayer p, Entity e) {
        if (!(e instanceof Mob m) || m.getTarget() != p || !m.isAlive()) return false;
        if (m instanceof Creeper c) return c.getSwellDir() > 0;
        if (!m.hasLineOfSight(p)) return false;
        if (m.isUsingItem() && m.isAggressive()) {
            var action = m.getUseItem().getUseAnimation();
            return action == net.minecraft.world.item.UseAnim.BOW || action == net.minecraft.world.item.UseAnim.CROSSBOW
                    || action == net.minecraft.world.item.UseAnim.SPEAR;
        }
        if (!m.isWithinMeleeAttackRange(p)) return false;
        for (var g : m.goalSelector.getAvailableGoals()) {
            if (g.isRunning() && g.getGoal() instanceof com.cybersicilian.exile_core.mixin.MeleeTimer timer)
                return timer.exile$cooldown() <= 6;
        }
        return !m.swinging;
    }

    /** Weak Spot: the id of {@code e}'s part that breaks first, when {@code p} holds the perk. */
    public static Optional<String> weakSpot(ServerPlayer p, Entity e) {
        return ExileSkills.has(p, WEAK_SPOT) ? part(e) : Optional.empty();
    }

    static Optional<String> part(Entity e) {
        return weakSpots.apply(e);
    }

    /** Installs the reading of which part breaks first (Exile Frontier, at startup). */
    public static void weakSpots(Function<Entity, Optional<String>> reader) {
        weakSpots = reader;
    }
}
