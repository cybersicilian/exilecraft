package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
 * stats, standing in until Exile Tinkers' wands and staves. Use it to play the next cast of its deck. Lay cards on it
 * in the inventory like a bundle, with no menu: right-click a card onto the wand to add it at the end, right-click the
 * wand with an empty hand to take the last one back. Laying or taking a card starts the deck from the top.
 */
public final class SpellWand extends Item {
    public SpellWand(Properties p) { super(p); }

    /** This wand's casting stats (a Tinkers wand reads its parts instead). */
    public Vessel.Stats stats() { return DeckRuntime.TEST_WAND; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack wand = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(wand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(wand);
        DeckRuntime.Played r = DeckRuntime.play(sp, wand, stats());
        if (r.outcome() == DeckRuntime.Outcome.BEYOND) return InteractionResultHolder.fail(wand);
        player.getCooldowns().addCooldown(this, r.recharge() ? stats().binding().recharge() : stats().shaft().castDelay());
        return InteractionResultHolder.consume(wand);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack wand, ItemStack other, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        List<ItemStack> cards = DeckRuntime.cards(wand);
        if (other.isEmpty()) {
            if (cards.isEmpty()) return false;
            cursor.set(cards.remove(cards.size() - 1));
        } else {
            Optional<Card> card = DeckRuntime.card(other);
            if (card.isEmpty()) return false;
            List<Card> laid = new ArrayList<>();
            cards.forEach(s -> DeckRuntime.card(s).ifPresent(laid::add));
            if (Vessel.accepts(stats(), laid, card.get(), Integer.MAX_VALUE, false).isPresent()) return true;
            cards.add(other.split(1));
        }
        DeckRuntime.store(wand, cards);
        wand.set(DeckItems.STATE.get(), DeckItems.State.TOP);
        player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8f, 1.2f);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack wand, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        List<ItemStack> cards = DeckRuntime.cards(wand);
        int next = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP).cursor();
        lines.add(Component.translatable("item.exile_core.test_wand.slots", cards.size(), stats().crystal().capacity())
                .withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < cards.size(); i++) {
            Component name = cards.get(i).getHoverName();
            lines.add(Component.literal(i == next ? "▶ " : "  ").append(name)
                    .withStyle(i == next ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }
    }
}
