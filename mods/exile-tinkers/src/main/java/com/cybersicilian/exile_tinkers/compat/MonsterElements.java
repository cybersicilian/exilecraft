package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FurLining;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * Monster Expansion's elements from Tinkers modifiers (#1471). A tool with Fiery hits as FIRE and one with Freezing as
 * ICE, {@link #PER_LEVEL} elemental damage a level (a boss weapon of the port carries 12 to 15), the higher level
 * winning and fire on a tie. Armour: Fire Protection resists FIRE {@link #FIRE_PROTECTION} percent a level a piece, as
 * Tinkers' own protection rates it, and the fur lining (whose verb is keeping warm) resists ICE {@link #FUR_LINED}.
 * The reads are here; Monster Expansion's types are only named in {@link MonsterElementsCompat}, behind
 * {@code ModList.isLoaded}.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class MonsterElements {
    public static final ModifierId FIERY = new ModifierId("tconstruct", "fiery");
    public static final ModifierId FREEZING = new ModifierId("tconstruct", "freezing");
    public static final ModifierId FIRE_PROTECTION_ID = new ModifierId("tconstruct", "fire_protection");
    /** Elemental damage a Fiery or Freezing level adds. */
    public static final float PER_LEVEL = 4.0F;
    /** Percent of FIRE a Fire Protection level resists on one piece. */
    public static final int FIRE_PROTECTION = 12;
    /** Percent of ICE one fur-lined piece resists. */
    public static final int FUR_LINED = 10;
    private static final String MONSTER_EXPANSION = "monsterexpansion";

    /** Which element a weapon carries. */
    public enum Kind { NONE, FIRE, ICE }

    /** A weapon's element and its damage. */
    public record Hit(Kind kind, float damage) {
        static final Hit NONE = new Hit(Kind.NONE, 0.0F);
    }

    private MonsterElements() {
    }

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded(MONSTER_EXPANSION)) {
            event.enqueueWork(MonsterElementsCompat::register);
        }
    }

    /** The element a held Tinkers tool hits with; armour lends none. */
    public static Hit weapon(ItemStack stack) {
        if (!(stack.getItem() instanceof IModifiable) || armour(stack)) return Hit.NONE;
        int fire = ModifierUtil.getModifierLevel(stack, FIERY);
        int ice = ModifierUtil.getModifierLevel(stack, FREEZING);
        if (fire <= 0 && ice <= 0) return Hit.NONE;
        return fire >= ice ? new Hit(Kind.FIRE, fire * PER_LEVEL) : new Hit(Kind.ICE, ice * PER_LEVEL);
    }

    /** Percent of FIRE a Tinkers armour piece resists. */
    public static int fireResist(ItemStack stack) {
        return armour(stack) && stack.getItem() instanceof IModifiable
                ? ModifierUtil.getModifierLevel(stack, FIRE_PROTECTION_ID) * FIRE_PROTECTION : 0;
    }

    /** Percent of ICE a Tinkers armour piece resists. */
    public static int iceResist(ItemStack stack) {
        return armour(stack) && FurLining.lined(stack) ? FUR_LINED : 0;
    }

    private static boolean armour(ItemStack stack) {
        Equipable worn = Equipable.get(stack);
        EquipmentSlot slot = worn == null ? null : worn.getEquipmentSlot();
        return slot != null && slot.isArmor();
    }
}
