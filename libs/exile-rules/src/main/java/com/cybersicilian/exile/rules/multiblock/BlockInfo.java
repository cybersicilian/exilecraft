package com.cybersicilian.exile.rules.multiblock;

import java.util.Set;

/** What a multiblock check sees at one cell: a block id ({@code minecraft:oak_planks}) and its tags ({@code minecraft:planks}). */
public record BlockInfo(String id, Set<String> tags) {
    public static final BlockInfo AIR = new BlockInfo("minecraft:air", Set.of());

    public BlockInfo {
        tags = Set.copyOf(tags);
    }

    public static BlockInfo of(String id, String... tags) { return new BlockInfo(id, Set.of(tags)); }

    public boolean isAir() { return id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.equals("minecraft:void_air"); }
}
