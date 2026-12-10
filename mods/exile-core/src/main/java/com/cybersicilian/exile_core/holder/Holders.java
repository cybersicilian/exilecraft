package com.cybersicilian.exile_core.holder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.PackRows;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Holders (docs/holders.md): one-kind containers that form by themselves and keep every item whole. This class
 * registers the contents component, the {@link HolderType} data registry and Core's own holders, and runs the two
 * rules every holder shares:
 * <ul>
 *   <li><b>Fold.</b> When one kind a holder takes stands in {@code fold_at} or more stacks in your own 36 slots and
 *   the worn pack's rows ({@link #foldWithPack}), they
 *   fold into one holder, made in the first stack's slot. Later stacks join it; a full one leaves the next stacks loose
 *   until there are enough of them again. Every {@link #PERIOD} ticks on the server, never while something is on the
 *   cursor.</li>
 *   <li><b>Pickup.</b> Something picked up goes into a holder of its kind with room, if its type says so.</li>
 * </ul>
 * Other mods' holders (Genomics' seed packet and bee box) are {@link HolderItem}s registered there, with their data here.
 */
public final class Holders {
    static final int PERIOD = 10;

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HolderLines>> LINES =
            COMPONENTS.registerComponentType("holder", b -> b.persistent(HolderLines.CODEC).networkSynchronized(HolderLines.STREAM));

    /** Core's holders; each has a {@code data/exile_core/exile_core/holder/<name>.json}. */
    public static final DeferredItem<HolderItem> CREEL = ITEMS.registerItem("creel", HolderItem::new);
    public static final DeferredItem<HolderItem> BREW_BANDOLIER = ITEMS.registerItem("brew_bandolier", HolderItem::new);
    public static final DeferredItem<HolderItem> CRITTER_JAR = ITEMS.registerItem("critter_jar", HolderItem::new);
    public static final DeferredItem<HolderItem> SPECIMEN_TRAY = ITEMS.registerItem("specimen_tray", HolderItem::new);
    public static final DeferredItem<HolderItem> LETTER_BUNDLE = ITEMS.registerItem("letter_bundle", HolderItem::new);

    private Holders() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(HolderType.REGISTRY, HolderType.CODEC, HolderType.CODEC));
        NeoForge.EVENT_BUS.addListener(Holders::onTick);
        NeoForge.EVENT_BUS.addListener(Holders::onPickup);
        BeltSync.init(modBus);   // the holders you carry hang at your waist
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.holder.client.HolderClient.init(modBus);
    }

    /** A holder type with the item it describes. */
    public record Typed(Item item, HolderType type) {}

    /** Every holder type the level's data defines, with its item; types naming no registered item are skipped. */
    public static List<Typed> types(RegistryAccess access) {
        List<Typed> out = new ArrayList<>();
        access.registry(HolderType.REGISTRY).ifPresent((Registry<HolderType> r) -> r.entrySet().forEach(e -> {
            ResourceLocation id = e.getKey().location();
            Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item instanceof HolderItem) out.add(new Typed(item, e.getValue()));
        }));
        return out;
    }

    /** The first type that takes {@code stack}, with its kind; null when no holder takes it. */
    static Typed typeFor(List<Typed> types, ItemStack stack) {
        for (Typed t : types) if (!t.type().kindOf(stack).isEmpty()) return t;
        return null;
    }

    static void onTick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || p.isSpectator() || p.tickCount % PERIOD != 0) return;
        if (!p.containerMenu.getCarried().isEmpty()) return;
        if (foldWithPack(types(p.level().registryAccess()), p)) p.getInventory().setChanged();
    }

    /**
     * Folds your own 36 slots and the rows of the pack on your back as one inventory (#2686), your own slots first, so
     * seeds in the pack join the packet on your belt and two loose stacks in the pack fold into a packet there. The
     * pack's slots are read as copies and only those that changed are written back.
     */
    static boolean foldWithPack(List<Typed> types, Player p) {
        NonNullList<ItemStack> own = p.getInventory().items;
        IItemHandlerModifiable pack = PackRows.of(p);
        int n = pack == null ? 0 : Math.min(PackRows.MAX, pack.getSlots());
        if (n == 0) return fold(types, own);
        NonNullList<ItemStack> all = NonNullList.withSize(own.size() + n, ItemStack.EMPTY);
        ItemStack[] before = new ItemStack[n];
        for (int i = 0; i < own.size(); i++) all.set(i, own.get(i));
        for (int j = 0; j < n; j++) {
            before[j] = pack.getStackInSlot(j).copy();
            all.set(own.size() + j, before[j].copy());
        }
        if (!fold(types, all)) return false;
        for (int i = 0; i < own.size(); i++) if (all.get(i) != own.get(i)) own.set(i, all.get(i));
        for (int j = 0; j < n; j++) {
            ItemStack now = all.get(own.size() + j);
            if (!ItemStack.matches(now, before[j])) pack.setStackInSlot(j, now);
        }
        return true;
    }

    /** Folds the loose stacks of {@code items} into holders as the class comment says; returns whether anything moved. */
    public static boolean fold(List<Typed> types, NonNullList<ItemStack> items) {
        if (types.isEmpty()) return false;
        record Key(Item holder, String kind) {}
        Map<Key, List<Integer>> loose = new LinkedHashMap<>();
        Map<Key, List<Integer>> holders = new LinkedHashMap<>();
        Map<Item, HolderType> typeOf = new LinkedHashMap<>();
        for (Typed t : types) typeOf.put(t.item(), t.type());
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            if (HolderItem.is(s)) {
                HolderLines c = HolderItem.lines(s);
                if (!c.isEmpty() && typeOf.containsKey(s.getItem()))
                    holders.computeIfAbsent(new Key(s.getItem(), c.kind()), k -> new ArrayList<>()).add(i);
                continue;
            }
            Typed t = typeFor(types, s);
            if (t != null && t.type().foldAt() > 0)
                loose.computeIfAbsent(new Key(t.item(), t.type().kindOf(s)), k -> new ArrayList<>()).add(i);
        }
        boolean moved = false;
        for (Map.Entry<Key, List<Integer>> kind : loose.entrySet()) {
            HolderType type = typeOf.get(kind.getKey().holder());
            List<Integer> hs = new ArrayList<>(holders.getOrDefault(kind.getKey(), List.of()));
            List<Integer> ls = kind.getValue();
            if (hs.isEmpty() && ls.size() < type.foldAt()) continue;
            for (int i = 0; i < ls.size(); i++) {
                int slot = ls.get(i);
                ItemStack s = items.get(slot);
                for (int h : hs) {
                    if (s.isEmpty()) break;
                    moved |= HolderItem.fill(type, items.get(h), s) > 0;
                }
                if (s.isEmpty()) {
                    items.set(slot, ItemStack.EMPTY);
                } else if (ls.size() - i >= type.foldAt()) {
                    // the holders are full (or there are none yet) and enough stacks remain: this one becomes a holder
                    items.set(slot, HolderItem.of(kind.getKey().holder(), type, s));
                    hs.add(slot);
                    moved = true;
                }
            }
        }
        return moved;
    }

    /** Something picked up goes into a holder of its kind with room; what doesn't fit is picked up as usual. */
    static void onPickup(ItemEntityPickupEvent.Pre e) {
        Player p = e.getPlayer();
        ItemEntity entity = e.getItemEntity();
        if (p.level().isClientSide || e.canPickup().isFalse() || entity.hasPickUpDelay()) return;
        UUID target = entity.getTarget();
        if (target != null && !target.equals(p.getUUID())) return;
        ItemStack stack = entity.getItem().copy();
        RegistryAccess access = p.level().registryAccess();
        Inventory inv = p.getInventory();
        int took = 0;
        for (List<ItemStack> part : List.of(inv.items, inv.offhand)) {
            for (ItemStack holder : part) {
                if (stack.isEmpty()) break;
                if (!HolderItem.is(holder)) continue;
                HolderType type = HolderType.of(access, holder.getItem()).orElse(null);
                if (type != null && type.pickup()) took += HolderItem.fill(type, holder, stack);
            }
        }
        if (took == 0) return;
        inv.setChanged();
        p.take(entity, took);
        if (stack.isEmpty()) {
            entity.discard();
            e.setCanPickup(TriState.FALSE);
        } else {
            entity.setItem(stack);
        }
    }
}
