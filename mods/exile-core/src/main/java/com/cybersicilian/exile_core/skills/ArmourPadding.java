package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

/**
 * Smithing's Padding (#2421): right-click wool onto a piece of armour in the inventory and a smith lines
 * it. A lined piece resists the cold by {@link #PIPS} pip (docs/resistances.md), whoever wears it: whiteouts chill it
 * less ({@code WeatherHazards}), and the resist card shows the pip. One lining a piece; a lined piece refuses more
 * wool with the "no" cue. The lining is a flag in the piece's custom data, so it travels with the item.
 */
public final class ArmourPadding {
    public static final String PADDING = "smithing.padding";
    /** Custom-data flag on a lined piece. */
    static final String LINED = "exile_padded";
    /** Cold pips a lining adds to its piece. */
    static final int PIPS = 1;
    /** Smithing XP for lining a piece; the first of each armour item counts five times. */
    static final double XP = 4.0;
    private static final Resists LINING = new Resists(Map.of(Resist.COLD, PIPS));

    private ArmourPadding() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArmourPadding::onStacked);
        Resistances.add(ArmourPadding::pips);
    }

    /** Whether this piece is lined. */
    public static boolean lined(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(LINED);
    }

    private static Resists pips(ItemStack stack, HolderLookup.Provider registries) {
        return lined(stack) ? LINING : Resists.NONE;
    }

    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY || !NicheActs.real(p)
                || !e.getSlot().allowModification(p)) return;
        ItemStack armour = e.getStackedOnItem(), wool = e.getCarriedItem();
        if (!wool.is(ItemTags.WOOL) || !(armour.getItem() instanceof ArmorItem) || armour.getCount() != 1
                || !HandCosts.stock(armour) || !HandCosts.stock(wool)) return;
        e.setCanceled(true);
        if (lined(armour)) {
            Cue.no(p, Why.DONE);
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, armour, tag -> tag.putBoolean(LINED, true));
        HandCosts.reagent(p, wool, PADDING);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.SMITHING, XP, "padding:" + BuiltInRegistries.ITEM.getKey(armour.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8F, 0.9F);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6F, 1.1F);
    }
}
