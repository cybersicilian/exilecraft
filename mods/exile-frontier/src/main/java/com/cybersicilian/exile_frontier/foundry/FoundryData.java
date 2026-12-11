package com.cybersicilian.exile_frontier.foundry;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** Foundry construction and progression flags, saved in the original Frontier data file. */
public final class FoundryData extends SavedData {
    private static final String NAME = "exile_frontier_town";
    private final Set<String> flags = new HashSet<>();

    // The Sunken Foundry (built once, at the world's center) and the Descent.
    private boolean foundryBuilt;
    private long keeperPos;
    private long descentPos;
    private long landing;
    /** The layer the landing was built in ({@link Below}); saves from before the Undergarden landing had the Nether. */
    private ResourceKey<Level> landingDimension = Level.NETHER;
    /** Whether the Descent's floor is open (a see-through drop into the layer below) rather than the gate. */
    private boolean descentOpen;
    /** Whether the landing's Ascent gate is a see-through doorway back up (opened with the floor, or on load). */
    private boolean ascentOpen;
    /** Keeper's Seal blocks still standing, broken when the Keeper falls. */
    private final java.util.List<Long> seals = new java.util.ArrayList<>();
    /** The Foundry's vertical extent, for its spawns. */
    private int foundryTop;
    private int foundryBottom;
    /** The Wake Hall's floor, where its lodge stands (#2483); {@link Integer#MIN_VALUE} in a world built without one. */
    private int lodgeFloor = Integer.MIN_VALUE;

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

    /** Forgets a flag; true when it was set (the stage command, #stages). */
    public boolean clearFlag(String flag) {
        boolean was = flags.remove(flag);
        if (was) setDirty();
        return was;
    }

    /** Every flag set, sorted, read-only. */
    public java.util.List<String> flags() {
        return flags.stream().sorted().toList();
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

    public void recordLodge(int floor) {
        lodgeFloor = floor;
        setDirty();
    }

    /** The lodge's floor, when this world was built with one. */
    public java.util.OptionalInt lodgeFloor() {
        return lodgeFloor == Integer.MIN_VALUE ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(lodgeFloor);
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

    /** Where the Descent lets you out, or null before any landing is built. Its layer is {@link #landingDimension}. */
    @Nullable
    public BlockPos landing() {
        return landing == 0L ? null : BlockPos.of(landing);
    }

    public ResourceKey<Level> landingDimension() {
        return landingDimension;
    }

    /** The landing if it was built in this layer, else null: a landing left in another layer is stale. */
    @Nullable
    public BlockPos landingIn(ResourceKey<Level> dimension) {
        return dimension == landingDimension ? landing() : null;
    }

    public void recordLanding(ResourceKey<Level> dimension, BlockPos at) {
        landingDimension = dimension;
        landing = at.asLong();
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

    public boolean ascentOpen() {
        return ascentOpen;
    }

    public void setAscentOpen(boolean open) {
        if (ascentOpen != open) {
            ascentOpen = open;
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
        tag.putLong("Landing", landing);
        tag.putString("LandingDimension", landingDimension.location().toString());
        tag.putBoolean("DescentOpen", descentOpen);
        tag.putBoolean("AscentOpen", ascentOpen);
        tag.putLongArray("Seals", seals.stream().mapToLong(Long::longValue).toArray());
        tag.putInt("FoundryTop", foundryTop);
        tag.putInt("FoundryBottom", foundryBottom);
        if (lodgeFloor != Integer.MIN_VALUE) tag.putInt("LodgeFloor", lodgeFloor);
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
        // Saves from before #1573 named it NetherLanding and had no dimension: those landings are in the Nether.
        data.landing = tag.contains("Landing", Tag.TAG_LONG) ? tag.getLong("Landing") : tag.getLong("NetherLanding");
        if (tag.contains("LandingDimension", Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("LandingDimension"));
            if (id != null) {
                data.landingDimension = ResourceKey.create(Registries.DIMENSION, id);
            }
        }
        data.descentOpen = tag.getBoolean("DescentOpen");
        data.ascentOpen = tag.getBoolean("AscentOpen");
        for (long seal : tag.getLongArray("Seals")) {
            data.seals.add(seal);
        }
        data.foundryTop = tag.getInt("FoundryTop");
        data.foundryBottom = tag.getInt("FoundryBottom");
        if (tag.contains("LodgeFloor", Tag.TAG_INT)) data.lodgeFloor = tag.getInt("LodgeFloor");
        return data;
    }
}
