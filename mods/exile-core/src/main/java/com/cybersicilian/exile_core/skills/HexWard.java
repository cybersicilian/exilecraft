package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Enchanting's <b>Hex Ward</b> (#2421). A holder crouches and uses the Arcana bench with an uncursed item in the
 * main hand and lapis in the off hand: one lapis is spent and the item is warded for good (a lore line says so). A
 * warded item can't be cursed: whatever curse reaches it (a table's offer, an anvil, a cursed book) burns off within
 * {@link #EVERY} ticks of it sitting in anyone's inventory, with a soft chime.
 * <p>
 * Yields to a Grand Library inscription. Otherwise cancels the use it
 * takes, so the table never does two things at once.
 */
public final class HexWard {
    public static final String HEX_WARD = "enchanting.hex_ward";
    /** On a warded item. */
    public static final String WARDED = "exile_hex_warded";
    /** Ticks between sweeps of an inventory for curses on warded items. */
    static final int EVERY = 40;

    private HexWard() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, HexWard::onTable);
        NeoForge.EVENT_BUS.addListener(HexWard::onTick);
    }

    /** Whether {@code stack} is warded against curses. */
    public static boolean warded(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(WARDED);
    }

    private static void onTable(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isSecondaryUseActive()
                || e.getHand() != InteractionHand.MAIN_HAND || !p.getOffhandItem().is(Tags.Items.GEMS_LAPIS)
                || !EnchantingPerks.arcanaBench(p.level().getBlockState(e.getPos()))
                || e.getFace() == null || !e.getFace().getAxis().isHorizontal()
                || !HandCosts.stock(p.getOffhandItem()) || !FieldObjects.mayStrip(p, p.getOffhandItem())) return;
        ItemStack held = p.getMainHandItem();
        if (!HandCosts.stock(held) || held.getCount() != 1 || !BuilderPlans.mayEdit(p, e.getPos())
                || !FieldObjects.mayStrip(p, held) || EnchantingPerks.libraryOffer(held, p.getOffhandItem())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        BlockPos at = e.getPos();
        if (warded(held) || CurseSight.cursed(held)) {   // already warded, or a curse to break first (Break Curse)
            Cue.no(p, at, Why.DONE);
            return;
        }
        ward(held);
        HandCosts.reagent(p, p.getOffhandItem(), HEX_WARD);
        p.level().playSound(null, at, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8f, 0.7f);
        Cue.done(p.serverLevel(), at);
    }

    /** Marks {@code stack} warded and adds its lore line. */
    static void ward(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(WARDED, true));
        Component line = Component.translatableWithFallback("exile_core.enchanting.hex_warded", "Warded: can't be cursed")
                .withStyle(ChatFormatting.DARK_AQUA);
        stack.set(DataComponents.LORE, stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).withLineAdded(line));
    }

    /** Burns curses off every warded item a player carries. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        Inventory inv = p.getInventory();
        boolean burned = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !warded(s) || !CurseSight.cursed(s)) continue;
            EnchantmentHelper.updateEnchantments(s, m -> m.removeIf(h -> h.is(EnchantmentTags.CURSE)));
            burned = true;
        }
        if (burned) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 0.8f);
    }
}
