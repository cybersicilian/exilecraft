package com.cybersicilian.exile_frontier.foundry;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Foundry construction and progression flags, saved in the original Frontier data file. */
public final class FoundryData extends SavedData {
    private static final String NAME = "exile_frontier_town";
    private final Set<String> flags = new HashSet<>();

    // The Sunken Foundry (built once, at the world's center) and the Descent.
    private boolean foundryBuilt;
    private long keeperPos;
    private long descentPos;
    private long netherLanding;
    /** Whether the Descent's floor is open (a see-through drop into the Nether) rather than the gate. */
    private boolean descentOpen;
    /** Keeper's Seal blocks still standing, broken when the Keeper falls. */
    private final java.util.List<Long> seals = new java.util.ArrayList<>();
    /** The Foundry's vertical extent, for its spawns. */
    private int foundryTop;
    private int foundryBottom;

    public static FoundryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FoundryData::new, FoundryData::load, null), NAME);
    }

    public boolean hasFlag(String flag) {
        return flags.contains(flag);
    }

    public void setFlag(String flag) {
        if (flags.add(flag)) {
            setDirty();
        }
    }

    public boolean foundryBuilt() {
        return foundryBuilt;
    }

    public void recordFoundry(BlockPos keeper, BlockPos descent) {
        foundryBuilt = true;
        keeperPos = keeper.asLong();
        descentPos = descent.asLong();
        setDirty();
    }

    public void recordSeals(java.util.List<BlockPos> positions, int top, int bottom) {
        positions.forEach(p -> seals.add(p.asLong()));
        foundryTop = top;
        foundryBottom = bottom;
        setDirty();
    }

    /** Returns and forgets the seal positions. */
    public java.util.List<BlockPos> takeSeals() {
        java.util.List<BlockPos> out = seals.stream().map(BlockPos::of).toList();
        seals.clear();
        setDirty();
        return out;
    }

    public int foundryTop() {
        return foundryTop;
    }

    public int foundryBottom() {
        return foundryBottom;
    }

    public BlockPos keeperPos() {
        return BlockPos.of(keeperPos);
    }

    public BlockPos descentPos() {
        return BlockPos.of(descentPos);
    }

    /** Where the Descent lets you out in the Nether, or null before the landing is built. */
    public BlockPos netherLanding() {
        return netherLanding == 0L ? null : BlockPos.of(netherLanding);
    }

    public void recordNetherLanding(BlockPos landing) {
        netherLanding = landing.asLong();
        setDirty();
    }

    public boolean descentOpen() {
        return descentOpen;
    }

    public void setDescentOpen(boolean open) {
        if (descentOpen != open) {
            descentOpen = open;
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag flagTag = new ListTag();
        flags.forEach(f -> flagTag.add(StringTag.valueOf(f)));
        tag.put("Flags", flagTag);
        tag.putBoolean("FoundryBuilt", foundryBuilt);
        tag.putLong("KeeperPos", keeperPos);
        tag.putLong("DescentPos", descentPos);
        tag.putLong("NetherLanding", netherLanding);
        tag.putBoolean("DescentOpen", descentOpen);
        tag.putLongArray("Seals", seals.stream().mapToLong(Long::longValue).toArray());
        tag.putInt("FoundryTop", foundryTop);
        tag.putInt("FoundryBottom", foundryBottom);
        return tag;
    }

    private static FoundryData load(CompoundTag tag, HolderLookup.Provider registries) {
        FoundryData data = new FoundryData();
        ListTag flagTag = tag.getList("Flags", Tag.TAG_STRING);
        for (int i = 0; i < flagTag.size(); i++) {
            data.flags.add(flagTag.getString(i));
        }
        data.foundryBuilt = tag.getBoolean("FoundryBuilt");
        data.keeperPos = tag.getLong("KeeperPos");
        data.descentPos = tag.getLong("DescentPos");
        data.netherLanding = tag.getLong("NetherLanding");
        data.descentOpen = tag.getBoolean("DescentOpen");
        for (long seal : tag.getLongArray("Seals")) {
            data.seals.add(seal);
        }
        data.foundryTop = tag.getInt("FoundryTop");
        data.foundryBottom = tag.getInt("FoundryBottom");
        return data;
    }
}
