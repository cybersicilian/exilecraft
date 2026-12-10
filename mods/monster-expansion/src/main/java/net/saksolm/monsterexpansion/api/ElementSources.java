package net.saksolm.monsterexpansion.api;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.capabilities.IMonsterWeapon;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.util.ICombatData;

/**
 * Elements and resistances from other mods (Exilecraft port addition, #1471). Upstream reads a weapon's element and an
 * armour piece's resistances only from {@code weapon_data} and {@code armor_data} by item id; a stack whose element
 * comes from what is on it (a Tinkers tool's modifiers) or a wearer whose resistances come from another system (Exile
 * Core's pips) adds a source here. Sources are cheap reads of the stack or entity: they run on every capability lookup.
 * <ul>
 *   <li>{@link #addWeaponElement}: a stack's element. A {@code weapon_data} entry with its own element wins; otherwise
 *   the strongest source does. The weapon type stays the entry's (SLASHING when there is none).</li>
 *   <li>{@link #addArmorResistance}: a piece's resistances, added to its {@code armor_data} entry and shown on it.</li>
 *   <li>{@link #addWornResistance}: what a wearer resists as a whole, in percent, added to the summed pieces when an
 *   elemental hit lands.</li>
 * </ul>
 * A projectile hit counts as PIERCING whatever is held when it lands; its element is the held weapon's only when that
 * is itself PIERCING (the bow or spear that loosed it), so a sword swapped in mid-flight lends nothing.
 */
public final class ElementSources {
    /** An element and its damage. */
    public record Element(DamageTypes.ElementType type, float damage) {
        public static final Element NONE = new Element(DamageTypes.ElementType.NONE, 0.0F);

        public boolean present() {
            return type != DamageTypes.ElementType.NONE && damage > 0.0F;
        }
    }

    /** What a wearer resists of an element as a whole, in percent (negative: weak to it). */
    @FunctionalInterface
    public interface WornResistance {
        int resist(LivingEntity wearer, DamageSource source, DamageTypes.ElementType element);
    }

    private static final List<Function<ItemStack, Element>> WEAPONS = new CopyOnWriteArrayList<>();
    private static final List<Function<ItemStack, Map<DamageTypes.ElementType, Integer>>> ARMOR = new CopyOnWriteArrayList<>();
    private static final List<WornResistance> WORN = new CopyOnWriteArrayList<>();

    private ElementSources() {
    }

    public static void addWeaponElement(Function<ItemStack, Element> source) {
        WEAPONS.add(source);
    }

    public static void addArmorResistance(Function<ItemStack, Map<DamageTypes.ElementType, Integer>> source) {
        ARMOR.add(source);
    }

    public static void addWornResistance(WornResistance source) {
        WORN.add(source);
    }

    /** The strongest element the sources read off a stack, or {@link Element#NONE}. */
    public static Element weaponElement(ItemStack stack) {
        Element best = Element.NONE;
        if (stack.isEmpty()) return best;
        for (Function<ItemStack, Element> source : WEAPONS) {
            Element e = source.apply(stack);
            if (e != null && e.present() && e.damage() > best.damage()) best = e;
        }
        return best;
    }

    /** What the sources add to a piece's resistances; empty when none do. */
    public static Map<DamageTypes.ElementType, Integer> armorResistances(ItemStack stack) {
        Map<DamageTypes.ElementType, Integer> out = new EnumMap<>(DamageTypes.ElementType.class);
        if (stack.isEmpty()) return out;
        for (Function<ItemStack, Map<DamageTypes.ElementType, Integer>> source : ARMOR) {
            Map<DamageTypes.ElementType, Integer> add = source.apply(stack);
            if (add != null) add.forEach((type, value) -> out.merge(type, value, Integer::sum));
        }
        return out;
    }

    /** What the sources say a wearer resists of an element as a whole, in percent. */
    public static int wornResistance(LivingEntity wearer, DamageSource source, DamageTypes.ElementType element) {
        int total = 0;
        for (WornResistance w : WORN) total += w.resist(wearer, source, element);
        return total;
    }

    /**
     * Fills a hit's combat data from the weapon that dealt it, when nothing set it before: the held stack's weapon data,
     * and the projectile rule (above).
     */
    public static void resolve(ICombatData data, DamageSource source, ItemStack held) {
        if (data.hasCombatData()) return;
        IMonsterWeapon cap = held.getCapability(ModCapabilities.WEAPON_DATA);
        DamageTypes.WeaponType type = cap == null ? DamageTypes.WeaponType.SLASHING : cap.getWeaponType(held);
        DamageTypes.ElementType element = cap == null ? DamageTypes.ElementType.NONE : cap.getElementType(held);
        float damage = cap == null ? 0.0F : cap.getElementalDamage(held);
        if (projectile(source)) {
            if (type != DamageTypes.WeaponType.PIERCING) {
                element = DamageTypes.ElementType.NONE;
                damage = 0.0F;
            }
            type = DamageTypes.WeaponType.PIERCING;
        }
        data.setCombatData(type, element, damage);
    }

    private static boolean projectile(@Nullable DamageSource source) {
        return source != null && source.is(DamageTypeTags.IS_PROJECTILE);
    }
}
