package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import com.cybersicilian.exile_core.cyber.CyberData;
import com.cybersicilian.exile_core.cyber.Cyberspace;
import com.cybersicilian.exile_core.cyber.StoreLedger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Cyberspace store as an ME storage cell (#2375): put in a drive, it gives the network its owner's floor in
 * Cyberspace as storage. The goods are not on the cell: they are kept with the world ({@link CyberData}), so every
 * store of one owner opens the same floor, and a lost cell loses nothing. It takes items only, {@link
 * StoreLedger#KINDS} kinds and {@link StoreLedger#BLOCKS} stacks of each, and never another store. Each change bumps
 * the owner's version, which {@link CyberFloor} watches to move the tiny blocks, and counts toward the flow
 * {@link CyberJack} draws as light.
 */
public final class CyberStores {
    private CyberStores() {}

    /** AE a tick the cell draws while it sits in a drive: a 64k cell's. */
    private static final double IDLE_DRAIN = 2.0;

    private static final Map<UUID, StoreLedger<AEKey>> LEDGERS = new HashMap<>();
    private static final Map<UUID, Integer> VERSIONS = new HashMap<>();
    private static final Map<UUID, Integer> FLOW = new HashMap<>();

    public static void init(IEventBus game) {
        StorageCells.addCellHandler(new Handler());
        game.addListener((ServerStoppedEvent e) -> {
            LEDGERS.clear();
            VERSIONS.clear();
            FLOW.clear();
        });
    }

    private static int stackOf(AEKey kind) {
        return kind instanceof AEItemKey item ? item.getMaxStackSize() : 64;
    }

    /** An owner's goods, read from the world the first time they are asked for. */
    public static synchronized StoreLedger<AEKey> ledger(MinecraftServer server, UUID owner) {
        StoreLedger<AEKey> known = LEDGERS.get(owner);
        if (known != null) return known;
        StoreLedger<AEKey> ledger = new StoreLedger<>(CyberStores::stackOf);
        for (CyberData.Held h : CyberData.get(server).store(owner)) {
            AEKey kind = AEKey.fromTagGeneric(server.registryAccess(), h.kind());
            if (kind != null) ledger.restore(kind, h.count());   // a kind whose mod is gone is dropped
        }
        LEDGERS.put(owner, ledger);
        return ledger;
    }

    /** Writes an owner's goods back to the world and tells the floor and the light that they moved. */
    private static synchronized void changed(MinecraftServer server, UUID owner, long moved) {
        List<CyberData.Held> held = new ArrayList<>();
        ledger(server, owner).held().forEach((kind, count) -> {
            CompoundTag tag = kind.toTagGeneric(server.registryAccess());
            held.add(new CyberData.Held(tag, count));
        });
        CyberData.get(server).store(owner, held);
        VERSIONS.merge(owner, 1, Integer::sum);
        FLOW.merge(owner, (int) Math.min(64, Math.max(1, moved / 64)), Integer::sum);
    }

    /** Counts up each time an owner's goods change; the floor redraws when it differs from what it drew. */
    public static synchronized int version(UUID owner) {
        return VERSIONS.getOrDefault(owner, 0);
    }

    /** The stacks that moved in or out since this was last asked, at most 64: the light's item flow. */
    public static synchronized int takeFlow(UUID owner) {
        Integer n = FLOW.remove(owner);
        return n == null ? 0 : Math.min(64, n);
    }

    private static final class Handler implements ICellHandler {
        @Override
        public boolean isCell(ItemStack is) {
            return is.is(Cyberspace.STORE.get());
        }

        @Nullable
        @Override
        public StorageCell getCellInventory(ItemStack is, @Nullable ISaveProvider host) {
            if (!isCell(is)) return null;
            Optional<UUID> owner = Cyberspace.owner(is);
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            // A store nobody has taken up is no storage yet, and the client has no world to read goods from.
            if (owner.isEmpty() || server == null) return null;
            return new Cell(server, owner.get(), host);
        }
    }

    private record Cell(MinecraftServer server, UUID owner, @Nullable ISaveProvider host) implements StorageCell {
        private StoreLedger<AEKey> goods() {
            return ledger(server, owner);
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (!(what instanceof AEItemKey item) || item.getItem() == Cyberspace.STORE.get()) return 0;
            long taken = goods().insert(what, amount, mode == Actionable.SIMULATE);
            if (taken > 0 && mode == Actionable.MODULATE) moved(taken);
            return taken;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            long given = goods().extract(what, amount, mode == Actionable.SIMULATE);
            if (given > 0 && mode == Actionable.MODULATE) moved(given);
            return given;
        }

        private void moved(long count) {
            changed(server, owner, count);
            if (host != null) host.saveChanges();
        }

        @Override
        public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
            return goods().holds(what);
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            goods().held().forEach(out::add);
        }

        @Override
        public Component getDescription() {
            return Cyberspace.STORE.get().getDescription();
        }

        @Override
        public CellState getStatus() {
            StoreLedger<AEKey> goods = goods();
            if (goods.isEmpty()) return CellState.EMPTY;
            if (goods.full()) return CellState.FULL;
            return goods.kinds() >= StoreLedger.KINDS ? CellState.TYPES_FULL : CellState.NOT_EMPTY;
        }

        @Override
        public double getIdleDrain() {
            return IDLE_DRAIN;
        }

        /** Nothing to write to the cell: the goods are saved with the world as they move. */
        @Override
        public void persist() {
        }
    }
}
