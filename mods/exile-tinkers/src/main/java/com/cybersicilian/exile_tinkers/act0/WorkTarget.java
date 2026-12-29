package com.cybersicilian.exile_tinkers.act0;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The part a piece of work on the ground becomes (a knapped head, a whittled handle), in its material, kept on the
 * block entity and sent to the client so the work can show what it is making ({@code client/TargetGhost}) instead of
 * only an outline. Any block entity that works stock into a Tinkers part can hold one: set it when a pattern is
 * chosen, clear it when none is, and write and read it with the block entity's shared (client) tag.
 */
public final class WorkTarget {
    private static final String PART = "TargetPart";
    private static final String MATERIAL = "TargetMaterial";

    @Nullable
    private ResourceLocation part;
    private String material = "";
    private ItemStack shown = ItemStack.EMPTY;
    private boolean stale;
    private int plainCount;

    /** The part {@code result} made of {@code material} (a Tinkers material id). */
    public void set(Item result, String material) {
        set(result, material, 0);
    }

    public void set(Item result, String material, int plainCount) {
        this.plainCount = plainCount;
        this.part = BuiltInRegistries.ITEM.getKey(result);
        this.material = material;
        this.stale = true;
    }

    public void clear() {
        part = null;
        material = "";
        stale = true;
    }

    public void write(CompoundTag tag) {
        if (part != null) {
            tag.putString(PART, part.toString());
            tag.putString(MATERIAL, material);
            if (plainCount > 0) tag.putInt("TargetCount", plainCount);
        }
    }

    public void read(CompoundTag tag) {
        part = tag.contains(PART) ? ResourceLocation.tryParse(tag.getString(PART)) : null;
        material = tag.getString(MATERIAL);
        plainCount = tag.getInt("TargetCount");
        stale = true;
    }

    /** The finished part as an item to draw; empty when nothing is chosen. Built once per change. */
    public ItemStack stack() {
        if (stale) {
            shown = part == null ? ItemStack.EMPTY : plainCount > 0
                    ? new ItemStack(BuiltInRegistries.ITEM.get(part), plainCount) : TinkersParts.part(part, material);
            stale = false;
        }
        return shown;
    }
}
