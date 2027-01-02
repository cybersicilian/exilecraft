package com.cybersicilian.exile_core.dressing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The original controller survives dismantling. Grade travels with that block, never with a receipt. */
public enum SifterMesh {
    FIBRE("riddle_mesh", 40, 6),
    COPPER("copper_sifter_mesh", 30, 7),
    IRON("iron_sifter_mesh", 20, 8);

    public final ResourceLocation id;
    public final int ticks;
    private final int ninths;

    SifterMesh(String name, int ticks, int ninths) {
        this.id = ResourceLocation.fromNamespaceAndPath("exile_core", name);
        this.ticks = ticks;
        this.ninths = ninths;
    }

    public int sampleCount(int heavy) { return heavy * ninths / 9; }

    public ItemStack sample(ItemStack heavy) {
        int n = sampleCount(heavy.getCount());
        return n == 0 ? ItemStack.EMPTY : heavy.copyWithCount(n);
    }

    public static SifterMesh held(ItemStack stack) {
        for (var grade : values()) if (OreFlows.is(stack, grade.id)) return grade;
        return null;
    }

    public static SifterMesh installed(BlockState block) {
        var id = BuiltInRegistries.BLOCK.getKey(block.getBlock());
        for (var grade : values()) if (grade.id.equals(id)) return grade;
        return FIBRE;
    }
}
