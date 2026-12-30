package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Plundering and Grave Robbing at the container (#1501): goods carried off from a hostile camp's stores or a crypt's
 * coffins and chests, judged once when the menu closes against what the player carried when it opened. The first take
 * from each container trains the skill (its level by the items, in eights); a crypt's may wake its dead ({@link Graves}).
 * <ul>
 *   <li>20 Weigh the Hoard: rap a camp's store (a left click) and a dial over it shows its worth, its coin in the face.</li>
 *   <li>70 Strongbox: a camp's store lifts whole in your arms however heavy (Carry On), and the lift is plunder.</li>
 *   <li>99 First Pick: the store of a camp whose raid leader has fallen holds one find more when you roll it (#1553).</li>
 *   <li>Grab and Go: opening a camp's store with a foe near tips what fits straight into your pack.</li>
 *   <li>Load Up: plunder carried off beside a chest boat, a chest minecart or a pack animal's chest goes into it.</li>
 *   <li>Divide the Spoils: plunder carried off splits evenly with groupmates within 16 blocks.</li>
 * </ul>
 * More plunder and grave goods in a store opened first are the bonuses, read where the loot is rolled
 * ({@code skills/ChestFinds}). The Plunder Sack (45) and its slow are {@link PlunderSack} (#1552).
 */
public final class Stores {
    public static final String GRAB_AND_GO = "plundering.grab_and_go", LOAD_UP = "plundering.load_up",
            DIVIDE = "plundering.divide_the_spoils";
    /** The plunder bonus: a camp's store opened first may hold one more of a find. */
    public static final String HAUL = "plundering.plunder_store";
    public static final int WEIGH = 20, STRONGBOX = 70, FIRST_PICK = 99;
    static final double FOE_REACH = 16, LOAD_REACH = 6, DIVIDE_REACH = 16;
    static final int ITEMS_PER_LEVEL = 8, MAX_LEVEL = 8;
    /** A gold coin's worth fills Weigh the Hoard's dial; it reads on a log scale below that. */
    static final long FULL_DIAL = 10_000;
    /** On a container's block entity: the characters who have already carried goods off from it. */
    static final String TAKERS = "exile_taken_by";

    /** A container a player right-clicked ({@code carried} null), then what they carried when its menu opened. */
    record Opening(ResourceKey<Level> dim, BlockPos pos, long tick, @Nullable List<ItemStack> carried) {}

    private static final Map<UUID, Opening> OPENINGS = new HashMap<>();

    public Stores() {}

    static int level(ServerPlayer p) { return CrimeActs.level(p, "plundering"); }

    /** After Looting's search, which takes the click when a body lies here. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        if (level.getBlockEntity(e.getPos()) == null) return;
        OPENINGS.put(e.getEntity().getUUID(), new Opening(level.dimension(), e.getPos().immutable(), level.getGameTime(), null));
    }

    /** A menu opened the tick a container was right-clicked: if it stands in a camp or a crypt, note what's carried. */
    @SubscribeEvent
    public void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        Opening o = OPENINGS.remove(p.getUUID());
        if (o == null || o.tick() != level.getGameTime() || !o.dim().equals(level.dimension())) return;
        ResourceLocation act = CrimeActs.stores(level, o.pos());
        if (act == null) return;
        OPENINGS.put(p.getUUID(), new Opening(o.dim(), o.pos(), o.tick(), carried(p)));
        if (act.equals(CrimeActs.PLUNDER) && ExileSkills.has(p, GRAB_AND_GO) && foeNear(p)) grab(p, e.getContainer());
        if (act.equals(CrimeActs.GRAVE_ROB)) {
            Graves.opened(p,level,o.pos());
            // Only the menu that the crypt actually opened. Respect locks, per-slot pickup and bag capacity.
            if (NicheActs.real(p) && !p.isSpectator() && ExileSkills.has(p,"undertaking.grave_robber") && e.getContainer() instanceof net.minecraft.world.inventory.ChestMenu chest
                    && level.getBlockEntity(o.pos()) instanceof Container && !takenBy(level.getBlockEntity(o.pos()),p)) {
                for (int i=0;i<chest.getRowCount()*9;i++) {
                    Slot slot=chest.getSlot(i);
                    if (slot.hasItem() && slot.mayPickup(p)) chest.quickMoveStack(p,i);
                }
                chest.broadcastChanges();
            }
        }
    }

    /** The menu closed: whatever the player carries now beyond what they came with was carried off. */
    @SubscribeEvent
    public void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getContainer() == p.inventoryMenu) return;
        Opening o = OPENINGS.remove(p.getUUID());
        if (o == null || o.carried() == null || !(p.level() instanceof ServerLevel level) || !o.dim().equals(level.dimension())) return;
        List<ItemStack> now = carried(p);
        ItemStack held = e.getContainer().getCarried();
        if (!held.isEmpty()) now.add(held.copy());
        List<ItemStack> gained = gained(o.carried(), now);
        ResourceLocation act = CrimeActs.stores(level, o.pos());
        if (!gained.isEmpty() && act != null) carriedOff(p, level, o.pos(), act, gained);
    }

    /**
     * Goods carried off from the container at {@code pos}. The first take by this player trains {@code act} (level
     * by the items, in eights) and, in a crypt, may wake its dead; every take of plunder is loaded up and divided.
     */
    public static void carriedOff(ServerPlayer p, ServerLevel level, BlockPos pos, ResourceLocation act, List<ItemStack> gained) {
        int items = gained.stream().mapToInt(ItemStack::getCount).sum();
        if (firstTake(p, level, pos)) {
            NicheActs.credit(p, act, null, Math.min(MAX_LEVEL, items / ITEMS_PER_LEVEL));
            if (act.equals(CrimeActs.GRAVE_ROB)) Graves.robbed(p, level, pos);
            else if (act.equals(CrimeActs.PLUNDER)) CrimeActs.plundered(p, pos);
        }
        if (!act.equals(CrimeActs.PLUNDER)) return;
        List<ItemStack> retained=ExileSkills.has(p,DIVIDE) ? divide(p,level,gained) : gained;
        if (ExileSkills.has(p,LOAD_UP)) loadUp(p,level,retained);
    }

    /** True the first time this character takes from this container, and marks it so. */
    static boolean firstTake(ServerPlayer p, ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        CompoundTag data = be.getPersistentData();
        ListTag takers = data.getList(TAKERS, Tag.TAG_INT_ARRAY);
        Tag me = NbtUtils.createUUID(Characters.id(p));
        if (takers.contains(me)) return false;
        takers.add(me);
        data.put(TAKERS, takers);
        be.setChanged();
        return true;
    }

    static boolean takenBy(BlockEntity be, ServerPlayer p) {
        return be.getPersistentData().getList(TAKERS, Tag.TAG_INT_ARRAY).contains(NbtUtils.createUUID(Characters.id(p)));
    }

    // ---- what was carried off ------------------------------------------------------------------------------------

    /** A copy of every stack in the player's inventory. */
    static List<ItemStack> carried(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) if (!inv.getItem(i).isEmpty()) out.add(inv.getItem(i).copy());
        return out;
    }

    /** What {@code after} holds beyond {@code before}, item by item (counts may run past a stack). */
    public static List<ItemStack> gained(List<ItemStack> before, List<ItemStack> after) {
        return difference(before, after).gained();
    }

    /** Positive changes in after-slot order, plus whether anything moved the other way. */
    public record Difference(List<ItemStack> gained, boolean lost) {}

    // Both lists are snapshots. Keys never escape the comparison and counts never enter equality.
    private record Kind(ItemStack stack) {
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
        @Override public boolean equals(Object other) {
            return other instanceof Kind k && ItemStack.isSameItemSameComponents(stack, k.stack);
        }
    }

    public static Difference difference(List<ItemStack> before, List<ItemStack> after) {
        Map<Kind, Integer> net = new LinkedHashMap<>();
        for (ItemStack s : after) if (!s.isEmpty()) net.merge(new Kind(s), s.getCount(), Integer::sum);
        for (ItemStack s : before) if (!s.isEmpty()) net.merge(new Kind(s), -s.getCount(), Integer::sum);
        List<ItemStack> gained = new ArrayList<>();
        boolean lost = false;
        for (var e : net.entrySet()) {
            if (e.getValue() > 0) gained.add(e.getKey().stack().copyWithCount(e.getValue()));
            else if (e.getValue() < 0) lost = true;
        }
        return new Difference(gained, lost);
    }

    /** Takes up to {@code n} of {@code like} out of the player's inventory; returns how many. */
    static int takeOut(ServerPlayer p, ItemStack like, int n) {
        Inventory inv = p.getInventory();
        int took = 0;
        for (int i = 0; i < inv.getContainerSize() && took < n; i++) {
            ItemStack s = inv.getItem(i);
            if (!ItemStack.isSameItemSameComponents(s, like)) continue;
            int k = Math.min(n - took, s.getCount());
            s.shrink(k);
            took += k;
        }
        return took;
    }

    // ---- perks -----------------------------------------------------------------------------------------------------

    static boolean foeNear(ServerPlayer p) {
        return !p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                p.getBoundingBox().inflate(FOE_REACH), e -> e instanceof Enemy && e.isAlive()).isEmpty();
    }

    /** Grab and Go: everything in the menu's container slots that fits goes straight into the player's pack. */
    public static void grab(ServerPlayer p, AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot.container == p.getInventory() || !slot.hasItem() || !slot.mayPickup(p)) continue;
            ItemStack left = slot.getItem().copy();
            p.getInventory().add(left);
            slot.set(left);
        }
        menu.broadcastChanges();
    }

    /** Load Up: the gained goods go into the nearest chest boat, chest minecart or pack animal's chest, what fits. */
    static void loadUp(ServerPlayer p, ServerLevel level, List<ItemStack> gained) {
        List<SlotAccess> hold = level.getEntities(p, p.getBoundingBox().inflate(LOAD_REACH),
                        e -> holds(e) && e.isAlive() && p.distanceToSqr(e)<=LOAD_REACH*LOAD_REACH
                                && p.hasLineOfSight(e) && (!(e instanceof AbstractChestedHorse h)
                                || p.getUUID().equals(h.getOwnerUUID()))).stream()
                .min(Comparator.comparingDouble(p::distanceToSqr)).map(Stores::slots).orElse(List.of());
        if (hold.isEmpty()) return;
        for (ItemStack g : gained) {
            int n = takeOut(p, g, g.getCount());
            int left = stow(hold, g, n);
            if (left > 0) give(p, g, left);
        }
    }

    private static boolean holds(Entity e) {
        return e instanceof net.minecraft.world.entity.vehicle.ChestBoat
                || e instanceof net.minecraft.world.entity.vehicle.MinecartChest
                || e instanceof AbstractChestedHorse h && h.hasChest();
    }

    /** The storage slots of a chest boat or minecart, or a pack animal's chest. */
    static List<SlotAccess> slots(Entity e) {
        List<SlotAccess> out = new ArrayList<>();
        if (e instanceof AbstractChestedHorse h) {
            for (int i = 0; i < h.getInventoryColumns() * 3; i++) out.add(h.getSlot(500 + i));
        } else if (e instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) out.add(SlotAccess.forContainer(c, i));
        }
        return out;
    }

    /** Puts {@code n} of {@code like} into the slots, topping up its stacks first; returns how many didn't fit. */
    static int stow(List<SlotAccess> slots, ItemStack like, int n) {
        for (boolean empties : new boolean[] {false, true}) {
            for (SlotAccess s : slots) {
                if (n <= 0) return 0;
                ItemStack in = s.get();
                if (empties ? !in.isEmpty() : !ItemStack.isSameItemSameComponents(in, like)) continue;
                int room = like.getMaxStackSize() - in.getCount();
                int k = Math.min(room, n);
                if (k <= 0) continue;
                if (s.set(in.isEmpty() ? like.copyWithCount(k) : in.copyWithCount(in.getCount() + k))) n-=k;
            }
        }
        return n;
    }

    /** Divide the Spoils: each gained stack splits evenly with the groupmates near; the remainder stays. */
    static List<ItemStack> divide(ServerPlayer p, ServerLevel level, List<ItemStack> gained) {
        var mates=com.cybersicilian.exile_core.company.Fellows.partyNear(p,p.position(),DIVIDE_REACH)
                .stream().filter(m -> m!=p && m.isAlive() && !m.isSpectator() && p.distanceToSqr(m)<=DIVIDE_REACH*DIVIDE_REACH).toList();
        if (mates.isEmpty()) return gained;
        var retained=new ArrayList<ItemStack>();
        for (ItemStack g:gained) {
            int share=g.getCount()/(mates.size()+1);
            int paid=0;
            for (ServerPlayer m:mates) {
                int n=takeOut(p,g,share);
                give(m,g,n);
                paid+=n;
            }
            if (paid<g.getCount()) retained.add(g.copyWithCount(g.getCount()-paid));
        }
        return retained;
    }

    private static void give(ServerPlayer p, ItemStack like, int n) {
        while (n > 0) {
            int k = Math.min(n, like.getMaxStackSize());
            ItemStack s = like.copyWithCount(k);
            if (!p.getInventory().add(s)) p.drop(s, false);
            n -= k;
        }
    }

    /** The bonuses that grow a store's loot as it's rolled: grave goods in a crypt (twice in the witching hour), plunder in a camp. */
    public static void moreFinds(ServerPlayer p, ServerLevel level, BlockPos at, List<ItemStack> loot, net.minecraft.util.RandomSource random) {
        double goods = ExileSkills.bonus(p, Graves.GRAVE_GOODS), haul = ExileSkills.bonus(p, HAUL);
        boolean firstPick = level(p) >= FIRST_PICK;
        if (goods <= 0 && haul <= 0 && !firstPick) return;
        ResourceLocation act = CrimeActs.stores(level, at);
        // First Pick (99, #1553): the store of a camp whose leader has fallen holds one find more.
        if (firstPick && CrimeActs.PLUNDER.equals(act) && CrimeActs.inFallenCamp(level, at)) {
            com.cybersicilian.exile_core.skills.ChestFinds.growOne(loot, random);
        }
        if (CrimeActs.GRAVE_ROB.equals(act)) {
            int rolls = Graves.witching(level, at) && ExileSkills.has(p, Graves.WITCHING_HOUR) ? 2 : 1;
            for (int i = 0; i < rolls; i++) if (random.nextDouble() < goods) com.cybersicilian.exile_core.skills.ChestFinds.growOne(loot, random);
        } else if (CrimeActs.PLUNDER.equals(act) && random.nextDouble() < haul) {
            com.cybersicilian.exile_core.skills.ChestFinds.growOne(loot, random);
        }
    }

    // ---- Weigh the Hoard and Strongbox ------------------------------------------------------------------------

    /** A rap on a camp's store (the start of a left click): from Plundering 20, a dial over it shows what it's worth. */
    @SubscribeEvent
    public void onRap(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getLevel() instanceof ServerLevel level)
                || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (level(p) < WEIGH || !CrimeActs.PLUNDER.equals(CrimeActs.stores(level, e.getPos()))) return;
        if (!(level.getBlockEntity(e.getPos()) instanceof Container c) || !NicheActs.rationed(p, "weigh", 10)) return;
        long worth = worth(p, c);
        List<ItemStack> coins = Purse.asCoins(worth);
        ItemStack face = coins.stream().max(Comparator.comparingLong(Purse::value)).orElse(ItemStack.EMPTY);
        Cue.glance(p, e.getPos(), Cue.Gauge.FILL, dial(worth), face);
    }

    /** What a container holds is worth at market, its loot rolled first (as opening it would). */
    public static long worth(ServerPlayer p, Container c) {
        if (c instanceof RandomizableContainer r && r.getLootTable() != null) r.unpackLootTable(p);
        long sum = 0;
        for (int i = 0; i < c.getContainerSize(); i++) sum += ShopValues.appraise(p, c.getItem(i));
        return sum;
    }

    /** The dial's share for a worth: a log scale that a gold coin fills. */
    public static double dial(long copper) {
        return Math.min(1.0, Math.log10(1.0 + Math.max(0, copper)) / Math.log10(1.0 + FULL_DIAL));
    }

    /** Strongbox: whether this player may lift the container at {@code pos} whole, however heavy (a camp's store). */
    public static boolean liftsWhole(ServerPlayer p, ServerLevel level, BlockPos pos) {
        return level(p) >= STRONGBOX && level.getBlockEntity(pos) instanceof Container
                && CrimeActs.PLUNDER.equals(CrimeActs.stores(level, pos));
    }

    /** A camp's store lifted whole: everything in it is carried off. */
    public static void liftedWhole(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Container c)) return;
        if (c instanceof RandomizableContainer r && r.getLootTable() != null) r.unpackLootTable(p);
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) all.add(c.getItem(i).copy());
        if (firstTake(p, level, pos)) {
            NicheActs.credit(p, CrimeActs.PLUNDER, null,
                    Math.min(MAX_LEVEL, all.stream().mapToInt(ItemStack::getCount).sum() / ITEMS_PER_LEVEL));
        }
    }

    // ---- housekeeping -------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { OPENINGS.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent e) { OPENINGS.clear(); }
}
