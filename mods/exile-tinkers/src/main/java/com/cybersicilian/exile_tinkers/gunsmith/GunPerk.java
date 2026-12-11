package com.cybersicilian.exile_tinkers.gunsmith;

import java.util.List;
import java.util.Optional;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

/**
 * One gun perk (#609, docs/warfare.md "Perks become vise modifiers"): Superb Warfare's perks, made ours and seated in
 * any gun at the gunsmith's vise, on Iron's Arms and Create: Gunsmithing guns alike ({@link GunPerks}). A perk is
 * data on the gun, not a modifier of either mod, so one effect path serves both: its rounds' damage is scaled where
 * they hit ({@link #damage}). One perk of each {@link Kind} per gun, as in Superb Warfare.
 *
 * @param id     the item's path, also the perk's id on the gun
 * @param kind   which of the gun's three perk places it takes
 * @param act    its act (ledger row in guns.csv; the recipe is the gate)
 * @param damage how much harder a round of this gun hits this target (1 = unchanged)
 */
public record GunPerk(String id, Kind kind, int act, Damage damage) {
    /** Superb Warfare's three perk places: what the round is, what the gun does, how hard it hits. */
    public enum Kind { AMMO, FUNCTION, DAMAGE }

    /** A round's damage multiplier against one target. */
    @FunctionalInterface
    public interface Damage {
        double against(LivingEntity target);
    }

    /** Silver Round: undead take half again as much. */
    public static final GunPerk SILVER_ROUND = new GunPerk("silver_round", Kind.AMMO, 2,
            t -> t.getType().is(EntityTypeTags.UNDEAD) ? 1.5 : 1.0);
    /** JHP Round: up to half again against bare flesh, nothing extra against 20 armour (a full diamond suit). */
    public static final GunPerk JHP_ROUND = new GunPerk("jhp_round", Kind.AMMO, 2,
            t -> 1.0 + 0.5 * Math.max(0.0, 1.0 - t.getArmorValue() / 20.0));
    /** Monster Hunter: a fifth more against anything hostile. */
    public static final GunPerk MONSTER_HUNTER = new GunPerk("monster_hunter", Kind.DAMAGE, 2,
            t -> t instanceof Enemy ? 1.2 : 1.0);

    /** Every perk, in the order their items are registered. */
    public static final List<GunPerk> ALL = List.of(SILVER_ROUND, JHP_ROUND, MONSTER_HUNTER);

    public static Optional<GunPerk> byId(String id) {
        return ALL.stream().filter(p -> p.id.equals(id)).findFirst();
    }
}
