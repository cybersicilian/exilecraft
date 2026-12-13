package com.cybersicilian.exile_core.loot.find;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a find holds, kept per player as Lootr keeps a chest (and as Frontier's looted corpse does): each player who
 * searches it rolls its loot table once for themself, on top of any fixed items its structure gave it, and what one
 * takes the others never lose. The shares are saved with the block, by UUID.
 *
 * <p>It is a {@link RandomizableContainer} only so that structure templates and builders hand it a loot table the way
 * they hand one to a chest ({@code LootTable}, {@code LootTableSeed}, {@code RandomizableContainer.setBlockEntityLootTable}).
 * As a container it has no slots: a hopper, a pipe or a funnel finds nothing to take and nowhere to put, and a mod that
 * unpacks loot tables into containers leaves its table alone ({@link #unpackLootTable}).
 */
@KeepsState.Exempt("A find has no item: each player's share belongs to the spot, and breaking spills the breaker's.")
public class FindBlockEntity extends BlockEntity implements RandomizableContainer {
    public static final int SLOTS = FindMenu.ROWS * 9;

    private @Nullable ResourceKey<LootTable> lootTable;
    private long lootTableSeed;
    /** Items the structure put in it by hand (a template's {@code Items}): every player's share starts with them. */
    private final NonNullList<ItemStack> fixed = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final Map<UUID, NonNullList<ItemStack>> shares = new HashMap<>();
    /** A spread's things (#3324): rolled once for the place, the first time anyone comes near. Null until then. */
    private @Nullable NonNullList<ItemStack> laid;
    /** A spread: which slots of {@link #laid} each player has taken, a bit a slot. */
    private final Map<UUID, Integer> taken = new HashMap<>();
    /** A spread, on the client: what this player has yet to take, by slot (empty where taken). */
    private List<ItemStack> shown = List.of();

    public FindBlockEntity(BlockPos pos, BlockState state) {
        super(Finds.ENTITY.get(), pos, state);
    }

    /** Puts {@code stack} in slot {@code slot} of every player's share to come (a builder's own find: a lodge's tally). */
    public void setFixed(int slot, ItemStack stack) {
        fixed.set(slot, stack.copy());
        setChanged();
    }

    /** What slot {@code slot} of every share starts with. */
    public ItemStack fixed(int slot) {
        return fixed.get(slot);
    }

    /** Whether it has anything to search: a loot table or fixed items. An empty find is set dressing. */
    public boolean holdsAnything() {
        return lootTable != null || fixed.stream().anyMatch(s -> !s.isEmpty());
    }

    // ---- A spread: loot laid out in the open, rolled once for the place and taken per player (#3324) ----

    /** Whether this find is a spread: things lying on a table top, not a box to open. */
    public boolean spread() {
        return getBlockState().getBlock() instanceof FindBlock f && f.look() == FindBlock.Look.SPREAD;
    }

    /** On the client: what this player has yet to take from a spread, by slot. */
    public List<ItemStack> shown() {
        return shown;
    }

    /**
     * What lies on a spread, the same for everyone: its fixed items and one roll of its table, seeded by the place
     * and no player, packed to the front. Rolled when first asked for in a loaded world; before that (worldgen) it
     * is nothing and stays unrolled.
     */
    NonNullList<ItemStack> laid() {
        if (laid != null) return laid;
        if (lootTable != null && !(level instanceof ServerLevel)) return NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        NonNullList<ItemStack> rolled = roll(null), packed = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        int n = 0;
        for (ItemStack s : rolled) {
            if (!s.isEmpty()) packed.set(n++, s);
        }
        laid = packed;
        setChanged();
        return laid;
    }

    /** Whether slot {@code slot} of a spread still holds its thing for this player. */
    boolean left(UUID player, int slot) {
        return !laid().get(slot).isEmpty() && (taken.getOrDefault(player, 0) >> slot & 1) == 0;
    }

    /** Takes the thing lying nearest (x, z) of the block for this player; empty when nothing of theirs is left. */
    ItemStack takeNearest(ServerPlayer player, double x, double z) {
        UUID id = player.getUUID();
        int slot = Spread.nearest(worldPosition, SLOTS, i -> left(id, i), x, z);
        return slot < 0 ? ItemStack.EMPTY : take(player, slot);
    }

    /** Takes slot {@code slot} of a spread for this player and tells their client; the first thing taken is a rummage. */
    ItemStack take(ServerPlayer player, int slot) {
        UUID id = player.getUUID();
        if (!left(id, slot)) return ItemStack.EMPTY;
        if (!taken.containsKey(id) && lootTable != null) {
            com.cybersicilian.exile_core.event.NicheMods.rummaged(player);
        }
        taken.merge(id, 1 << slot, (a, b) -> a | b);
        setChanged();
        show(player);
        return laid().get(slot).copy();
    }

    /** Sends this player their own view of a spread: what they have yet to take. Never broadcast. */
    public void show(ServerPlayer player) {
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer || player.connection == null) return;
        UUID id = player.getUUID();
        NonNullList<ItemStack> mine = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) {
            if (left(id, i)) mine.set(i, laid().get(i));
        }
        player.connection.send(net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this, (be, registries) -> {
            CompoundTag view = new CompoundTag();
            view.put("Shown", ContainerHelper.saveAllItems(new CompoundTag(), mine, true, registries));
            return view;
        }));
    }

    /** Opens this player's share, take-only. */
    void open(ServerPlayer player, Component title) {
        SimpleContainer share = shareOf(player);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new FindMenu(id, inv, share), title));
    }

    /** Everything left in this player's share, taken out of it (the find is coming apart). */
    List<ItemStack> takeAll(ServerPlayer player) {
        if (spread()) {
            List<ItemStack> out = new ArrayList<>();
            for (int i = 0; i < SLOTS; i++) {
                if (left(player.getUUID(), i)) out.add(laid().get(i).copy());
            }
            taken.put(player.getUUID(), -1);
            setChanged();
            return out;
        }
        NonNullList<ItemStack> items = shares.computeIfAbsent(player.getUUID(), id -> roll(player));
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).isEmpty()) out.add(items.get(i));
            items.set(i, ItemStack.EMPTY);
        }
        setChanged();
        return out;
    }

    /** Whether this player has yet to search it (Nose for It rustles from such a find, skills.SensePerks). */
    public boolean unsearchedBy(UUID player) {
        return holdsAnything() && !spread() && !shares.containsKey(player);   // a spread is in plain sight
    }

    /**
     * This player's share as a container the menu shows; what they take is written back to their share. The first
     * search counts as rummaging, as Lootr's looted stat did ({@code event.NicheMods.rummaged}).
     */
    SimpleContainer shareOf(ServerPlayer player) {
        if (!shares.containsKey(player.getUUID()) && lootTable != null) {
            com.cybersicilian.exile_core.event.NicheMods.rummaged(player);
        }
        NonNullList<ItemStack> items = shares.computeIfAbsent(player.getUUID(), id -> roll(player));
        SimpleContainer view = new SimpleContainer(SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                for (int i = 0; i < SLOTS; i++) {
                    items.set(i, getItem(i));
                }
                FindBlockEntity.this.setChanged();
            }

            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return false;
            }

            @Override
            public boolean stillValid(Player who) {
                return !isRemoved() && who.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 64;
            }
        };
        // Filled through the view's own list, never setItem: setItem calls setChanged, which copies the whole view
        // back over the share, and a half-filled view would wipe every slot after the first (#3442).
        for (int i = 0; i < SLOTS; i++) {
            view.getItems().set(i, items.get(i));
        }
        return view;
    }

    /** One roll of the table on top of the fixed items: for {@code player}, or for the place itself (a spread) when null. */
    private NonNullList<ItemStack> roll(@Nullable ServerPlayer player) {
        NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) {
            items.set(i, fixed.get(i).copy());
        }
        if (lootTable == null || !(level instanceof ServerLevel server)) {
            setChanged();
            return items;
        }
        LootTable table = server.getServer().reloadableRegistries().getLootTable(lootTable);
        if (table == LootTable.EMPTY) { // one bad entry fails the whole file, and the find would hold nothing
            ExileCore.LOGGER.error("The find at {} rolls {}, which did not load", worldPosition, lootTable.location());
        }
        LootParams.Builder with = new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition));
        long seed = lootTableSeed != 0 ? lootTableSeed : worldPosition.asLong() * 31;
        if (player != null) {
            with.withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck());
            seed ^= player.getUUID().getLeastSignificantBits() ^ player.getUUID().getMostSignificantBits();
        }
        LootParams params = with.create(LootContextParamSets.CHEST);
        SimpleContainer into = new SimpleContainer(SLOTS); // fill() spreads the roll over the empty slots, as a chest's
        for (int i = 0; i < SLOTS; i++) {
            into.setItem(i, items.get(i));
        }
        table.fill(into, params, seed);
        for (int i = 0; i < SLOTS; i++) {
            items.set(i, into.getItem(i));
        }
        setChanged();
        return items;
    }

    // ---- RandomizableContainer: a loot table and seed, and no slots ----

    @Override
    public @Nullable ResourceKey<LootTable> getLootTable() {
        return lootTable;
    }

    @Override
    public void setLootTable(@Nullable ResourceKey<LootTable> table) {
        this.lootTable = table;
        setChanged();
    }

    @Override
    public long getLootTableSeed() {
        return lootTableSeed;
    }

    @Override
    public void setLootTableSeed(long seed) {
        this.lootTableSeed = seed;
    }

    /** A find never unpacks its table into itself: each player rolls it apart ({@link #shareOf}). */
    @Override
    public void unpackLootTable(@Nullable Player player) {
    }

    @Override
    public int getContainerSize() {
        return 0;
    }

    @Override
    public boolean isEmpty() {
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
    }

    @Override
    public boolean stillValid(Player player) {
        return false;
    }

    /** Nothing left to find: every share and the fixed items go (a razed ziggurat's reward chests). */
    @Override
    public void clearContent() {
        shares.clear();
        for (int i = 0; i < SLOTS; i++) {
            fixed.set(i, ItemStack.EMPTY);
        }
        if (laid != null || spread()) {
            laid = NonNullList.withSize(SLOTS, ItemStack.EMPTY);   // rolled to nothing: it never rolls again
            taken.clear();
            if (level instanceof ServerLevel server) {
                for (ServerPlayer p : server.getChunkSource().chunkMap.getPlayers(new net.minecraft.world.level.ChunkPos(worldPosition), false)) show(p);
            }
        }
        setChanged();
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        trySaveLootTable(tag);
        if (fixed.stream().anyMatch(s -> !s.isEmpty())) {
            ContainerHelper.saveAllItems(tag, fixed, false, registries);
        }
        ListTag list = new ListTag();
        shares.forEach((id, items) -> {
            CompoundTag share = new CompoundTag();
            share.putUUID("Player", id);
            ContainerHelper.saveAllItems(share, items, true, registries);
            list.add(share);
        });
        tag.put("Shares", list);
        if (laid != null) {
            tag.put("Laid", ContainerHelper.saveAllItems(new CompoundTag(), laid, true, registries));
            ListTag took = new ListTag();
            taken.forEach((id, mask) -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("Player", id);
                t.putInt("Slots", mask);
                took.add(t);
            });
            tag.put("Taken", took);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Shown", Tag.TAG_COMPOUND)) {   // the client's view of a spread (show): nothing else comes with it
            NonNullList<ItemStack> mine = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("Shown"), mine, registries);
            shown = mine;
            return;
        }
        laid = null;
        taken.clear();
        if (tag.contains("Laid", Tag.TAG_COMPOUND)) {
            laid = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("Laid"), laid, registries);
            for (Tag t : tag.getList("Taken", Tag.TAG_COMPOUND)) {
                taken.put(((CompoundTag) t).getUUID("Player"), ((CompoundTag) t).getInt("Slots"));
            }
        }
        lootTable = null;
        lootTableSeed = 0;
        tryLoadLootTable(tag);
        for (int i = 0; i < SLOTS; i++) {
            fixed.set(i, ItemStack.EMPTY);
        }
        if (tag.contains("Items", Tag.TAG_LIST)) { // a template chest's own items (more than fit are dropped)
            ContainerHelper.loadAllItems(tag, fixed, registries);
        }
        shares.clear();
        for (Tag t : tag.getList("Shares", Tag.TAG_COMPOUND)) {
            CompoundTag share = (CompoundTag) t;
            NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(share, items, registries);
            shares.put(share.getUUID("Player"), items);
        }
    }
}
