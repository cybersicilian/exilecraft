package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Enchanting's table perks (#2421), each a sneak-use of the enchanting table with the item in hand:
 * <ul>
 *   <li>Lift: an enchanted item or book in the off hand gives its first enchantment (not a curse) to the item in the
 *       main hand, one level lower; the source loses it. A level-one enchantment can't be lifted.</li>
 *   <li>Break Curse: a cursed item in the main hand loses every curse and one other enchantment, picked at random.</li>
 *   <li>Reroll: any other enchantable item in the main hand changes the table's offers, once per item.</li>
 * </ul>
 */
public final class EnchantingPerks {
    public static final String LIFT = "enchanting.lift", BREAK_CURSE = "enchanting.break_curse", REROLL = "enchanting.reroll";
    /** On an item whose offers were rerolled. */
    static final String REROLLED = "exile_rerolled";

    private EnchantingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EnchantingPerks::onTable);
    }

    private static void onTable(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isSecondaryUseActive()
                || e.getHand() != InteractionHand.MAIN_HAND
                || !(p.level().getBlockState(e.getPos()).getBlock() instanceof EnchantingTableBlock)) return;
        ItemStack held = p.getMainHandItem(), source = p.getOffhandItem();
        if (held.isEmpty()) return;
        boolean done;
        if (source.isEnchanted() || source.is(Items.ENCHANTED_BOOK)) {
            if (!ExileSkills.has(p, LIFT)) return;
            done = lift(p, source, held);
        } else if (EnchantmentHelper.hasTag(held, EnchantmentTags.CURSE)) {
            if (!ExileSkills.has(p, BREAK_CURSE)) return;
            done = breakCurse(p, held);
        } else if (held.isEnchantable() && ExileSkills.has(p, REROLL)) {
            done = reroll(p, held);
        } else return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        BlockPos at = e.getPos();
        if (done) {
            p.level().playSound(null, at, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8f, 1.1f);
            Cue.done(p.serverLevel(), at);
        } else {
            Cue.no(p, at, Why.MISSING);
        }
    }

    /** Moves the source's first enchantment that isn't a curse to {@code target}, one level lower. */
    static boolean lift(ServerPlayer p, ItemStack source, ItemStack target) {
        ItemEnchantments from = EnchantmentHelper.getEnchantmentsForCrafting(source);
        ItemEnchantments onTarget = EnchantmentHelper.getEnchantmentsForCrafting(target);
        for (Holder<Enchantment> ench : from.keySet()) {
            int level = from.getLevel(ench) - 1;
            if (ench.is(EnchantmentTags.CURSE) || level < 1 || !ench.value().canEnchant(target)) continue;
            if (onTarget.getLevel(ench) >= level) continue;
            List<Holder<Enchantment>> others = new ArrayList<>(onTarget.keySet());
            others.remove(ench);
            if (!EnchantmentHelper.isEnchantmentCompatible(others, ench)) continue;
            EnchantmentHelper.updateEnchantments(target, m -> m.set(ench, level));
            ItemEnchantments left = EnchantmentHelper.updateEnchantments(source, m -> m.removeIf(h -> h.equals(ench)));
            if (left.isEmpty() && source.is(Items.ENCHANTED_BOOK)) p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
            return true;
        }
        return false;
    }

    /** Strips every curse from {@code item}, and one other enchantment at random. */
    static boolean breakCurse(ServerPlayer p, ItemStack item) {
        List<Holder<Enchantment>> kept = new ArrayList<>();
        for (Holder<Enchantment> h : EnchantmentHelper.getEnchantmentsForCrafting(item).keySet()) {
            if (!h.is(EnchantmentTags.CURSE)) kept.add(h);
        }
        Holder<Enchantment> lost = kept.isEmpty() ? null : kept.get(p.getRandom().nextInt(kept.size()));
        EnchantmentHelper.updateEnchantments(item, m -> m.removeIf(h -> h.is(EnchantmentTags.CURSE) || h.equals(lost)));
        return true;
    }

    /** New offers at the table for this item, once. */
    static boolean reroll(ServerPlayer p, ItemStack item) {
        if (item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(REROLLED)) return false;
        p.onEnchantmentPerformed(item, 0);   // costs nothing; only draws a new enchanting seed
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putBoolean(REROLLED, true));
        return true;
    }
}
