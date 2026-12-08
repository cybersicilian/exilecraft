package com.cybersicilian.exile_genomics.packet;

import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A seed packet: every seed of one kind in one slot, each line kept whole ({@link SeedPacketContents}). Packets form by
 * themselves when a second stack of a seed reaches your inventory ({@link SeedPackets}); nobody crafts one.
 * <ul>
 *   <li><b>Plant.</b> Used on the ground it plants one seed of the selected line. The seed itself does the planting,
 *   held for that moment in the packet's hand, so the genome, Dynamic Trees and sapling rules see a real seed.</li>
 *   <li><b>Pick a line.</b> Sneak-use in the air steps to the next line; the name above the hotbar says which.</li>
 *   <li><b>In a screen,</b> like a bundle: a seed of its kind clicked onto the packet (or the packet onto it) goes in;
 *   right-click with an empty hand takes a stack of the selected line out.</li>
 *   <li>An emptied packet is gone.</li>
 * </ul>
 */
public final class SeedPacketItem extends Item {
    /** Lines the tooltip lists before it sums up the rest. */
    static final int TOOLTIP_LINES = 6;
    private static final int BAR_COLOR = Mth.color(0.45F, 0.75F, 0.3F);
    /**
     * A few words after each line in the tooltip, or null for none. The client sets it ({@code LoupeTooltip}): with a
     * Breeder's Loupe carried, each line says what its genes show, so look-alike lines read apart.
     */
    public static volatile Function<ItemStack, Component> lineNote = seed -> null;

    public SeedPacketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static SeedPacketContents contents(ItemStack packet) {
        return packet.getOrDefault(ExileGenomics.SEED_PACKET_CONTENTS.get(), SeedPacketContents.EMPTY);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof SeedPacketItem;
    }

    /** A new packet holding all of {@code seeds} (the stack is emptied). */
    public static ItemStack of(ItemStack seeds) {
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(SeedPacketContents.EMPTY);
        m.insert(seeds);
        ItemStack packet = new ItemStack(ExileGenomics.SEED_PACKET.get());
        packet.set(ExileGenomics.SEED_PACKET_CONTENTS.get(), m.toImmutable());
        return packet;
    }

    /** What {@code stack} stands for as a seed: a packet's selected seed, otherwise the stack itself. */
    public static ItemStack seedOf(ItemStack stack) {
        return is(stack) ? contents(stack).selectedSeed() : stack;
    }

    /** Stores {@code m} on the packet; an emptied packet is used up. */
    static void store(ItemStack packet, SeedPacketContents.Mutable m) {
        if (m.isEmpty()) packet.shrink(packet.getCount());
        else packet.set(ExileGenomics.SEED_PACKET_CONTENTS.get(), m.toImmutable());
    }

    /** Puts what it can of {@code seeds} in the packet and shrinks it by as many; returns how many went in. */
    public static int fill(ItemStack packet, ItemStack seeds) {
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(contents(packet));
        int n = m.insert(seeds);
        if (n > 0) store(packet, m);
        return n;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        ItemStack packet = ctx.getItemInHand();
        SeedPacketContents c = contents(packet);
        if (player == null || c.isEmpty()) return InteractionResult.PASS;
        InteractionHand hand = ctx.getHand();
        ItemStack seed = c.selectedSeed();
        player.setItemInHand(hand, seed);
        InteractionResult result;
        try {
            result = seed.useOn(new UseOnContext(player, hand,
                    new BlockHitResult(ctx.getClickLocation(), ctx.getClickedFace(), ctx.getClickedPos(), ctx.isInside())));
        } finally {
            ItemStack after = player.getItemInHand(hand);
            player.setItemInHand(hand, packet);
            if (after.isEmpty()) {   // planted: the seed came out of the packet
                SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(c);
                m.takeSelected(1);
                store(packet, m);
            } else if (!ItemStack.isSameItemSameComponents(after, c.selectedSeed())) {
                player.getInventory().placeItemBackInInventory(after);   // the seed became something else
            }
        }
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack packet = player.getItemInHand(hand);
        SeedPacketContents c = contents(packet);
        if (!player.isShiftKeyDown() || c.lines().size() < 2) return InteractionResultHolder.pass(packet);
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(c);
        m.cycle(1);
        store(packet, m);
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.6F, 1.4F);
        return InteractionResultHolder.sidedSuccess(packet, level.isClientSide);
    }

    /** The packet on the cursor, clicked on a slot: takes the slot's seeds in, or right-click on an empty slot puts a stack out. */
    @Override
    public boolean overrideStackedOnOther(ItemStack packet, Slot slot, ClickAction action, Player player) {
        if (packet.getCount() != 1) return false;
        ItemStack there = slot.getItem();
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(contents(packet));
        if (there.isEmpty()) {
            if (action != ClickAction.SECONDARY || m.isEmpty()) return false;
            ItemStack out = m.takeSelected(contents(packet).selectedSeed().getMaxStackSize());
            m.insert(slot.safeInsert(out));   // what the slot refused goes back
            store(packet, m);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 1.0F);
            return true;
        }
        int room = m.room(there);
        if (room <= 0 || !SeedPackets.packetable(there)) return false;
        ItemStack taken = slot.safeTake(there.getCount(), room, player);
        if (m.insert(taken) > 0) player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
        if (!taken.isEmpty()) slot.safeInsert(taken);
        store(packet, m);
        return true;
    }

    /** A seed on the cursor clicked onto the packet goes in; right-click with an empty cursor takes a stack out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack packet, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (packet.getCount() != 1 || !slot.allowModification(player)) return false;
        SeedPacketContents.Mutable m = new SeedPacketContents.Mutable(contents(packet));
        if (other.isEmpty()) {
            if (action != ClickAction.SECONDARY || m.isEmpty()) return false;
            access.set(m.takeSelected(contents(packet).selectedSeed().getMaxStackSize()));
            store(packet, m);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 1.0F);
            return true;
        }
        if (!SeedPackets.packetable(other) || m.insert(other) == 0) return false;
        store(packet, m);
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
        return true;
    }

    /** "Packet of Wheat Seeds", the selected line's name, with which line of how many when there are several. */
    @Override
    public Component getName(ItemStack packet) {
        SeedPacketContents c = contents(packet);
        if (c.isEmpty()) return super.getName(packet);
        MutableComponent name = Component.translatable("item.exile_genomics.seed_packet.of", c.selectedSeed().getHoverName());
        if (c.lines().size() > 1)
            name.append(Component.translatable("exile_genomics.seed_packet.which", c.selected() + 1, c.lines().size()));
        return name;
    }

    @Override
    public void appendHoverText(ItemStack packet, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        SeedPacketContents c = contents(packet);
        List<SeedPacketContents.Line> lines = c.lines();
        for (int i = 0; i < Math.min(lines.size(), TOOLTIP_LINES); i++) {
            SeedPacketContents.Line l = lines.get(i);
            boolean sel = i == c.selected();
            MutableComponent row = Component.translatable(sel ? "exile_genomics.seed_packet.line_selected" : "exile_genomics.seed_packet.line",
                    l.count(), l.seed().getHoverName()).withStyle(sel ? ChatFormatting.WHITE : ChatFormatting.GRAY);
            Component note = lineNote.apply(l.seed());
            if (note != null) row.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(note);
            tooltip.add(row);
        }
        if (lines.size() > TOOLTIP_LINES)
            tooltip.add(Component.translatable("exile_genomics.seed_packet.more", lines.size() - TOOLTIP_LINES).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("exile_genomics.seed_packet.fill", c.total(), c.capacity()).withStyle(ChatFormatting.DARK_GRAY));
        if (lines.size() > 1) tooltip.add(Component.translatable("exile_genomics.seed_packet.how").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack packet) {
        return !contents(packet).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack packet) {
        SeedPacketContents c = contents(packet);
        return c.capacity() == 0 ? 0 : Math.min(13, Mth.ceil(13F * c.total() / c.capacity()));
    }

    @Override
    public int getBarColor(ItemStack packet) {
        return BAR_COLOR;
    }
}
