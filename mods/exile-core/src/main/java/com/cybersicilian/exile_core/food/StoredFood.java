package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Food kept in any container block (#84 items 1 and 2; docs/seasons.md § P1). A chest, barrel or storage box ages the
 * food in it at its room's rate ({@link RoomClimate.Reading#storage()}): a cellar half as fast, a cold room a tenth, a
 * hot room half again. The room reads the local season, so an unheated shed is a cellar in winter. The rate is
 * applied when the container is used or opened (a tray box has no menu), in whole days, as a crock settles a stack that leaves it
 * ({@link Spoilage#leaveStorage(long, long, double)}): the block remembers the day it was last settled, and each
 * stamped stack is credited the days since then (never before its own batch day). A container is also where stacks
 * of one food merge, keeping the older day, as the inventory pass merges them ({@link FoodStacks#merge}); that runs
 * when it is opened and closed. Picking up food with a full inventory merges it into a stack that differs only by
 * its stamp.
 *
 * <p>Limits: a hopper pulling food from a container that nobody opens takes it at the warm rate, and food put in
 * between two openings is credited from the last opening (bounded by its batch day). Crocks, jars and larders keep
 * their own per-slot days and are not touched here: they are no {@link Container}.
 */
public final class StoredFood {
    /** On a container block: the day its food was last settled. Absent until the first opening. */
    public static final Supplier<AttachmentType<Long>> SETTLED_DAY = ExileFood.ATTACHMENTS.register("food_settled_day",
            () -> AttachmentType.builder(() -> Long.MIN_VALUE).serialize(Codec.LONG).build());

    /** The block a player right-clicked, to find both halves of a double chest when its menu opens. */
    private record Click(ResourceKey<Level> dim, BlockPos pos, long tick) {}

    private final Map<UUID, Click> clicks = new HashMap<>();

    /** Loading this class registers {@link #SETTLED_DAY}; call from {@link ExileFood#init} before the register. */
    static void register() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        clicks.put(p.getUUID(), new Click(level.dimension(), e.getPos().immutable(), level.getGameTime()));
        // a box with a tray (BoxTray) is used in the world, with no menu: settle it before a stack leaves
        if (level.getBlockEntity(e.getPos()) instanceof Container c && c instanceof BlockEntity be) settle(level, be, c);
    }

    @SubscribeEvent
    public void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Set<BlockEntity> blocks = settleMenu(p, e.getContainer(), clicks.remove(p.getUUID()));
        // the food tooltip shows where it keeps (#2923): one room for the menu, the first block's
        if (!blocks.isEmpty()) StoredRoom.tell(p, e.getContainer().containerId, blocks.iterator().next());
    }

    @SubscribeEvent
    public void onClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getContainer() != p.inventoryMenu) settleMenu(p, e.getContainer(), null);
    }

    /** Settles every container block behind the menu's slots (both halves of a double chest); returns them. */
    private static Set<BlockEntity> settleMenu(ServerPlayer p, AbstractContainerMenu menu, Click click) {
        if (!(p.level() instanceof ServerLevel level) || menu == p.inventoryMenu) return Set.of();
        Set<BlockEntity> blocks = new LinkedHashSet<>();
        for (Slot slot : menu.slots) {
            Container c = slot.container;
            if (c instanceof Inventory) continue;
            if (c instanceof BlockEntity be) blocks.add(be);
            else if (c instanceof CompoundContainer both && click != null && click.dim().equals(level.dimension())
                    && click.tick() == level.getGameTime()) halves(level, click.pos(), both, blocks);
        }
        LarderLord.hold(p, blocks);   // before the ageing: a storehouse keeps its food at Good (#1819)
        for (BlockEntity be : blocks) settle(level, be, (Container) be);
        return blocks;
    }

    /** The clicked block and its neighbours that make up a compound container (a double chest's two halves). */
    private static void halves(ServerLevel level, BlockPos pos, CompoundContainer both, Set<BlockEntity> out) {
        if (level.getBlockEntity(pos) instanceof Container c && both.contains(c)) out.add((BlockEntity) c);
        for (Direction d : Direction.values())
            if (level.getBlockEntity(pos.relative(d)) instanceof Container c && both.contains(c)) out.add((BlockEntity) c);
    }

    /** Ages the stamped food in one container block at its room's rate since it was last settled, then merges it. */
    public static void settle(Level level, BlockEntity be, Container c) {
        long today = FoodStacks.today(level);
        long since = be.hasData(SETTLED_DAY) ? be.getData(SETTLED_DAY) : Long.MIN_VALUE;
        boolean changed = false;
        if (since != Long.MIN_VALUE && today > since) {
            double rate = StoredRoom.of(level, be).rate();
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                FoodStamp s = stack.get(ExileFood.STAMP.get());
                if (s == null) continue;
                long days = today - Math.max(since, s.batchDay());
                if (days <= 0) continue;
                long day = Spoilage.leaveStorage(s.batchDay(), days, rate);
                if (day == s.batchDay()) continue;
                stack.set(ExileFood.STAMP.get(), new FoodStamp(day, s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
                changed = true;
            }
        }
        changed |= merge(c);
        if (since != today) be.setData(SETTLED_DAY, today);
        if (changed) c.setChanged();
    }

    /** Merges a container's food stacks that differ only by stamp or load; true when anything moved. */
    private static boolean merge(Container c) {
        int n = c.getContainerSize();
        NonNullList<ItemStack> items = NonNullList.withSize(n, ItemStack.EMPTY);
        int[] counts = new int[n];
        for (int i = 0; i < n; i++) {
            items.set(i, c.getItem(i));
            counts[i] = items.get(i).getCount();
        }
        FoodStacks.merge(items);
        boolean moved = false;
        for (int i = 0; i < n; i++) {
            ItemStack now = items.get(i);
            if (now.getCount() == counts[i] && now == c.getItem(i)) continue;
            c.setItem(i, now.isEmpty() ? ItemStack.EMPTY : now);
            moved = true;
        }
        return moved;
    }

    /**
     * Food picked up with no free slot and no stack it matches exactly merges into a stack of it that differs only by
     * its stamp or load, as the inventory pass would merge them once it was in.
     */
    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Pre e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isSpectator()) return;
        ItemEntity entity = e.getItemEntity();
        ItemStack stack = entity.getItem();
        if (entity.hasPickUpDelay() || !entity.isAlive() || FoodStacks.food(stack) == null) return;
        Inventory inv = p.getInventory();
        if (inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(stack) >= 0) return;   // vanilla takes it
        int n = inv.items.size();
        NonNullList<ItemStack> items = NonNullList.withSize(n + 1, ItemStack.EMPTY);
        for (int i = 0; i < n; i++) items.set(i, inv.items.get(i));
        ItemStack incoming = stack.copy();
        items.set(n, incoming);
        FoodStacks.merge(items);
        int taken = stack.getCount() - incoming.getCount();
        if (taken <= 0) return;
        for (int i = 0; i < n; i++) inv.items.set(i, items.get(i).isEmpty() ? ItemStack.EMPTY : items.get(i));
        e.setCanPickup(TriState.FALSE);
        p.take(entity, taken);
        if (incoming.isEmpty()) entity.discard();
        else entity.setItem(incoming);
        inv.setChanged();
    }
}
