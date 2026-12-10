package com.cybersicilian.exile_core.holder;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A holder (docs/holders.md): things of one kind in one slot, each kept whole ({@link HolderLines}), its rules from
 * data ({@link HolderType}). The seed packet, bee box, creel, brew bandolier, critter jar, specimen tray, letter bundle
 * and map case are all this item; only their sprite, name and data differ.
 * <ul>
 *   <li><b>Use</b> uses the selected item: the item itself does it, put in the hand for that moment, so planting,
 *   drinking, releasing and reading keep every rule they have loose. A timed use (drinking) runs on the holder and the
 *   selected item finishes it.</li>
 *   <li><b>Sneak-use in the air</b> steps to the next line; the name above the hotbar says which.</li>
 *   <li><b>In a screen,</b> like a bundle: something of its kind clicked onto the holder (or the holder onto it) goes
 *   in; right-click with an empty hand takes a stack of the selected line out. An emptied holder is gone.</li>
 * </ul>
 */
public class HolderItem extends Item {
    /** Lines the tooltip lists before it sums up the rest. */
    static final int TOOLTIP_LINES = 6;
    private static final int BAR_COLOR = Mth.color(0.75F, 0.6F, 0.35F);
    /**
     * A few words after each tooltip line, or null; other mods add theirs ({@code Genomics}: what a line's genes show,
     * with a loupe carried). The first that answers wins.
     */
    public static final List<Function<ItemStack, Component>> LINE_NOTES = new java.util.concurrent.CopyOnWriteArrayList<>();
    /**
     * Hears each item a holder in a player's own slots carries, every {@link Holders#PERIOD} ticks on the server, as a
     * loose item would be ticked there; other mods add theirs ({@code Genomics}: a boxed bee's species is discovered,
     * #2715). The stack given is the line's own: read it, never change it.
     */
    public static final List<java.util.function.BiConsumer<ItemStack, Player>> CARRIED = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Opens a written book (a letter) on the client; set by {@code HolderClient}. A no-op on a server. */
    public static volatile java.util.function.Consumer<ItemStack> READ = s -> {};

    public HolderItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static HolderLines lines(ItemStack holder) {
        return holder.getOrDefault(Holders.LINES.get(), HolderLines.EMPTY);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof HolderItem;
    }

    /** What {@code stack} stands for as one item: a holder's selected item, otherwise the stack itself. */
    public static ItemStack itemOf(ItemStack stack) {
        return is(stack) ? lines(stack).selectedItem() : stack;
    }

    static Optional<HolderType> type(Level level, ItemStack holder) {
        return HolderType.of(level.registryAccess(), holder.getItem());
    }

    static HolderLines.Mutable edit(HolderType type, ItemStack holder) {
        return new HolderLines.Mutable(lines(holder), type);
    }

    /** Stores {@code m} on the holder; an emptied holder is used up. */
    static void store(ItemStack holder, HolderLines.Mutable m) {
        if (m.isEmpty()) holder.shrink(holder.getCount());
        else holder.set(Holders.LINES.get(), m.toImmutable());
    }

    /** Puts what fits of {@code stack} in the holder and shrinks it by as many; returns how many went in. */
    public static int fill(HolderType type, ItemStack holder, ItemStack stack) {
        HolderLines.Mutable m = edit(type, holder);
        int n = m.insert(stack, type.kindOf(stack), Integer.MAX_VALUE);
        if (n > 0) store(holder, m);
        return n;
    }

    /** A new holder {@code item} holding all of {@code stack} (the stack is emptied). */
    public static ItemStack of(Item item, HolderType type, ItemStack stack) {
        ItemStack holder = new ItemStack(item);
        HolderLines.Mutable m = new HolderLines.Mutable(HolderLines.EMPTY, type);
        m.insert(stack, type.kindOf(stack), Integer.MAX_VALUE);
        holder.set(Holders.LINES.get(), m.toImmutable());
        return holder;
    }

    /**
     * Takes up to {@code most} of the first line {@code which} accepts out of {@code holder}, as a hand in a screen
     * would (an emptied holder is used up); empty when it is no holder or no line answers. A hub's courier unpacks a
     * seed packet this way (#2751, {@code HubStores.takeOrUnpack}).
     */
    public static ItemStack take(Level level, ItemStack holder, java.util.function.Predicate<ItemStack> which, int most) {
        Optional<HolderType> type = is(holder) ? type(level, holder) : Optional.empty();
        if (type.isEmpty()) return ItemStack.EMPTY;
        List<HolderLines.Line> lines = lines(holder).lines();
        for (int i = 0; i < lines.size(); i++) {
            if (!which.test(lines.get(i).item())) continue;
            HolderLines.Mutable m = edit(type.get(), holder);
            ItemStack out = m.take(i, most);
            store(holder, m);
            return out;
        }
        return ItemStack.EMPTY;
    }

    /**
     * Swaps one item of line {@code index} of {@code holder} for {@code with}, which goes onto its own line (a flask
     * drunk from the belt, a charge less, #2930); what doesn't fit goes to the player's inventory. False when it is no
     * holder or there is no such line.
     */
    public static boolean swapOne(Player player, ItemStack holder, int index, ItemStack with) {
        Optional<HolderType> type = is(holder) ? type(player.level(), holder) : Optional.empty();
        if (type.isEmpty() || index < 0 || index >= lines(holder).lines().size()) return false;
        HolderLines.Mutable m = edit(type.get(), holder);
        m.take(index, 1);
        ItemStack back = with.copy();
        m.insert(back, type.get().kindOf(back), back.getCount());
        store(holder, m);
        if (!back.isEmpty()) player.getInventory().placeItemBackInInventory(back);
        return true;
    }

    /**
     * Folds what fits of {@code stack} back onto the line of {@code holder} it matches (same item, same components),
     * shrinking the stack by as many; never opens a new line. Returns how many went in: none when it is no holder or
     * holds no such line. A hub's courier returns a seed to its packet this way (#2795, {@code HubStores.storeFolding}).
     */
    public static int foldBack(Level level, ItemStack holder, ItemStack stack) {
        if (stack.isEmpty() || !is(holder) || lines(holder).lines().stream().noneMatch(l -> l.matches(stack))) return 0;
        return type(level, holder).map(t -> fill(t, holder, stack)).orElse(0);
    }

    /**
     * How many of {@code stack} {@link #foldBack} would take, read only: none when it is no holder or holds no line of
     * it, else what the holder's capacity leaves, at most the stack (#2799, {@code HubStores.foldingRoom}).
     */
    public static int foldRoom(Level level, ItemStack holder, ItemStack stack) {
        if (stack.isEmpty() || !is(holder) || lines(holder).lines().stream().noneMatch(l -> l.matches(stack))) return 0;
        return type(level, holder).map(t -> Math.min(stack.getCount(), edit(t, holder).room(stack, t.kindOf(stack)))).orElse(0);
    }

    /**
     * Runs {@code use} with one of the selected item in {@code hand}, then puts the holder back: the item is drawn
     * from the line if the use spent it, and whatever the use left behind (a bottle, a letter's reply) goes to the
     * inventory.
     */
    static <T> T withSelected(Player player, InteractionHand hand, ItemStack holder, HolderType type, java.util.function.Supplier<T> use,
                              Function<T, ItemStack> leftover) {
        HolderLines before = lines(holder);
        ItemStack one = before.selectedItem();
        player.setItemInHand(hand, one);
        T result = null;
        try {
            result = use.get();
            return result;
        } finally {
            ItemStack after = result == null ? player.getItemInHand(hand) : leftover.apply(result);
            if (after == null) after = player.getItemInHand(hand);
            player.setItemInHand(hand, holder);
            boolean spent = after.isEmpty() || !ItemStack.isSameItemSameComponents(after, one);
            if (spent && !player.getAbilities().instabuild) {
                HolderLines.Mutable m = edit(type, holder);
                m.takeSelected(1);
                store(holder, m);
            }
            if (!after.isEmpty() && !ItemStack.isSameItemSameComponents(after, one)) {
                if (!holder.isEmpty()) fill(type, holder, after);   // a flask with a charge less goes back in
                if (holder.isEmpty() && !after.isEmpty()) {   // the use emptied it: what it left takes its place
                    player.setItemInHand(hand, after);
                    after = ItemStack.EMPTY;
                }
                if (!after.isEmpty()) player.getInventory().placeItemBackInInventory(after);
            }
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        ItemStack holder = ctx.getItemInHand();
        Optional<HolderType> type = type(ctx.getLevel(), holder);
        if (player == null || lines(holder).isEmpty() || type.isEmpty() || !type.get().use()) return InteractionResult.PASS;
        BlockHitResult hit = new BlockHitResult(ctx.getClickLocation(), ctx.getClickedFace(), ctx.getClickedPos(), ctx.isInside());
        Level level = ctx.getLevel();
        return withSelected(player, ctx.getHand(), holder, type.get(), () -> {
            ItemStack one = player.getItemInHand(ctx.getHand());
            // A block that takes the item itself (the composter takes a seed, #2686) gets the selected item, as it would
            // loose; sneaking skips the block, as vanilla does for an item in hand.
            if (!player.isSecondaryUseActive()) {
                ItemInteractionResult r = level.getBlockState(ctx.getClickedPos()).useItemOn(one, level, player, ctx.getHand(), hit);
                if (r.consumesAction()) return r.result();
            }
            return one.useOn(new UseOnContext(player, ctx.getHand(), hit));
        }, r -> null);
    }

    /**
     * An animal that wants the selected item (a chicken or parrot fed seeds, a cat fed fish, #2686) gets it from the
     * holder held out: the creature's own interaction runs with that item in hand, then the item's own, so breeding,
     * taming and feeding keep their rules. Only reached when the creature refused the holder itself.
     */
    @Override
    public InteractionResult interactLivingEntity(ItemStack holder, Player player, LivingEntity target, InteractionHand hand) {
        Optional<HolderType> type = type(player.level(), holder);
        if (lines(holder).isEmpty() || type.isEmpty() || !type.get().use()) return InteractionResult.PASS;
        return withSelected(player, hand, holder, type.get(), () -> {
            InteractionResult r = target.interact(player, hand);
            if (r.consumesAction()) return r;
            ItemStack one = player.getItemInHand(hand);
            return one.isEmpty() ? InteractionResult.PASS : one.interactLivingEntity(player, target, hand);
        }, r -> null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack holder = player.getItemInHand(hand);
        HolderLines c = lines(holder);
        Optional<HolderType> type = type(level, holder);
        if (type.isEmpty() || c.isEmpty()) return InteractionResultHolder.pass(holder);
        if (player.isShiftKeyDown()) {
            if (c.lines().size() < 2) return InteractionResultHolder.pass(holder);
            HolderLines.Mutable m = edit(type.get(), holder);
            m.cycle(1);
            store(holder, m);
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.6F, 1.4F);
            return InteractionResultHolder.sidedSuccess(holder, level.isClientSide);
        }
        if (!type.get().use()) return InteractionResultHolder.pass(holder);
        ItemStack one = c.selectedItem();
        if (one.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) {   // a letter: the client opens the page itself
            if (level.isClientSide) READ.accept(one);
            return InteractionResultHolder.sidedSuccess(holder, level.isClientSide);
        }
        boolean[] timed = {false};
        InteractionResultHolder<ItemStack> r = withSelected(player, hand, holder, type.get(), () -> {
            InteractionResultHolder<ItemStack> res = player.getItemInHand(hand).use(level, player, hand);
            if (player.isUsingItem()) {   // drinking, eating: the item's own use agreed; the holder is used for its time
                timed[0] = true;
                player.stopUsingItem();
            }
            return res;
        }, InteractionResultHolder::getObject);
        if (timed[0] && !holder.isEmpty()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(holder);
        }
        return new InteractionResultHolder<>(r.getResult(), player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack holder, LivingEntity entity) {
        ItemStack one = lines(holder).selectedItem();
        return one.isEmpty() ? 0 : one.getUseDuration(entity);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack holder) {
        ItemStack one = lines(holder).selectedItem();
        return one.isEmpty() ? UseAnim.NONE : one.getUseAnimation();
    }

    /** A timed use done: the selected item finishes it (a brew's effects, a fish eaten), drawn from its line. */
    @Override
    public ItemStack finishUsingItem(ItemStack holder, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) return holder;
        Optional<HolderType> type = type(level, holder);
        if (type.isEmpty() || lines(holder).isEmpty()) return holder;
        InteractionHand hand = player.getUsedItemHand();
        withSelected(player, hand, holder, type.get(), () -> player.getItemInHand(hand).finishUsingItem(level, player), s -> s);
        return player.getItemInHand(hand);   // the holder, or what an emptied holder's last use left
    }

    /** The holder on the cursor, clicked on a slot: takes the slot's things in, or right-click on an empty slot puts a stack out. */
    @Override
    public boolean overrideStackedOnOther(ItemStack holder, Slot slot, ClickAction action, Player player) {
        Optional<HolderType> type = type(player.level(), holder);
        if (holder.getCount() != 1 || type.isEmpty()) return false;
        ItemStack there = slot.getItem();
        HolderLines.Mutable m = edit(type.get(), holder);
        if (there.isEmpty()) {
            if (action != ClickAction.SECONDARY || m.isEmpty()) return false;
            ItemStack out = m.takeSelected(lines(holder).selectedItem().getMaxStackSize());
            ItemStack back = slot.safeInsert(out);
            m.insert(back, type.get().kindOf(back), Integer.MAX_VALUE);   // what the slot refused goes back
            store(holder, m);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 1.0F);
            return true;
        }
        String kind = type.get().kindOf(there);
        int room = m.room(there, kind);
        if (room <= 0) return false;
        ItemStack taken = slot.safeTake(there.getCount(), room, player);
        if (m.insert(taken, kind, Integer.MAX_VALUE) > 0) player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
        if (!taken.isEmpty()) slot.safeInsert(taken);
        store(holder, m);
        return true;
    }

    /** Something of its kind on the cursor clicked onto the holder goes in; right-click with an empty cursor takes a stack out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack holder, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        Optional<HolderType> type = type(player.level(), holder);
        if (holder.getCount() != 1 || type.isEmpty() || !slot.allowModification(player)) return false;
        HolderLines.Mutable m = edit(type.get(), holder);
        if (other.isEmpty()) {
            if (action != ClickAction.SECONDARY || m.isEmpty()) return false;
            access.set(m.takeSelected(lines(holder).selectedItem().getMaxStackSize()));
            store(holder, m);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 1.0F);
            return true;
        }
        if (m.insert(other, type.get().kindOf(other), Integer.MAX_VALUE) == 0) return false;
        store(holder, m);
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
        return true;
    }

    /** A holder carried in a player's slots tells {@link #CARRIED} what it holds, as each item would be ticked loose. */
    @Override
    public void inventoryTick(ItemStack holder, Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        if (level.isClientSide || CARRIED.isEmpty() || !(entity instanceof Player player) || player.tickCount % Holders.PERIOD != 0) return;
        for (HolderLines.Line l : lines(holder).lines())
            for (java.util.function.BiConsumer<ItemStack, Player> hear : CARRIED) hear.accept(l.item(), player);
    }

    /** "Packet of Wheat Seeds": {@code <description id>.of} with the selected item's name, and which line of how many. */
    @Override
    public Component getName(ItemStack holder) {
        HolderLines c = lines(holder);
        if (c.isEmpty()) return super.getName(holder);
        MutableComponent name = Component.translatable(getDescriptionId() + ".of", c.selectedItem().getHoverName());
        if (c.lines().size() > 1) name.append(Component.translatable("exile_core.holder.which", c.selected() + 1, c.lines().size()));
        return name;
    }

    @Override
    public void appendHoverText(ItemStack holder, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        HolderLines c = lines(holder);
        List<HolderLines.Line> lines = c.lines();
        for (int i = 0; i < Math.min(lines.size(), TOOLTIP_LINES); i++) {
            HolderLines.Line l = lines.get(i);
            boolean sel = i == c.selected();
            MutableComponent row = Component.translatable(sel ? "exile_core.holder.line_selected" : "exile_core.holder.line",
                    l.count(), l.item().getHoverName()).withStyle(sel ? ChatFormatting.WHITE : ChatFormatting.GRAY);
            Component note = note(l.item());
            if (note != null) row.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(note);
            tooltip.add(row);
        }
        if (lines.size() > TOOLTIP_LINES)
            tooltip.add(Component.translatable("exile_core.holder.more", lines.size() - TOOLTIP_LINES).withStyle(ChatFormatting.DARK_GRAY));
        if (!c.isEmpty()) tooltip.add(Component.translatable("exile_core.holder.fill", c.total(), c.capacity()).withStyle(ChatFormatting.DARK_GRAY));
        if (lines.size() > 1) tooltip.add(Component.translatable("exile_core.holder.how").withStyle(ChatFormatting.DARK_GRAY));
    }

    static Component note(ItemStack item) {
        for (Function<ItemStack, Component> f : LINE_NOTES) {
            Component c = f.apply(item);
            if (c != null) return c;
        }
        return null;
    }

    @Override
    public boolean isBarVisible(ItemStack holder) {
        return !lines(holder).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack holder) {
        HolderLines c = lines(holder);
        return c.capacity() == 0 ? 0 : Math.min(13, Mth.ceil(13F * c.total() / c.capacity()));
    }

    @Override
    public int getBarColor(ItemStack holder) {
        return BAR_COLOR;
    }
}
