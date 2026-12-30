package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.deck.CastHandling;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The test wand (docs/progression/spellcraft.md, Building order 3): a plain vessel with {@link DeckRuntime#TEST_WAND}'s
 * stats, kept for the GameTests now that Exile Tinkers' wand and staff are the vessels (#736): no recipe, no creative
 * tab, hidden from viewers. Use it to play the next cast of its deck. Lay cards on it
 * in the inventory like a bundle, with no menu: right-click a card onto the wand to add it at the end, right-click the
 * wand with an empty hand to take the last one back. Laying or taking a card starts the deck from the top.
 */
public final class SpellWand extends Item implements VesselHolder {
    public SpellWand(Properties p) { super(p); }

    /** This wand's casting stats (a Tinkers wand reads its parts instead). */
    public Vessel.Stats stats() { return DeckRuntime.TEST_WAND; }

    @Override
    public Vessel.Stats stats(ItemStack stack) { return stats(); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return CastHandling.wand(player,hand,stats());
    }

    @Override
    public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return CastHandling.TAP;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity entity, int left) {
        CastHandling.tap(stack,entity,left);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer p) DeckRuntime.use(p,p.getUsedItemHand(),stats());
        return stack;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack wand, ItemStack other, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        return DeckLaying.click(wand, stats(), other, slot, action, player, cursor, true);
    }

    @Override
    public void appendHoverText(ItemStack wand, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        DeckLaying.tooltip(wand, stats(), lines);
    }
}
