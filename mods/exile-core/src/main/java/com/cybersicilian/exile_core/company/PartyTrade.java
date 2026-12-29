package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** One-stack offers remain in their owners' inventories until an entire exchange has been staged. */
final class PartyTrade {
    private static final double RANGE_SQUARED = 36;
    private static final int SLOTS = 36;
    private static final Map<UUID, Session> ACTIVE = new HashMap<>();
    private static final TradeSlots.Stacks<ItemStack> STACKS = new TradeSlots.Stacks<>() {
        public ItemStack copy(ItemStack s) { return s.copy(); }
        public ItemStack copyWithCount(ItemStack s, int n) { return s.copyWithCount(n); }
        public boolean empty(ItemStack s) { return s.isEmpty(); }
        public boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        public int count(ItemStack s) { return s.getCount(); }
        public int limit(ItemStack s) { return s.getMaxStackSize(); }
        public void grow(ItemStack s, int n) { s.grow(n); }
        public void shrink(ItemStack s, int n) { s.shrink(n); }
    };
    private PartyTrade() {}

    private static final class Side {
        final ServerPlayer player;
        final UUID character;
        int slot = -1;
        ItemStack offer = ItemStack.EMPTY;
        boolean accepted;
        Side(ServerPlayer player) { this.player = player; this.character = Characters.id(player); }
    }
    private static final class Session {
        final UUID id = UUID.randomUUID();
        final Side a, b;
        int revision;
        Session(ServerPlayer a, ServerPlayer b) { this.a = new Side(a); this.b = new Side(b); }
        Side side(ServerPlayer p) { return a.player == p ? a : b.player == p ? b : null; }
        Side other(Side s) { return s == a ? b : a; }
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) cancel(p);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 != 0) return;
            for (Session s : List.copyOf(ACTIVE.values())) {
                if (ACTIVE.get(s.a.player.getUUID()) != s) continue;
                if (!valid(s)) finish(s, PartyTradeNet.View.CANCELLED);
                else if (!offersValid(s)) { invalidate(s); send(s, PartyTradeNet.View.OPEN); }
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ACTIVE.clear());
    }

    static void action(ServerPlayer p, PartyTradeNet.Action action) {
        if (action.operation() == PartyTradeNet.Action.REQUEST) { request(p, action.id()); return; }
        Session s = ACTIVE.get(p.getUUID());
        if (s == null || !s.id.equals(action.id())) return;
        Side side = s.side(p);
        if (side == null) return;
        if (action.operation() == PartyTradeNet.Action.CANCEL) { finish(s, PartyTradeNet.View.CANCELLED); return; }
        if (!valid(s)) { finish(s, PartyTradeNet.View.CANCELLED); return; }
        boolean editing = action.operation() == PartyTradeNet.Action.OFFER;
        if (!offersValid(s)) {
            invalidate(s);
            send(s, s.other(side), PartyTradeNet.View.OPEN);
            send(s, side, editing ? PartyTradeNet.View.RETRY : PartyTradeNet.View.OPEN);
            return;
        }
        if (action.revision() != s.revision) {
            send(s, side, editing ? PartyTradeNet.View.RETRY : PartyTradeNet.View.OPEN);
            return;
        }
        if (editing) {
            int slot = action.slot();
            if (slot < -1 || slot >= SLOTS || (slot >= 0 && InventoryLock.isLocked(p, slot))) {
                send(s, side, PartyTradeNet.View.REFUSED);
                return;
            }
            side.slot = slot;
            side.offer = slot < 0 ? ItemStack.EMPTY : p.getInventory().getItem(slot).copy();
            invalidate(s);
            send(s, side, PartyTradeNet.View.OFFERED);
            send(s, s.other(side), PartyTradeNet.View.OPEN);
        } else if (action.operation() == PartyTradeNet.Action.ACCEPT) {
            if (s.a.offer.isEmpty() && s.b.offer.isEmpty()) {
                invalidate(s); send(s, PartyTradeNet.View.EMPTY); return;
            }
            side.accepted = true;
            if (s.a.accepted && s.b.accepted) exchange(s);
            else send(s, PartyTradeNet.View.OPEN);
        }
    }

    private static void request(ServerPlayer p, UUID target) {
        if (!Characters.created(p) || ACTIVE.containsKey(p.getUUID())) return;
        ServerPlayer other = Characters.awake(p.server, target);
        if (other == null || other == p || ACTIVE.containsKey(other.getUUID())) return;
        Session s = new Session(p, other);
        if (!valid(s) || p.containerMenu != p.inventoryMenu || other.containerMenu != other.inventoryMenu) return;
        ACTIVE.put(p.getUUID(), s); ACTIVE.put(other.getUUID(), s);
        send(s, s.a, PartyTradeNet.View.START);
        send(s, s.b, PartyTradeNet.View.INVITE);
    }

    private static boolean valid(Session s) {
        ServerPlayer a = s.a.player, b = s.b.player;
        return a.server == b.server && a.server.getPlayerList().getPlayer(a.getUUID()) == a
                && a.server.getPlayerList().getPlayer(b.getUUID()) == b && a.isAlive() && b.isAlive()
                && !a.isSpectator() && !b.isSpectator() && Characters.created(a) && Characters.created(b)
                && s.a.character.equals(Characters.id(a)) && s.b.character.equals(Characters.id(b))
                && a.level() == b.level() && a.distanceToSqr(b) <= RANGE_SQUARED && Fellows.sameParty(a, b)
                && a.containerMenu == a.inventoryMenu && b.containerMenu == b.inventoryMenu;
    }
    private static boolean offersValid(Session s) { return offerValid(s.a) && offerValid(s.b); }
    private static boolean offerValid(Side s) {
        return s.slot < 0 ? s.offer.isEmpty() : !InventoryLock.isLocked(s.player, s.slot)
                && ItemStack.matches(s.offer, s.player.getInventory().getItem(s.slot));
    }
    private static void invalidate(Session s) {
        for (Side side : List.of(s.a, s.b)) {
            if (!offerValid(side)) { side.slot = -1; side.offer = ItemStack.EMPTY; }
            side.accepted = false;
        }
        s.revision++;
    }
    private static ItemStack[] snapshot(Side side) {
        ItemStack[] items = new ItemStack[SLOTS];
        for (int i = 0; i < SLOTS; i++) items[i] = side.player.getInventory().getItem(i).copy();
        if (side.slot >= 0) items[side.slot] = ItemStack.EMPTY;
        return items;
    }
    static boolean add(ItemStack[] items, ItemStack offered, IntPredicate open, int maxStack) {
        return TradeSlots.add(items, offered, open, maxStack, STACKS);
    }
    private static void exchange(Session s) {
        if (!valid(s) || !offersValid(s)) { invalidate(s); send(s, PartyTradeNet.View.OPEN); return; }
        if (s.a.offer.isEmpty() && s.b.offer.isEmpty()) { invalidate(s); send(s, PartyTradeNet.View.EMPTY); return; }
        ItemStack[] a = snapshot(s.a), b = snapshot(s.b);
        if (!add(a, s.b.offer, i -> !InventoryLock.isLocked(s.a.player, i), s.a.player.getInventory().getMaxStackSize())
                || !add(b, s.a.offer, i -> !InventoryLock.isLocked(s.b.player, i), s.b.player.getInventory().getMaxStackSize())) {
            invalidate(s); send(s, PartyTradeNet.View.FULL); return;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (!ItemStack.matches(s.a.player.getInventory().getItem(i), a[i])) s.a.player.getInventory().setItem(i, a[i]);
            if (!ItemStack.matches(s.b.player.getInventory().getItem(i), b[i])) s.b.player.getInventory().setItem(i, b[i]);
        }
        s.a.player.getInventory().setChanged(); s.b.player.getInventory().setChanged();
        s.a.player.containerMenu.broadcastChanges(); s.b.player.containerMenu.broadcastChanges();
        finish(s, PartyTradeNet.View.FINISHED);
    }
    private static void send(Session s, int status) {
        for (Side side : List.of(s.a, s.b)) send(s, side, status);
    }
    private static void send(Session s, Side side, int status) {
        Side other = s.other(side);
        ToClient.send(side.player, new PartyTradeNet.View(s.id, Characters.name(other.player), s.revision, side.slot,
                side.offer.copy(), other.offer.copy(), side.accepted, other.accepted, status));
    }
    private static void finish(Session s, int status) {
        ACTIVE.remove(s.a.player.getUUID(), s); ACTIVE.remove(s.b.player.getUUID(), s);
        send(s, status);
    }
    private static void cancel(ServerPlayer p) {
        Session s = ACTIVE.get(p.getUUID());
        if (s != null) finish(s, PartyTradeNet.View.CANCELLED);
    }
}
