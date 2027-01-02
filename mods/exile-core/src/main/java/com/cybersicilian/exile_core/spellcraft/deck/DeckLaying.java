package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.Optional;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Laying cards along a vessel (docs/progression/spellcraft.md, Vessels), shared by every vessel item: the test wand
 * and Exile Tinkers' wand and staff. No menu: right-click a card onto the vessel in the inventory to add it at the end,
 * right-click the vessel with an empty hand to take the last one back; laying or taking starts the deck from the top.
 * A vessel's deck is edited only within {@link #BENCH_REACH} blocks of an Arcana bench (in the field the deck
 * is fixed, apart from the Field Shuffle perk). On the bench itself the vessel can also lie on the worktop with its cards set
 * along it ({@link DeckWorktop}, #1518).
 */
public final class DeckLaying {
    private DeckLaying() {}

    /** How near an Arcana bench must be, in blocks each way, to edit a vessel's deck. */
    public static final int BENCH_REACH = 4;

    /** Whether an Arcana bench stands within {@link #BENCH_REACH} of the player. */
    public static boolean atBench(Player player) {
        BlockPos at = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-BENCH_REACH, -BENCH_REACH, -BENCH_REACH),
                at.offset(BENCH_REACH, BENCH_REACH, BENCH_REACH))) {
            if (player.level().getBlockState(pos).getBlock() instanceof CraftingStumpBlock b
                    && b.kind() == StationKind.ARCANA_BENCH) return true;
        }
        return false;
    }

    /**
     * A right-click in the inventory with {@code other} on the vessel: lays it, takes the last card back, or refuses.
     * Returns whether the click was the vessel's (so the inventory does nothing else with it).
     */
    public static boolean click(ItemStack vessel, Vessel.Stats stats, ItemStack other, Slot slot, ClickAction action,
                                Player player, SlotAccess cursor, boolean benchOnly) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        var candidate=other.isEmpty()?Optional.<Card>empty():DeckRuntime.inVessel(vessel,other);
        boolean isCard = other.isEmpty() || candidate.isPresent();
        if (!isCard) return false;
        // Channeling's Field Shuffle (#2421): a campfire or a bed serves as the bench. The server decides; it syncs the slot.
        if (benchOnly && !atBench(player) && !com.cybersicilian.exile_core.skills.ChannelingPerks.fieldShuffle(player)) {
            no(player, Why.PLACE);   // the deck is fixed in the field
            return true;
        }
        List<ItemStack> cards = DeckRuntime.cards(vessel);
        if (other.isEmpty()) {
            if (cards.isEmpty()) return false;
            cursor.set(cards.remove(cards.size() - 1));
        } else {
            int act = player instanceof net.minecraft.server.level.ServerPlayer sp
                    ? com.cybersicilian.exile_core.progress.Acts.of(sp) : Integer.MAX_VALUE;
            var refusal = refusal(cards, stats, candidate.orElseThrow(), act);
            if (refusal.isPresent()) {
                no(player, refusal.get());
                return true;
            }
            if (!WandCheck.adding(player,vessel,other).accept(player)) return true;
            cards.add(other.split(1));
            checkFutureDraws(vessel);
        }
        relay(vessel, cards);
        player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8f, 1.2f);
        return true;
    }

    /** Whether {@code vessel} takes {@code card} at the end of its deck ({@link Vessel#accepts}: capacity and school). */
    static boolean takes(ItemStack vessel, Vessel.Stats stats, Card card, int act) {
        return refusal(DeckRuntime.cards(vessel), stats, card, act).isEmpty();
    }

    /** Both editing gestures give the same cue and leave a refused card in hand. */
    static Optional<Why> refusal(List<ItemStack> stacks, Vessel.Stats stats, Card card, int act) {
        var laid = stacks.stream().map(DeckRuntime::card).flatMap(Optional::stream).toList();
        return Vessel.accepts(stats, laid, card, act, false).map(reason -> switch (reason) {
            case FULL -> Why.FULL;
            case NOT_YET -> Why.UNSKILLED;
            case WRONG_SCHOOL -> Why.WRONG_TOOL;
        });
    }

    /** Move one intact book from the hand after validating the prospective deck. Never copy it into two inventories. */
    public static boolean bind(net.minecraft.server.level.ServerPlayer player,ItemStack wand,
                               ItemStack expected,ItemStack selected) {
        if (player.getMainHandItem()!=expected || expected.getCount()!=1 || selected.getCount()!=1
                || VesselHolder.inspect(wand)==null || DeckRuntime.binding(selected).isEmpty()) return false;
        if (!atBench(player) && !com.cybersicilian.exile_core.skills.ChannelingPerks.fieldShuffle(player)) return false;
        if (!WandCheck.adding(player,wand,selected).accept(player)) return false;
        var cards=DeckRuntime.cards(wand);
        cards.add(selected);
        checkFutureDraws(wand);
        relay(wand,cards);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    static void checkFutureDraws(ItemStack vessel) {
        if(vessel.getItem() instanceof VesselHolder holder)holder.checkFutureDraws(vessel);
    }

    /** Lays {@code cards} on {@code vessel} in place of its deck and starts the deck from the top. */
    static void relay(ItemStack vessel, List<ItemStack> cards) {
        DeckRuntime.store(vessel, cards);
        CastHandling.clear(vessel);
        vessel.set(DeckItems.STATE.get(), DeckItems.State.TOP);
    }

    private static void no(Player player, Why why) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, why);
    }

    /** Stored charges belong to the scroll. Knowing a spell exempts its holder without changing that count. */
    public static Component cardName(ItemStack stack) {
        Component name = stack.getHoverName();
        return charges(stack).<Component>map(line -> name.copy().append(" · ").append(line)).orElse(name);
    }

    public static Optional<Component> charges(ItemStack stack) {
        Casting.Charges charges = stack.get(DeckItems.CHARGES.get());
        if (charges == null) {
            if (!DeckRuntime.found(stack) || !(DeckRuntime.card(stack).orElse(null) instanceof Card.Payload spell)) {
                return Optional.empty();
            }
            charges = Casting.foundCharges(spell.circle());
        }
        return Optional.of(Component.translatable("exile_core.spellcraft.stored_charges", charges.left(), charges.max())
                .withStyle(charges.spent() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }

    /** Capacity, draw, allowed schools and the next card in this cycle's actual casting order. */
    public static void tooltip(ItemStack vessel, Vessel.Stats stats, List<Component> lines) {
        List<ItemStack> cards = CastHandling.preview(vessel, stats, DeckRuntime.cards(vessel));
        int next = vessel.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP).cursor();
        var crystal = stats.crystal();
        lines.add(Component.translatable("item.exile_core.test_wand.slots", cards.size(), crystal.capacity())
                .append(" · ").append(Component.translatable("exile_core.spellcraft.draw", crystal.draw()))
                .withStyle(ChatFormatting.GRAY));
        if (!stats.staff() && cards.size() > 1) lines.add(Component.literal("Tap to save a card. Hold to cast.")
                .withStyle(ChatFormatting.GRAY));
        if (!crystal.schools().isEmpty()) {
            var schools = Component.empty();
            for (School school : School.values()) {
                if (!crystal.schools().contains(school)) continue;
                if (!schools.getSiblings().isEmpty()) schools.append(", ");
                schools.append(Component.translatable("exile_core.spellcraft.school." + school.id()));
            }
            lines.add(schools.withStyle(ChatFormatting.AQUA));
        }
        for (int i = 0; i < cards.size(); i++) {
            Component name = cardName(cards.get(i));
            lines.add(Component.literal(i == next ? "▶ " : "  ").append(name)
                    .withStyle(i == next ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }
    }
}
