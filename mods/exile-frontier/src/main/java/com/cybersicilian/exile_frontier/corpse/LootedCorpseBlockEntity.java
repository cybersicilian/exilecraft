package com.cybersicilian.exile_frontier.corpse;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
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
 * What a looted corpse carries, kept per player as Lootr keeps a chest: each player who searches it rolls its loot
 * table once for themself, and what one takes the others never lose. The rolls are saved with the block, by UUID.
 */
@KeepsState.Exempt("Unbreakable scenery with no item: each player's loot roll belongs to the spot.")
public class LootedCorpseBlockEntity extends BlockEntity {
    public static final int SLOTS = 9;

    private @Nullable ResourceKey<LootTable> lootTable;
    private final Map<UUID, NonNullList<ItemStack>> shares = new HashMap<>();

    public LootedCorpseBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.LOOTED_CORPSE_ENTITY.get(), pos, state);
    }

    public void setLootTable(ResourceKey<LootTable> table) {
        this.lootTable = table;
        setChanged();
    }

    /** The table each player's share is rolled from, or null if none was set. */
    public @Nullable ResourceKey<LootTable> lootTable() {
        return lootTable;
    }

    /** This player's share, rolled from the loot table the first time they search the corpse. */
    SimpleContainer shareOf(ServerPlayer player) {
        NonNullList<ItemStack> items = shares.computeIfAbsent(player.getUUID(), id -> roll(player));
        SimpleContainer view = new SimpleContainer(SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                for (int i = 0; i < SLOTS; i++) {
                    items.set(i, getItem(i));
                }
                LootedCorpseBlockEntity.this.setChanged();
            }

            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player who) {
                return !isRemoved() && who.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 64;
            }
        };
        for (int i = 0; i < SLOTS; i++) {
            view.setItem(i, items.get(i));
        }
        return view;
    }

    private NonNullList<ItemStack> roll(ServerPlayer player) {
        NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        if (lootTable == null || !(level instanceof ServerLevel server)) {
            return items;
        }
        LootTable table = server.getServer().reloadableRegistries().getLootTable(lootTable);
        if (table == LootTable.EMPTY) { // one bad entry fails the whole file, and the corpse would carry nothing
            com.cybersicilian.exile_frontier.ExileFrontier.LOG.error("The corpse at {} carries {}, which did not load:"
                    + " it is missing or one of its entries names something this game lacks", worldPosition,
                    lootTable.location());
        }
        LootParams params = new LootParams.Builder(server)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.CHEST);
        long seed = worldPosition.asLong() * 31 + player.getUUID().getLeastSignificantBits();
        int slot = 0;
        for (ItemStack stack : table.getRandomItems(params, seed)) {
            if (slot >= SLOTS) {
                break;
            }
            items.set(slot++, stack);
        }
        setChanged();
        return items;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lootTable != null) {
            tag.putString("LootTable", lootTable.location().toString());
        }
        ListTag list = new ListTag();
        shares.forEach((id, items) -> {
            CompoundTag share = new CompoundTag();
            share.putUUID("Player", id);
            ContainerHelper.saveAllItems(share, items, true, registries);
            list.add(share);
        });
        tag.put("Shares", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lootTable = tag.contains("LootTable", Tag.TAG_STRING)
                ? ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(tag.getString("LootTable"))) : null;
        shares.clear();
        for (Tag t : tag.getList("Shares", Tag.TAG_COMPOUND)) {
            CompoundTag share = (CompoundTag) t;
            NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(share, items, registries);
            shares.put(share.getUUID("Player"), items);
        }
    }
}
