package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile.rules.AmmoRefill;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Wireless resupply (combat-classes.md, Act 7; #543): with an AE2 wireless terminal carried or worn (ae2wtlib's
 * terminals are AE2's subclasses, and its terminal slot is a Curios slot), linked to a network whose powered wireless
 * access point reaches you, an empty ammo slot refills from that network. Slots still holding ammo are left alone; an
 * empty one takes the ammo of its kind ({@code #curios:<slot>}) the network holds most of, the same pick as a store's
 * refill ({@link AmmoRefill#plan}). Each round costs the terminal's battery {@link #AE_PER_ROUND} and the network its
 * own extraction power. Checked every {@link #EVERY} ticks, and only when a slot is empty, so a full kit costs nothing.
 */
public final class WirelessResupply {
    /** Ticks between checks. */
    static final int EVERY = 40;
    /** The terminal's battery spent per round moved. */
    static final double AE_PER_ROUND = 0.5;

    private WirelessResupply() {}

    public static void init(IEventBus game) {
        game.addListener(WirelessResupply::onTick);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || p.isSpectator()
                || !AmmoSlots.installed() || !anyEmpty(p)) return;
        ItemStack terminal = terminal(p);
        if (!(terminal.getItem() instanceof WirelessTerminalItem item)) return;
        IGrid grid = item.getLinkedGrid(terminal, p.level(), msg -> {});
        if (grid == null || !reaches(grid, p)) return;
        int moved = 0;
        for (Ammo.Kind kind : Ammo.Kind.values()) moved += refill(p, kind, grid, item, terminal);
        if (moved > 0) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 1.2f);
            Cue.done(p.serverLevel(), p.blockPosition());
        }
    }

    private static boolean anyEmpty(ServerPlayer p) {
        for (Ammo.Kind kind : Ammo.Kind.values()) {
            for (ItemStack s : AmmoSlots.stacks(p, kind)) if (s.isEmpty()) return true;
        }
        return false;
    }

    /** The first wireless terminal in the inventory, else one worn in a Curios slot, else empty. */
    private static ItemStack terminal(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.getItem() instanceof WirelessTerminalItem) return s;
        }
        if (!ModList.get().isLoaded(ExileCompat.CURIOS)) return ItemStack.EMPTY;
        return com.cybersicilian.exile_core.compat.curios.CuriosKit.firstWorn(p, s -> s.getItem() instanceof WirelessTerminalItem);
    }

    /** Whether an active access point on {@code grid}, in the player's level, has them in range (AE2's own test). */
    private static boolean reaches(IGrid grid, ServerPlayer p) {
        for (WirelessAccessPointBlockEntity wap : grid.getMachines(WirelessAccessPointBlockEntity.class)) {
            if (!wap.isActive() || wap.getLocation().getLevel() != p.level()) continue;
            BlockPos at = wap.getLocation().getPos();
            double range = wap.getRange();
            if (p.distanceToSqr(at.getX(), at.getY(), at.getZ()) < range * range) return true;
        }
        return false;
    }

    /** Fills the kind's empty slots from the network; returns the rounds moved. */
    private static int refill(ServerPlayer p, Ammo.Kind kind, IGrid grid, WirelessTerminalItem item, ItemStack terminal) {
        List<ItemStack> live = AmmoSlots.stacks(p, kind);
        List<AmmoRefill.Slot<AEItemKey>> slots = new ArrayList<>(live.size());
        boolean empty = false;
        for (ItemStack s : live) {
            // A slot still holding ammo counts as full: resupply fills empty slots only.
            if (s.isEmpty()) empty = true;
            slots.add(s.isEmpty() ? new AmmoRefill.Slot<>(null, 0, 0)
                    : new AmmoRefill.Slot<>(AEItemKey.of(s), s.getMaxStackSize(), s.getMaxStackSize()));
        }
        if (!empty) return 0;
        TagKey<Item> fits = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCompat.CURIOS, kind.slot()));
        MEStorage inv = grid.getStorageService().getInventory();
        Map<AEItemKey, Integer> stock = new LinkedHashMap<>();
        for (Object2LongMap.Entry<AEKey> e : inv.getAvailableStacks()) {
            if (e.getKey() instanceof AEItemKey k && k.getItem().builtInRegistryHolder().is(fits)) {
                stock.merge(k, (int) Math.min(Integer.MAX_VALUE, e.getLongValue()), Integer::sum);
            }
        }
        if (stock.isEmpty()) return 0;
        IEnergySource energy = grid.getEnergyService();
        IActionSource src = IActionSource.ofPlayer(p);
        int moved = 0;
        for (AmmoRefill.Move<AEItemKey> m : AmmoRefill.plan(slots, stock, k -> k.getItem().getDefaultMaxStackSize())) {
            if (!item.hasPower(p, AE_PER_ROUND * m.count(), terminal)) break;
            long got = StorageHelper.poweredExtraction(energy, inv, m.item(), m.count(), src);
            if (got <= 0) continue;
            int accepted = AmmoSlots.put(p, kind, m.slot(), m.item().toStack((int) got));
            long remainder = got - accepted;
            if (remainder > 0) {
                long returned = StorageHelper.poweredInsert(energy, inv, m.item(), remainder, src);
                int left = (int) (remainder - returned);
                if (left > 0) {
                    ItemStack spill = m.item().toStack(left);
                    if (!p.getInventory().add(spill)) p.drop(spill, false);
                }
            }
            item.usePower(p, AE_PER_ROUND * accepted, terminal);
            moved += accepted;
        }
        return moved;
    }
}
